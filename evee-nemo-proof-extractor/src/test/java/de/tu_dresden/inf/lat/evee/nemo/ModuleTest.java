package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;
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

/** The Nemo proof generators run Nemo on the STAR module of the ontology for the goal, plus X ⊑ X for its classes. */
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

    @Before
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
        expected.add(factory.getOWLSubClassOfAxiom(a, a));
        expected.add(factory.getOWLSubClassOfAxiom(c, c));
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
                factory.getOWLSubClassOfAxiom(a, a), factory.getOWLSubClassOfAxiom(c, c))),
                generator.prepareProof(goal).getAxioms());
    }

    /** with -Dnemo.path: the proof uses only axioms of the module, for each calculus */
    @Test
    public void proofFromTheModule() throws Exception {
        String nemo = System.getProperty("nemo.path");
        assumeTrue("set -Dnemo.path to the Nemo binary to run this test", nemo != null);
        for (ECalculus calculus : ECalculus.values()) {
            NemoProofGenerator generator = new NemoProofGenerator(ontology);
            generator.setCalculus(calculus);
            generator.setNemoExecPath(nemo);
            IProof<OWLAxiom> proof = generator.getProof(goal);
            assertEquals(calculus.toString(), goal, proof.getFinalConclusion());
            for (IInference<OWLAxiom> inference : proof.getInferences())
                if (ProofTools.isAsserted(inference))
                    assertTrue(calculus + ": " + inference, needed.contains(inference.getConclusion()));
        }
    }

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/" + name));
    }
}
