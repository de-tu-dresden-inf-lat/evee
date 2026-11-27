package de.tu_dresden.inf.lat.evee.nemo;

import de.tu_dresden.inf.lat.evee.nemo.parser.tools.OWLHelper;
import org.semanticweb.owlapi.model.*;

import de.tu_dresden.inf.lat.evee.nemo.parser.exceptions.ConceptTranslationError;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.*;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;

/**
 * A proof from the trace of Nemo for the goal: one derivation, run on the STAR module of the ontology for the goal,
 * and minimised for tree size within that derivation.
 */
public class NemoProofGenerator extends AbstractNemoProofGenerator {

    public NemoProofGenerator(OWLOntology ontology){
        super(ontology);
    }

    public NemoProofGenerator(){
        super();
    }

    @Override
    public IProof<OWLAxiom> getProof(OWLAxiom axiom) throws ProofGenerationException {
        reasoner.setOntology(extractModule(axiom));
        //Extend the module with the top level concepts in the input axiom
        reasoner.setOptionalGoalExpressions(OWLHelper.getInstance().getTopLevelClassExpressions(axiom));

        String nemoAxiom = parser.axiomToNemoString(axiom);

        IProof<String> proof;
        try{
            proof = reasoner.proof(nemoAxiom, calculus);
        }catch(Exception e) {
            throw new ProofGenerationException(e);
        }

        //TODO idealy checked in supportsProof
        if (proof.getFinalConclusion().isEmpty())
            throw new ProofNotSupportedException("axiom could not be derived");

        IProof<OWLAxiom> parsedProof;
        try{
            parsedProof = parser.toProofOWL(proof);
        } catch (ConceptTranslationError e){
            throw new ProofGenerationException(e);
        }

        return parsedProof;
    }
}
