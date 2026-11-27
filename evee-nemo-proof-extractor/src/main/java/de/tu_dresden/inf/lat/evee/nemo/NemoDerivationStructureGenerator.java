package de.tu_dresden.inf.lat.evee.nemo;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;

import de.tu_dresden.inf.lat.evee.nemo.parser.exceptions.ConceptTranslationError;
import de.tu_dresden.inf.lat.evee.nemo.tracing.RuleProgram;
import de.tu_dresden.inf.lat.evee.nemo.tracing.TraceExport;
import de.tu_dresden.inf.lat.evee.nemo.tracing.TracedProgram;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;

/**
 * The derivation structure of the goal in the calculus: all inferences that Nemo derives, with the goal as final
 * conclusion. It is not minimised.
 */
public class NemoDerivationStructureGenerator extends AbstractNemoProofGenerator {

    private final Map<ECalculus, TracedProgram> tracedPrograms = new EnumMap<>(ECalculus.class);

    public NemoDerivationStructureGenerator(OWLOntology ontology) {
        super(ontology);
    }

    public NemoDerivationStructureGenerator() {
        super();
    }

    @Override
    public IProof<OWLAxiom> getProof(OWLAxiom goal) throws ProofGenerationException {
        OWLOntology ontology = prepareProof(goal);
        // the X ⊑ X that the ontology doesn't contain are no asserted axioms
        Set<OWLAxiom> added = goalTautologies(goal);
        added.removeIf(getOntology()::containsAxiom);

        IProof<OWLAxiom> structure;
        try {
            TraceExport export = reasoner.export(ontology, getTracedProgram());
            structure = parser.toDerivationStructureOWL(export, goal, added);
        } catch (IOException | NemoExecException | ConceptTranslationError e) {
            throw new ProofGenerationException(e);
        }
        if (structure.getInferences().stream()
                .noneMatch(inference -> inference.getConclusion().equals(structure.getFinalConclusion())))
            throw new ProofNotSupportedException("axiom could not be derived");
        return structure;
    }

    // the rules of the calculus with tracing rules
    private TracedProgram getTracedProgram() throws IOException {
        TracedProgram program = tracedPrograms.get(calculus);
        if (program == null) {
            program = new TracedProgram(RuleProgram.parse(calculus.getRules()),
                    calculus.createAtomParser().getAxiomPredicates());
            tracedPrograms.put(calculus, program);
        }
        return program;
    }
}
