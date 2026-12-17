package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.OWLSubClassOfAxiom;

import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.tools.MinimalProofExtractor;
import de.tu_dresden.inf.lat.evee.proofs.tools.ProofTools;
import de.tu_dresden.inf.lat.evee.proofs.tools.evaluators.CorrectnessEvaluator;
import de.tu_dresden.inf.lat.evee.proofs.tools.measures.TreeSizeMeasure;

/** With -Dnemo.path: the calculus of Hofmann (LICS 2005) with the features added to it. */
public class HofmannCalculusTest {

    private static final Set<String> RULES = new HashSet<>(Arrays.asList("Ax", "AndL1", "AndL2", "AndR", "Ex",
            "Concept", "Ex_⊑", "Top", "Bot", "Ex_⊥", "disjoint", "domain", "equiv", "role_hierarchy",
            ProofTools.ASSERTED_1));

    private final String nemo = System.getProperty("nemo.path");
    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();
    private final OWLClass a = cls("A"), b = cls("B"), c = cls("C"), p = cls("P"), x = cls("X"), y = cls("Y");
    private final OWLObjectProperty r = factory.getOWLObjectProperty(IRI.create("http://ex.org/r")),
            s = factory.getOWLObjectProperty(IRI.create("http://ex.org/s"));

    @BeforeEach
    public void requireNemo() {
        assumeTrue(nemo != null, "set -Dnemo.path to the Nemo binary to run these tests");
    }

    /** Example 3.1, with equivalences instead of the definition */
    @Test
    public void example() throws Exception {
        IProof<OWLAxiom> proof = check(factory.getOWLSubClassOfAxiom(x, y),
                factory.getOWLEquivalentClassesAxiom(x, and(p, some(r, x))),
                factory.getOWLEquivalentClassesAxiom(y, and(some(r, p), p)));
        Set<String> rules = proof.getInferences().stream().map(IInference::getRuleName).collect(Collectors.toSet());
        assertTrue(rules.containsAll(Arrays.asList("AndL1", "AndL2", "AndR", "Ex", "Concept")), rules.toString());
    }

    /** ⊤ ⊑ A entails B ⊑ A */
    @Test
    public void top() throws Exception {
        check(factory.getOWLSubClassOfAxiom(b, a), factory.getOWLSubClassOfAxiom(factory.getOWLThing(), a),
                factory.getOWLSubClassOfAxiom(b, c));
    }

    /** A ⊑ ∃r.B, B ⊑ ⊥ entail A ⊑ C */
    @Test
    public void bottom() throws Exception {
        check(factory.getOWLSubClassOfAxiom(a, c), factory.getOWLSubClassOfAxiom(a, some(r, b)),
                factory.getOWLSubClassOfAxiom(b, factory.getOWLNothing()), factory.getOWLSubClassOfAxiom(c, c));
    }

    /** A ⊑ B, A ⊑ C, B and C disjoint entail A ⊑ ⊥ */
    @Test
    public void disjointness() throws Exception {
        check(factory.getOWLSubClassOfAxiom(a, factory.getOWLNothing()), factory.getOWLSubClassOfAxiom(a, b),
                factory.getOWLSubClassOfAxiom(a, c), factory.getOWLDisjointClassesAxiom(b, c));
    }

    /** A ⊑ ∃r.B, domain(r) = C entail A ⊑ C */
    @Test
    public void domain() throws Exception {
        check(factory.getOWLSubClassOfAxiom(a, c), factory.getOWLSubClassOfAxiom(a, some(r, b)),
                factory.getOWLObjectPropertyDomainAxiom(r, c));
    }

    /** A ⊑ ∃r.B, r ⊑ s, ∃s.B ⊑ C entail A ⊑ C */
    @Test
    public void roleInclusion() throws Exception {
        check(factory.getOWLSubClassOfAxiom(a, c), factory.getOWLSubClassOfAxiom(a, some(r, b)),
                factory.getOWLSubObjectPropertyOfAxiom(r, s), factory.getOWLSubClassOfAxiom(some(s, b), c));
    }

    /** a stated C ⊑ C is a GCI for rule Concept */
    @Test
    public void statedReflexiveGci() throws Exception {
        OWLAxiom cc = factory.getOWLSubClassOfAxiom(c, c);
        IProof<OWLAxiom> structure = structure(factory.getOWLSubClassOfAxiom(c, b),
                factory.getOWLSubClassOfAxiom(c, a), factory.getOWLSubClassOfAxiom(and(c, a), b), cc);
        assertTrue(structure.getInferences().stream().anyMatch(inference -> usesReflexiveGci(inference, c)));
    }

    /** the goal's classes get no GCI X ⊑ X */
    @Test
    public void noReflexiveGcisForTheGoal() throws Exception {
        IProof<OWLAxiom> structure = structure(factory.getOWLSubClassOfAxiom(c, b),
                factory.getOWLSubClassOfAxiom(c, a), factory.getOWLSubClassOfAxiom(and(c, a), b));
        for (OWLClass cls : new OWLClass[] { a, b, c })
            for (IInference<OWLAxiom> inference : structure.getInferences())
                assertTrue(!usesReflexiveGci(inference, cls), inference.toString());
    }

    // e.g. C ⊓ A ⊑ C, C ⊑ C, C ⊑ A ⊢ C ⊓ A ⊑ A: the premise X ⊑ X is the GCI, since X is not in the conclusion
    private boolean usesReflexiveGci(IInference<OWLAxiom> inference, OWLClass cls) {
        if (!"Concept".equals(inference.getRuleName()))
            return false;
        OWLSubClassOfAxiom conclusion = (OWLSubClassOfAxiom) inference.getConclusion();
        return inference.getPremises().contains(factory.getOWLSubClassOfAxiom(cls, cls))
                && !conclusion.getSubClass().equals(cls) && !conclusion.getSuperClass().equals(cls);
    }

    private IProof<OWLAxiom> structure(OWLAxiom goal, OWLAxiom... axioms) throws Exception {
        NemoDerivationStructureGenerator generator = new NemoDerivationStructureGenerator(ontology(axioms));
        generator.setCalculus(ECalculus.HOFMANN);
        generator.setNemoExecPath(nemo);
        return generator.getProof(goal);
    }

    private OWLOntology ontology(OWLAxiom... axioms) throws Exception {
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLOntology ontology = manager.createOntology();
        for (OWLAxiom axiom : axioms)
            manager.addAxiom(ontology, axiom);
        return ontology;
    }

    /** checks the minimal proof from the structure and the trace-based proof, and returns the former */
    private IProof<OWLAxiom> check(OWLAxiom goal, OWLAxiom... axioms) throws Exception {
        OWLOntology ontology = ontology(axioms);
        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();
        evaluator.setTask(new Inference<>(goal, "task", Arrays.asList(axioms)));

        NemoDerivationStructureGenerator structureGenerator = new NemoDerivationStructureGenerator(ontology);
        structureGenerator.setCalculus(ECalculus.HOFMANN);
        structureGenerator.setNemoExecPath(nemo);
        IProof<OWLAxiom> minimal = new MinimalProofExtractor<>(new TreeSizeMeasure<OWLAxiom>())
                .extract(structureGenerator.getProof(goal));

        NemoProofGenerator traceGenerator = new NemoProofGenerator(ontology);
        traceGenerator.setCalculus(ECalculus.HOFMANN);
        traceGenerator.setNemoExecPath(nemo);
        IProof<OWLAxiom> traced = traceGenerator.getProof(goal);

        for (IProof<OWLAxiom> proof : Arrays.asList(minimal, traced)) {
            assertEquals(1d, evaluator.evaluate(proof), 0d, proof.toString());
            for (IInference<OWLAxiom> inference : proof.getInferences())
                assertTrue(inference.getPremises().isEmpty() || RULES.contains(inference.getRuleName()),
                        inference.toString());
        }
        return minimal;
    }

    private OWLClassExpression and(OWLClassExpression... conjuncts) {
        return factory.getOWLObjectIntersectionOf(conjuncts);
    }

    private OWLClassExpression some(OWLObjectProperty property, OWLClassExpression filler) {
        return factory.getOWLObjectSomeValuesFrom(property, filler);
    }

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/" + name));
    }
}
