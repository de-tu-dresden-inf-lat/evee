package de.tu_dresden.inf.lat.evee.nemo;

import java.util.Set;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLEquivalentClassesAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.OWLSubClassOfAxiom;

import de.tu_dresden.inf.lat.evee.nemo.parser.ELKAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.EnvelopeAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.NemoProofParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.TextbookAtomParser;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProofGenerator;
import uk.ac.manchester.cs.owlapi.modularity.ModuleType;
import uk.ac.manchester.cs.owlapi.modularity.SyntacticLocalityModuleExtractor;

/**
 * The common part of the proof generators that run Nemo: the ontology, the calculus with its atom parser, the path
 * of Nemo, the supported axioms, and the STAR module of the ontology for a goal, on which Nemo runs instead of the
 * whole ontology. Every justification of the goal is contained in the module.
 * <p>
 * The plugin for Protégé runs this code on OWL API 4, so it only uses methods whose signatures are the same in OWL
 * API 4 and 5.
 */
public abstract class AbstractNemoProofGenerator implements IProofGenerator<OWLAxiom, OWLOntology> {

    protected final NemoReasoner reasoner = new NemoReasoner();
    protected final NemoProofParser parser = new NemoProofParser();
    protected ECalculus calculus = ECalculus.ENVELOPE;

    private OWLOntology ontology;
    // made for the ontology on the first goal, and kept until the ontology changes
    private SyntacticLocalityModuleExtractor moduleExtractor;

    protected AbstractNemoProofGenerator() {
        setCalculusParser(calculus);
    }

    protected AbstractNemoProofGenerator(OWLOntology ontology) {
        this();
        setOntology(ontology);
    }

    @Override
    public void setOntology(OWLOntology ontology) {
        this.ontology = ontology;
        this.moduleExtractor = null;
    }

    public void setCalculus(ECalculus calculus) {
        this.calculus = calculus;
        setCalculusParser(calculus);
    }

    public void setNemoExecPath(String path) {
        reasoner.setNemoExecPath(path);
    }

    /**
     * a new ontology, with its own manager, that contains the STAR module of the ontology for the signature of the
     * goal; the ontology itself stays unchanged
     */
    protected OWLOntology extractModule(OWLAxiom goal) throws ProofGenerationException {
        if (ontology == null)
            throw new ProofGenerationException("no ontology. call setOntology()");
        if (moduleExtractor == null)
            moduleExtractor = new SyntacticLocalityModuleExtractor(OWLManager.createOWLOntologyManager(), ontology,
                    ModuleType.STAR);
        Set<OWLAxiom> module = moduleExtractor.extract(goal.getSignature());

        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        try {
            OWLOntology moduleOntology = manager.createOntology();
            // one axiom at a time: the methods for sets of axioms differ between OWL API 4 and 5
            for (OWLAxiom axiom : module)
                manager.addAxiom(moduleOntology, axiom);
            return moduleOntology;
        } catch (OWLOntologyCreationException e) {
            throw new ProofGenerationException(e);
        }
    }

    /** subsumptions and equivalences between two class names */
    @Override
    public boolean supportsProof(OWLAxiom axiom) {
        OWLClassExpression cls1;
        OWLClassExpression cls2;

        if (axiom instanceof OWLSubClassOfAxiom) {
            cls1 = ((OWLSubClassOfAxiom) axiom).getSubClass();
            cls2 = ((OWLSubClassOfAxiom) axiom).getSuperClass();
        } else if (axiom.isOfType(AxiomType.EQUIVALENT_CLASSES)) {
            cls1 = ((OWLEquivalentClassesAxiom) axiom).getClassExpressionsAsList().get(0);
            cls2 = ((OWLEquivalentClassesAxiom) axiom).getClassExpressionsAsList().get(1);
        } else
            return false;

        return cls1.isNamed() && cls2.isNamed();
    }

    @Override
    public void cancel() {
        // do nothing, assuming that NEMO is fast enough
    }

    @Override
    public boolean successful() {
        // return true, because we let NEMO run through to the end
        return true;
    }

    private void setCalculusParser(ECalculus calc) {
        switch (calc) {
            case ELK:
                parser.setAtomParser(new ELKAtomParser());
                break;
            case TEXTBOOK:
                parser.setAtomParser(new TextbookAtomParser());
                break;
            case ENVELOPE:
                parser.setAtomParser(new EnvelopeAtomParser());
                break;
            default:
                break;
        }
    }
}
