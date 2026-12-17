package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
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
        assumeTrue(new File("/bin/sh").canExecute(), "needs a POSIX shell");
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
                assertFalse(proof.isDone(), generator.getClass().getSimpleName() + " finished early");
                generator.cancel();
                try {
                    proof.get(10, TimeUnit.SECONDS);
                    assertTrue(false, "no exception after cancel()");
                } catch (java.util.concurrent.ExecutionException e) {
                    assertTrue(e.getCause() instanceof ProofGenerationException, e.getCause().toString());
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
