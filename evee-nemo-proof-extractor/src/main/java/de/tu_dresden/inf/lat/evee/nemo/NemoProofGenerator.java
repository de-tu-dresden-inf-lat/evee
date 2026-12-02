package de.tu_dresden.inf.lat.evee.nemo;

import java.io.IOException;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;

import de.tu_dresden.inf.lat.evee.nemo.parser.exceptions.ConceptTranslationError;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;

/** A proof from Nemo's trace of the goal, minimised for tree size. */
public class NemoProofGenerator extends AbstractNemoProofGenerator {

    public NemoProofGenerator(OWLOntology ontology) {
        super(ontology);
    }

    public NemoProofGenerator() {
        super();
    }

    @Override
    public IProof<OWLAxiom> getProof(OWLAxiom goal) throws ProofGenerationException {
        OWLOntology ontology = prepareProof(goal);
        IProof<String> trace;
        try {
            trace = reasoner.proof(ontology, calculus.getRules(), parser.axiomToNemoString(goal));
        } catch (IOException | NemoExecException e) {
            throw new ProofGenerationException(e);
        }
        if (trace.getFinalConclusion().isEmpty())
            throw new ProofNotSupportedException("axiom could not be derived");

        try {
            return parser.toProofOWL(trace);
        } catch (ConceptTranslationError e) {
            throw new ProofGenerationException(e);
        }
    }
}
