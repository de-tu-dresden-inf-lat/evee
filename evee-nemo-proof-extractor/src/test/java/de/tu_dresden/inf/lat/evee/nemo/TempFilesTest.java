package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;

/** The Nemo proof generator leaves no temporary files, and works with a relative java.io.tmpdir. */
public class TempFilesTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final String nemo = System.getProperty("nemo.path");
    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();
    private String tmpdir;

    @Before
    public void saveTmpdir() {
        tmpdir = System.getProperty("java.io.tmpdir");
    }

    @After
    public void restoreTmpdir() {
        System.setProperty("java.io.tmpdir", tmpdir);
    }

    @Test
    public void noFilesLeft() throws Exception {
        assumeTrue("set -Dnemo.path to the Nemo binary to run this test", nemo != null);
        File temp = folder.newFolder("temp");
        System.setProperty("java.io.tmpdir", temp.getAbsolutePath());
        proveAC(nemo);
        assertArrayEquals(new String[0], temp.list());
    }

    /** Nemo fails, which a script stands in for */
    @Test
    public void noFilesLeftAfterAnError() throws Exception {
        assumeTrue("needs a POSIX shell", new File("/bin/sh").canExecute());
        Path script = folder.newFolder("bin").toPath().resolve("nmo");
        Files.write(script, "#!/bin/sh\nexit 1\n".getBytes(StandardCharsets.UTF_8));
        assertTrue(script.toFile().setExecutable(true));
        File temp = folder.newFolder("temp");
        System.setProperty("java.io.tmpdir", temp.getAbsolutePath());
        try {
            proveAC(script.toString());
            assertTrue("no exception", false);
        } catch (ProofGenerationException expected) {
        }
        assertArrayEquals(new String[0], temp.list());
    }

    /**
     * java.io.tmpdir is relative to the working directory of Java, but Nemo runs elsewhere; in a new JVM, since Java
     * reads the property only once
     */
    @Test
    public void relativeTmpdir() throws Exception {
        assumeTrue("set -Dnemo.path to the Nemo binary to run this test", nemo != null);
        Path temp = Files.createTempDirectory(Paths.get("target"), "relativeTmpdir");
        try {
            assertTrue(temp.toString(), !temp.isAbsolute());
            Process java = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(),
                    "-Djava.io.tmpdir=" + temp, "-Dnemo.path=" + nemo, "-cp", System.getProperty("java.class.path"),
                    TempFilesTest.class.getName()).redirectErrorStream(true).start();
            String output = new String(java.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(output, 0, java.waitFor());
            assertArrayEquals(new String[0], temp.toFile().list());
        } finally {
            try (Stream<Path> paths = Files.walk(temp)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList()))
                    Files.delete(path);
            }
        }
    }

    /** for relativeTmpdir */
    public static void main(String[] args) throws Exception {
        new TempFilesTest().proveAC(System.getProperty("nemo.path"));
    }

    // A ⊑ B, B ⊑ C ⊢ A ⊑ C
    private void proveAC(String nemoPath) throws Exception {
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLOntology ontology = manager.createOntology();
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(cls("A"), cls("B")));
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(cls("B"), cls("C")));
        OWLAxiom goal = factory.getOWLSubClassOfAxiom(cls("A"), cls("C"));
        NemoProofGenerator generator = new NemoProofGenerator(ontology);
        generator.setCalculus(ECalculus.ELK);
        generator.setNemoExecPath(nemoPath);
        assertEquals(goal, generator.getProof(goal).getFinalConclusion());
    }

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/" + name));
    }
}
