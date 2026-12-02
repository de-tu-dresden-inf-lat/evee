package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Test;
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

import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.json.JsonProofParser;
import de.tu_dresden.inf.lat.evee.proofs.tools.MinimalProofExtractor;
import de.tu_dresden.inf.lat.evee.proofs.tools.ProofTools;
import de.tu_dresden.inf.lat.evee.proofs.tools.RecursiveProofEvaluator;
import de.tu_dresden.inf.lat.evee.proofs.tools.evaluators.CorrectnessEvaluator;
import de.tu_dresden.inf.lat.evee.proofs.tools.measures.TreeSizeMeasure;

/**
 * With -Dnemo.path: the derivation structure from Nemo contains correct minimal proofs, which are no larger than the
 * trace-based proofs, and it contains the inferences of the trace-based proofs.
 */
public class DerivationStructureTest {

    private final String nemo = System.getProperty("nemo.path");
    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();

    private static final List<String> TASKS = Arrays.asList(
            "task_disjoint.json", "task_EL.json", "task_EL_simple.json", "task_roleChain_concat.json",
            "task_roleChain_simple.json", "task_roleChain.json", "task_roleInc.json", "task_transProp.json",
            "task00001.json", "task00003.json", "task00024.json", "task00200.json");
    // as in ProofTest, without task00200, which needs the domain rule, see textbookHasNoDomainRule
    private static final List<String> TASKS_TEXTBOOK = Arrays.asList(
            "task_disjoint.json", "task_EL.json", "task_EL_simple.json", "task00001.json", "task00003.json",
            "task_roleInc.json", "task00024.json");
    // without role chains and transitivity, which the Hofmann calculus doesn't support
    private static final List<String> TASKS_HOFMANN = Arrays.asList(
            "task_disjoint.json", "task_EL.json", "task_EL_simple.json", "task_roleInc.json", "task00001.json",
            "task00003.json", "task00024.json", "task00200.json");

    @Before
    public void requireNemo() {
        assumeTrue("set -Dnemo.path to the Nemo binary to run these tests", nemo != null);
    }

    @Test
    public void tasksELK() throws Exception {
        checkTasks(ECalculus.ELK, TASKS);
    }

    @Test
    public void tasksEnvelope() throws Exception {
        checkTasks(ECalculus.ENVELOPE, TASKS);
    }

    @Test
    public void tasksTextbook() throws Exception {
        checkTasks(ECalculus.TEXTBOOK, TASKS_TEXTBOOK);
    }

    @Test
    public void tasksHofmann() throws Exception {
        checkTasks(ECalculus.HOFMANN, TASKS_HOFMANN);
    }

    /** A ⊑ B ⊑ C and A ⊑ D ⊑ C: both derivations of A ⊑ C are in the structure, and the ontology stays unchanged */
    @Test
    public void twoDerivations() throws Exception {
        OWLClass a = cls("A"), b = cls("B"), c = cls("C"), d = cls("D");
        OWLAxiom ab = factory.getOWLSubClassOfAxiom(a, b), bc = factory.getOWLSubClassOfAxiom(b, c),
                ad = factory.getOWLSubClassOfAxiom(a, d), dc = factory.getOWLSubClassOfAxiom(d, c);
        OWLOntology ontology = ontology(ab, bc, ad, dc);
        Set<OWLAxiom> before = new HashSet<>(ontology.getAxioms());
        OWLAxiom goal = factory.getOWLSubClassOfAxiom(a, c);

        for (ECalculus calculus : ECalculus.values()) {
            IProof<OWLAxiom> structure = generator(ontology, calculus).getProof(goal);
            assertEquals(goal, structure.getFinalConclusion());
            Set<Set<OWLAxiom>> premiseSets = structure.getInferences().stream()
                    .filter(inference -> inference.getConclusion().equals(goal))
                    .map(inference -> withoutReflexive(inference.getPremises())).collect(Collectors.toSet());
            assertTrue(calculus + ": " + premiseSets, premiseSets.contains(new HashSet<>(Arrays.asList(ab, bc))));
            assertTrue(calculus + ": " + premiseSets, premiseSets.contains(new HashSet<>(Arrays.asList(ad, dc))));
        }
        assertEquals(before, ontology.getAxioms());
        assertEquals(1, ontology.getOWLOntologyManager().getOntologies().size());
    }

    /** the goal's classes get no asserted X ⊑ X, in the structure and in the trace-based proof */
    @Test
    public void noGoalTautologies() throws Exception {
        OWLClass a = cls("A"), b = cls("B");
        OWLAxiom ab = factory.getOWLSubClassOfAxiom(a, b);
        OWLOntology ontology = ontology(ab);
        for (ECalculus calculus : ECalculus.values()) {
            NemoProofGenerator traceGenerator = new NemoProofGenerator(ontology);
            traceGenerator.setCalculus(calculus);
            traceGenerator.setNemoExecPath(nemo);
            for (IProof<OWLAxiom> proof : Arrays.asList(generator(ontology, calculus).getProof(ab),
                    traceGenerator.getProof(ab)))
                for (IInference<OWLAxiom> inference : proof.getInferences())
                    if (ProofTools.ASSERTED_1.equals(inference.getRuleName()))
                        assertEquals(calculus + ": " + inference, ab, inference.getConclusion());
        }
    }

    /** the numbers of qualified and unqualified cardinality restrictions are read from Nemo's exports as from its traces */
    @Test
    public void cardinalities() throws Exception {
        OWLClass a = cls("A"), b = cls("B"), c = cls("C"), d = cls("D");
        OWLObjectProperty r = factory.getOWLObjectProperty(IRI.create("http://ex.org/r"));
        OWLClassExpression min = factory.getOWLObjectMinCardinality(2, r, b);
        OWLClassExpression max = factory.getOWLObjectMaxCardinality(3, r);
        OWLAxiom aMin = factory.getOWLSubClassOfAxiom(a, min), minC = factory.getOWLSubClassOfAxiom(min, c),
                aMaxD = factory.getOWLSubClassOfAxiom(a, factory.getOWLObjectIntersectionOf(max, d));
        TreeSizeMeasure<OWLAxiom> measure = new TreeSizeMeasure<>();

        for (ECalculus calculus : ECalculus.values()) {
            for (List<OWLAxiom> premises : Arrays.asList(Arrays.asList(aMin, minC), Arrays.asList(aMaxD))) {
                OWLOntology ontology = ontology(premises.toArray(new OWLAxiom[0]));
                OWLAxiom goal = factory.getOWLSubClassOfAxiom(a, premises.size() == 2 ? c : d);
                NemoProofGenerator traceGenerator = new NemoProofGenerator(ontology);
                traceGenerator.setCalculus(calculus);
                traceGenerator.setNemoExecPath(nemo);
                IProof<OWLAxiom> minimal = new MinimalProofExtractor<>(measure)
                        .extract(generator(ontology, calculus).getProof(goal));
                for (IProof<OWLAxiom> proof : Arrays.asList(minimal, traceGenerator.getProof(goal)))
                    assertEquals(calculus + ": " + proof, new HashSet<>(premises), proof.getInferences().stream()
                            .filter(ProofTools::isAsserted).map(IInference::getConclusion).collect(Collectors.toSet()));
            }
        }
    }

    /** A ⊑ ∃r.A, domain(r) = B entail A ⊑ B, but textbook.rls has no rule for domains */
    @Test(expected = ProofNotSupportedException.class)
    public void textbookHasNoDomainRule() throws Exception {
        IInference<OWLAxiom> task = readTask("task00200.json");
        generator(ontology(task.getPremises().toArray(new OWLAxiom[0])), ECalculus.TEXTBOOK).getProof(task.getConclusion());
    }

    @Test(expected = ProofNotSupportedException.class)
    public void notEntailed() throws Exception {
        OWLAxiom ab = factory.getOWLSubClassOfAxiom(cls("A"), cls("B"));
        generator(ontology(ab), ECalculus.ELK).getProof(factory.getOWLSubClassOfAxiom(cls("B"), cls("A")));
    }

    private static Set<OWLAxiom> withoutReflexive(List<? extends OWLAxiom> premises) {
        return premises.stream().filter(premise -> !(premise instanceof OWLSubClassOfAxiom
                && ((OWLSubClassOfAxiom) premise).getSubClass().equals(((OWLSubClassOfAxiom) premise).getSuperClass())))
                .collect(Collectors.<OWLAxiom>toSet());
    }

    /** checks every task, and reports all problems at the end */
    private void checkTasks(ECalculus calculus, List<String> tasks) throws Exception {
        List<String> problems = new ArrayList<>();
        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();
        TreeSizeMeasure<OWLAxiom> measure = new TreeSizeMeasure<>();
        RecursiveProofEvaluator<OWLAxiom> size = new RecursiveProofEvaluator<>(measure);
        for (String taskFile : tasks) {
            IInference<OWLAxiom> task = readTask(taskFile);
            OWLOntology ontology = ontology(task.getPremises().toArray(new OWLAxiom[0]));
            OWLAxiom goal = task.getConclusion();

            IProof<OWLAxiom> structure = generator(ontology, calculus).getProof(goal);
            IProof<OWLAxiom> minimal = new MinimalProofExtractor<>(measure).extract(structure);
            evaluator.setTask(task);
            if (evaluator.evaluate(minimal) != 1d)
                problems.add(taskFile + ": the minimal proof is not correct: " + minimal);

            NemoProofGenerator traceGenerator = new NemoProofGenerator(ontology);
            traceGenerator.setCalculus(calculus);
            traceGenerator.setNemoExecPath(nemo);
            IProof<OWLAxiom> traced = traceGenerator.getProof(goal);
            double minimalSize = size.evaluate(minimal), tracedSize = size.evaluate(traced);
            if (minimalSize > tracedSize)
                problems.add(taskFile + ": the minimal proof has size " + minimalSize + ", the traced one " + tracedSize);

            Set<List<Object>> inStructure = structure.getInferences().stream().map(DerivationStructureTest::key)
                    .collect(Collectors.toSet());
            for (IInference<OWLAxiom> inference : traced.getInferences())
                if (!inStructure.contains(key(inference)))
                    problems.add(taskFile + ": not in the structure: " + inference);
            System.out.println(calculus + " " + taskFile + ": " + structure.getInferences().size()
                    + " inferences, minimal proof of size " + minimalSize + ", traced " + tracedSize);
        }
        assertTrue(calculus + ":\n" + String.join("\n", problems), problems.isEmpty());
    }

    // an inference without premises is compared without its rule name: Nemo's trace gives it none
    private static List<Object> key(IInference<OWLAxiom> inference) {
        if (inference.getPremises().isEmpty())
            return Arrays.asList(inference.getConclusion());
        return Arrays.asList(inference.getConclusion(), inference.getRuleName(), new HashSet<>(inference.getPremises()));
    }

    private NemoDerivationStructureGenerator generator(OWLOntology ontology, ECalculus calculus) {
        NemoDerivationStructureGenerator generator = new NemoDerivationStructureGenerator(ontology);
        generator.setCalculus(calculus);
        generator.setNemoExecPath(nemo);
        return generator;
    }

    private OWLOntology ontology(OWLAxiom... axioms) throws Exception {
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLOntology ontology = manager.createOntology();
        for (OWLAxiom axiom : axioms)
            manager.addAxiom(ontology, axiom);
        assertFalse(ontology.getAxioms().isEmpty());
        return ontology;
    }

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/" + name));
    }

    private static IInference<OWLAxiom> readTask(String fileName) {
        String path = Thread.currentThread().getContextClassLoader().getResource(fileName).getPath();
        return JsonProofParser.getInstance().fromFile(new File(path)).getInferences().get(0);
    }
}
