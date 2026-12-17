package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.tools.ProofTools;
import uk.ac.manchester.cs.owlapi.modularity.SyntacticLocalityModuleExtractor;

/** The Nemo proof generators run Nemo on the STAR module of the ontology for the goal, plus declarations of its classes. */
public class ModuleTest {

    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();
    private final OWLClass a = cls("A"), b = cls("B"), c = cls("C"), d = cls("D"), e = cls("E");
    private final OWLObjectProperty r = factory.getOWLObjectProperty(IRI.create("http://ex.org/r"));

    // A ⊑ ∃r.B, ∃r.B ⊑ C: needed for A ⊑ C; D ⊑ E and B ⊑ D are not
    private final Set<OWLAxiom> needed = new HashSet<>(Arrays.asList(
            factory.getOWLSubClassOfAxiom(a, factory.getOWLObjectSomeValuesFrom(r, b)),
            factory.getOWLSubClassOfAxiom(factory.getOWLObjectSomeValuesFrom(r, b), c)));
    private final Set<OWLAxiom> notNeeded = new HashSet<>(Arrays.asList(
            factory.getOWLSubClassOfAxiom(d, e),
            factory.getOWLSubClassOfAxiom(b, d)));
    private final OWLAxiom goal = factory.getOWLSubClassOfAxiom(a, c);

    private OWLOntology ontology;

    @BeforeEach
    public void createOntology() throws Exception {
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        ontology = manager.createOntology(IRI.create("http://ex.org/o"));
        for (OWLAxiom axiom : needed)
            manager.addAxiom(ontology, axiom);
        for (OWLAxiom axiom : notNeeded)
            manager.addAxiom(ontology, axiom);
    }

    @Test
    public void moduleOfTheGoal() throws Exception {
        Set<OWLAxiom> before = new HashSet<>(ontology.getAxioms());
        NemoProofGenerator generator = new NemoProofGenerator(ontology);

        OWLOntology module = generator.prepareProof(goal);

        Set<OWLAxiom> expected = new HashSet<>(needed);
        expected.add(factory.getOWLDeclarationAxiom(a));
        expected.add(factory.getOWLDeclarationAxiom(c));
        assertEquals(expected, module.getAxioms());
        assertNotSame(ontology.getOWLOntologyManager(), module.getOWLOntologyManager());
        assertEquals(before, ontology.getAxioms());
        assertEquals(1, ontology.getOWLOntologyManager().getOntologies().size());
    }

    /** the module extractor is made anew for a new ontology */
    @Test
    public void newOntology() throws Exception {
        NemoProofGenerator generator = new NemoProofGenerator(ontology);
        generator.prepareProof(goal);

        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLOntology other = manager.createOntology();
        manager.addAxiom(other, factory.getOWLSubClassOfAxiom(a, c));
        manager.addAxiom(other, factory.getOWLSubClassOfAxiom(d, e));
        generator.setOntology(other);

        assertEquals(new HashSet<>(Arrays.asList(factory.getOWLSubClassOfAxiom(a, c),
                factory.getOWLDeclarationAxiom(a), factory.getOWLDeclarationAxiom(c))),
                generator.prepareProof(goal).getAxioms());
    }

    /** setOntology after a change of the ontology gives the new module */
    @Test
    public void changedOntology() throws Exception {
        NemoProofGenerator generator = new NemoProofGenerator(ontology);
        generator.prepareProof(goal);

        OWLAxiom added = factory.getOWLSubClassOfAxiom(a, c);
        ontology.getOWLOntologyManager().addAxiom(ontology, added);
        generator.setOntology(ontology);

        assertTrue(generator.prepareProof(goal).getAxioms().contains(added));
    }

    /** generators with a shared cache create one extractor, until the cache is cleared */
    @Test
    public void sharedExtractor() throws Exception {
        AtomicInteger created = new AtomicInteger();
        ModuleExtractorCache cache = new ModuleExtractorCache() {
            @Override
            protected SyntacticLocalityModuleExtractor createExtractor(OWLOntology ontology) {
                created.incrementAndGet();
                return super.createExtractor(ontology);
            }
        };
        List<AbstractNemoProofGenerator> generators = Arrays.asList(new NemoProofGenerator(),
                new NemoDerivationStructureGenerator());
        for (AbstractNemoProofGenerator generator : generators) {
            generator.setModuleExtractorCache(cache);
            generator.setOntology(ontology);
            generator.prepareProof(goal);
            generator.setOntology(ontology);
            generator.prepareProof(goal);
        }
        assertEquals(1, created.get());

        OWLAxiom added = factory.getOWLSubClassOfAxiom(a, c);
        ontology.getOWLOntologyManager().addAxiom(ontology, added);
        cache.clear();
        for (AbstractNemoProofGenerator generator : generators)
            assertTrue(generator.prepareProof(goal).getAxioms().contains(added));
        assertEquals(2, created.get());
    }

    /** with -Dnemo.path: the proof uses only axioms of the module, for each calculus */
    @Test
    public void proofFromTheModule() throws Exception {
        String nemo = System.getProperty("nemo.path");
        assumeTrue(nemo != null, "set -Dnemo.path to the Nemo binary to run this test");
        for (ECalculus calculus : ECalculus.values()) {
            NemoProofGenerator generator = new NemoProofGenerator(ontology);
            generator.setCalculus(calculus);
            generator.setNemoExecPath(nemo);
            IProof<OWLAxiom> proof = generator.getProof(goal);
            assertEquals(goal, proof.getFinalConclusion(), calculus.toString());
            for (IInference<OWLAxiom> inference : proof.getInferences())
                if (ProofTools.isAsserted(inference))
                    assertTrue(needed.contains(inference.getConclusion()), calculus + ": " + inference);
        }
    }

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/" + name));
    }
}
