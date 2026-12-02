package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;

/** cancel() stops the Nemo process; a script that sleeps stands in for Nemo, so the test runs without Nemo */
public class CancelTest {

    @Test
    public void cancelStopsNemo() throws Exception {
        assumeTrue("needs a POSIX shell", new File("/bin/sh").canExecute());
        Path dir = Files.createTempDirectory("cancelTest");
        Path script = dir.resolve("nmo");
        Files.write(script, "#!/bin/sh\nexec sleep 60\n".getBytes(StandardCharsets.UTF_8));
        assertTrue(script.toFile().setExecutable(true));

        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLDataFactory factory = manager.getOWLDataFactory();
        OWLOntology ontology = manager.createOntology();
        OWLAxiom ab = factory.getOWLSubClassOfAxiom(factory.getOWLClass(IRI.create("http://ex.org/A")),
                factory.getOWLClass(IRI.create("http://ex.org/B")));
        manager.addAxiom(ontology, ab);

        for (AbstractNemoProofGenerator generator : new AbstractNemoProofGenerator[]{
                new NemoProofGenerator(ontology), new NemoDerivationStructureGenerator(ontology)}) {
            generator.setNemoExecPath(script.toString());
            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                long start = System.nanoTime();
                Future<?> proof = executor.submit(() -> generator.getProof(ab));
                Thread.sleep(1000);
                assertFalse(generator.getClass().getSimpleName() + " finished early", proof.isDone());
                generator.cancel();
                try {
                    proof.get(10, TimeUnit.SECONDS);
                    assertTrue("no exception after cancel()", false);
                } catch (java.util.concurrent.ExecutionException e) {
                    assertTrue(e.getCause().toString(), e.getCause() instanceof ProofGenerationException);
                }
                assertTrue(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start) < 20);
                assertFalse(generator.successful());
            } finally {
                executor.shutdownNow();
            }
        }
        NemoReasoner.deleteRecursively(dir);
    }
}
