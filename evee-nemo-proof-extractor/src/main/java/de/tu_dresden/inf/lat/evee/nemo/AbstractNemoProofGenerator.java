package de.tu_dresden.inf.lat.evee.nemo;

import java.util.HashSet;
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

import de.tu_dresden.inf.lat.evee.nemo.parser.NemoProofParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.tools.OWLHelper;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProofGenerator;

/**
 * The common part of the proof generators that run Nemo on the STAR module of the ontology for the goal. Only uses
 * OWL API methods that are the same in OWL API 4 and 5, since the Protégé plugin runs on OWL API 4.
 */
public abstract class AbstractNemoProofGenerator implements IProofGenerator<OWLAxiom, OWLOntology> {

    protected final NemoReasoner reasoner = new NemoReasoner();
    protected final NemoProofParser parser = new NemoProofParser();
    protected ECalculus calculus = ECalculus.ENVELOPE;

    private OWLOntology ontology;
    private ModuleExtractorCache moduleExtractors = new ModuleExtractorCache();
    private boolean sharedModuleExtractors;
    private volatile boolean cancelled;

    protected AbstractNemoProofGenerator() {
        parser.setAtomParser(calculus.createAtomParser());
    }

    protected AbstractNemoProofGenerator(OWLOntology ontology) {
        this();
        setOntology(ontology);
    }

    @Override
    public void setOntology(OWLOntology ontology) {
        this.ontology = ontology;
        if (!sharedModuleExtractors)
            moduleExtractors.clear();
    }

    /**
     * shares the module extraction with other generators; setOntology then keeps the extractor, and whoever shares
     * the cache has to clear it whenever the ontology changes
     */
    public void setModuleExtractorCache(ModuleExtractorCache cache) {
        this.moduleExtractors = cache;
        this.sharedModuleExtractors = true;
    }

    public void setCalculus(ECalculus calculus) {
        this.calculus = calculus;
        parser.setAtomParser(calculus.createAtomParser());
    }

    public void setNemoExecPath(String path) {
        reasoner.setNemoExecPath(path);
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

    /** stops Nemo; getProof then throws an exception */
    @Override
    public void cancel() {
        cancelled = true;
        reasoner.cancel();
    }

    /** false if the last proof was cancelled */
    @Override
    public boolean successful() {
        return !cancelled;
    }

    /**
     * to be called at the start of getProof: checks that the goal is supported, undoes an earlier cancel(), and
     * returns the ontology for Nemo, which is a new ontology with the STAR module for the goal and the declarations
     * of its classes; the ontology itself stays unchanged
     */
    protected OWLOntology prepareProof(OWLAxiom goal) throws ProofGenerationException {
        if (!supportsProof(goal))
            throw new ProofNotSupportedException("Axiom type is not supported by this proof generator!");
        if (ontology == null)
            throw new ProofGenerationException("no ontology. call setOntology()");
        cancelled = false;
        reasoner.resetCancelled();

        Set<OWLAxiom> axioms = new HashSet<>(moduleExtractors.extract(ontology, goal.getSignature()));
        axioms.addAll(goalDeclarations(goal));

        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        try {
            OWLOntology prepared = manager.createOntology();
            // one at a time, since the methods for sets of axioms differ between OWL API 4 and 5
            for (OWLAxiom axiom : axioms)
                manager.addAxiom(prepared, axiom);
            return prepared;
        } catch (OWLOntologyCreationException e) {
            throw new ProofGenerationException(e);
        }
    }

    /** declarations of the classes of the goal, without which the rules derive nothing about them */
    protected Set<OWLAxiom> goalDeclarations(OWLAxiom goal) throws ProofGenerationException {
        Set<OWLAxiom> axioms = new HashSet<>();
        for (OWLClassExpression expression : OWLHelper.getInstance().getTopLevelClassExpressions(goal))
            axioms.add(OWLManager.getOWLDataFactory().getOWLDeclarationAxiom(expression.asOWLClass()));
        return axioms;
    }

    /** the ontology set by setOntology, or null */
    protected OWLOntology getOntology() {
        return ontology;
    }
}
