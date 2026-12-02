package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import de.tu_dresden.inf.lat.evee.protege.abstractProofService.AbstractEveeDynamicProofAdapter;
import de.tu_dresden.inf.lat.evee.protege.abstractProofService.ui.EveeDynamicProofLoadingUI;
import de.tu_dresden.inf.lat.evee.protege.tools.ui.UIUtilities;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import java.awt.Dialog;
import java.io.File;
import java.util.Arrays;

import org.protege.editor.core.ProtegeManager;
import org.protege.editor.owl.OWLEditorKit;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;

import de.tu_dresden.inf.lat.evee.nemo.*;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProofGenerator;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IRecursiveMeasure;
import de.tu_dresden.inf.lat.evee.proofs.proofGenerators.MinimalTreeProofGenerator;

/** Proofs in one calculus, chosen as the preferences say: minimal in the derivation structure, or Nemo's trace. */
public class EveeNemoBasedDynamicProofAdapter extends AbstractEveeDynamicProofAdapter{

    private static final String EMPTY_NEMO_PATH = "<html>No path to NEMO is set.<br>Please set a path to the NEMO executable and try again</html>";

    /** shared by all Nemo services; cleared on every change of an ontology */
    static final ModuleExtractorCache MODULES = new ModuleExtractorCache();

    private final NemoProofGenerator traceGenerator = new NemoProofGenerator();
    private final NemoDerivationStructureGenerator structureGenerator = new NemoDerivationStructureGenerator();
    private final EveeNemoBasedProofPreferencesManager preferencesManager;
    private String nemoPath;
    private volatile NemoProofMeasure measure;

    public EveeNemoBasedDynamicProofAdapter(
            ECalculus calc, 
            EveeNemoBasedProofPreferencesManager proofPreferencesManager,
            EveeDynamicProofLoadingUI uiWindow) {

        super(proofPreferencesManager, uiWindow);
        this.preferencesManager = proofPreferencesManager;

        for (AbstractNemoProofGenerator generator : Arrays.asList(traceGenerator, structureGenerator)) {
            generator.setCalculus(calc);
            generator.setModuleExtractorCache(MODULES);
        }
        updateNemoPath();
        measure = preferencesManager.loadMeasure();

        setInnerProofGenerator(new MeasureGenerator());
        resetCachingProofGenerator();
    }

    @Override
    public void start(OWLAxiom entailment, OWLEditorKit editorKit){
        boolean changed = false;
        if (!nemoPath.equals(preferencesManager.loadNemoPath())){
            updateNemoPath();
            changed = true;
        }
        NemoProofMeasure newMeasure = preferencesManager.loadMeasure();
        if (newMeasure != measure) {
            measure = newMeasure;
            changed = true;
        }
        if (changed)
            resetCachingProofGenerator();
        
        if(nemoPath.equals("")){
            showPathDialog(editorKit);
            return;
        }

        super.start(entailment, editorKit);
    }

    private void updateNemoPath(){
        String newPath = preferencesManager.loadNemoPath();
        nemoPath = newPath;
        traceGenerator.setNemoExecPath(newPath);
        structureGenerator.setNemoExecPath(newPath);
    }

    /** uses the measure of the preferences when the proof starts */
    private class MeasureGenerator implements IProofGenerator<OWLAxiom, OWLOntology> {

        private volatile IProofGenerator<OWLAxiom, OWLOntology> running = structureGenerator;

        @Override
        public void setOntology(OWLOntology ontology) {
            traceGenerator.setOntology(ontology);
            structureGenerator.setOntology(ontology);
        }

        @Override
        public boolean supportsProof(OWLAxiom axiom) {
            return structureGenerator.supportsProof(axiom);
        }

        @Override
        public IProof<OWLAxiom> getProof(OWLAxiom axiom) throws ProofGenerationException {
            IRecursiveMeasure<OWLAxiom> recursiveMeasure = measure.createMeasure();
            if (recursiveMeasure == null) {
                running = traceGenerator;
                return traceGenerator.getProof(axiom);
            }
            running = structureGenerator;
            return new MinimalTreeProofGenerator<>(structureGenerator, recursiveMeasure).getProof(axiom);
        }

        @Override
        public void cancel() {
            traceGenerator.cancel();
            structureGenerator.cancel();
        }

        @Override
        public boolean successful() {
            return running.successful();
        }
    }

    private void showPathDialog(OWLEditorKit editorKit){
         SwingUtilities.invokeLater(() -> {
            JOptionPane warningPane = new JOptionPane(EMPTY_NEMO_PATH, JOptionPane.WARNING_MESSAGE);
            JDialog warningDialog = warningPane.createDialog(ProtegeManager.getInstance().getFrame(
                    editorKit.getWorkspace()), "Warning");
            warningDialog.setModalityType(Dialog.ModalityType.DOCUMENT_MODAL);
            warningDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            warningDialog.addWindowListener(new java.awt.event.WindowAdapter(){
                @Override
                public void windowDeactivated(java.awt.event.WindowEvent windowEvent) {
                    SwingUtilities.invokeLater(() -> {
                        windowEvent.getWindow().dispose();
                        JFileChooser fileChooser = new JFileChooser();
                        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
                        int result = fileChooser.showOpenDialog(
                                ProtegeManager.getInstance().getFrame(editorKit.getWorkspace()));
                        if (result == JFileChooser.APPROVE_OPTION){
                            File file = fileChooser.getSelectedFile();
                            preferencesManager.saveNemoPath(file.getPath());
                        }
                    });
                }
            });
            UIUtilities.packAndSetWindow(warningDialog, editorKit, true);
        });
    }
}
