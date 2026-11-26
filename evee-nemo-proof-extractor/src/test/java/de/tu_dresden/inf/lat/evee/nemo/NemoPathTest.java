package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;

/** The path of the Nemo binary may be absolute or relative to the working directory, or a name in the PATH. */
public class NemoPathTest {

    @Test
    public void relativePathIsMadeAbsolute() throws Exception {
        NemoReasoner reasoner = new NemoReasoner();
        String relative = "bin" + File.separator + "nmo";
        reasoner.setNemoExecPath(relative);
        assertEquals(new File(relative).getAbsolutePath(), reasoner.nemoCommand());

        String absolute = new File(relative).getAbsolutePath();
        reasoner.setNemoExecPath(absolute);
        assertEquals(absolute, reasoner.nemoCommand());

        reasoner.setNemoExecPath("nmo");
        assertEquals("nmo", reasoner.nemoCommand());
    }

    @Test(expected = NemoExcecException.class)
    public void missingPath() throws Exception {
        new NemoReasoner().nemoCommand();
    }

    /** with -Dnemo.path, Nemo also runs from a path relative to the working directory */
    @Test
    public void proofWithRelativePath() throws Exception {
        String nemo = System.getProperty("nemo.path");
        assumeTrue("set -Dnemo.path to the Nemo binary to run this test", nemo != null);
        Path relative = Paths.get("").toAbsolutePath().relativize(Paths.get(nemo).toAbsolutePath());

        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLDataFactory factory = manager.getOWLDataFactory();
        OWLClass a = factory.getOWLClass(IRI.create("http://ex.org/A"));
        OWLClass b = factory.getOWLClass(IRI.create("http://ex.org/B"));
        OWLClass c = factory.getOWLClass(IRI.create("http://ex.org/C"));
        OWLOntology ontology = manager.createOntology();
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(a, b));
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(b, c));

        NemoProofGenerator generator = new NemoProofGenerator(ontology);
        generator.setCalculus(ECalculus.ELK);
        generator.setNemoExecPath(relative.toString());
        OWLAxiom goal = factory.getOWLSubClassOfAxiom(a, c);
        IProof<OWLAxiom> proof = generator.getProof(goal);
        assertEquals(goal, proof.getFinalConclusion());
    }
}
