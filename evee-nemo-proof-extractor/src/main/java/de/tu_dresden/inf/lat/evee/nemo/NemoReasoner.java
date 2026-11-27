package de.tu_dresden.inf.lat.evee.nemo;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;
import org.semanticweb.owlapi.formats.TurtleDocumentFormat;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyStorageException;

import de.tu_dresden.inf.lat.evee.nemo.tracing.TraceExport;
import de.tu_dresden.inf.lat.evee.nemo.tracing.TracedProgram;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.json.JsonStringProofParser;

/**
 * Runs Nemo on an ontology and a rule program. Each run has its own temporary working directory, which is deleted
 * afterwards.
 */
public class NemoReasoner {

    private static final Logger logger = LogManager.getLogger(NemoReasoner.class);

    // the names in the working directory; the rule programs import the ontology as ont.ttl
    private static final String IMPORT_DIR = "import", ONTOLOGY_FILE = "ont.ttl", EXPORT_DIR = "export",
            PROGRAM_FILE = "program.rls", TRACE_FILE = "trace.json", OUTPUT_FILE = "output.txt";
    // how much of Nemo's output an exception shows
    private static final int OUTPUT_IN_EXCEPTION = 2000;

    private String nemoExecPath;
    private volatile Process process;
    private volatile boolean cancelled;

    public void setNemoExecPath(String nemoExecPath) {
        this.nemoExecPath = nemoExecPath;
    }

    /** the trace of Nemo for the goal atom */
    public IProof<String> proof(OWLOntology ontology, String program, String goal) throws IOException,
            NemoExecException {
        Path workDir = createWorkDir(ontology, program);
        try {
            runNemo(workDir, "--export", "none", "--trace", goal, "--trace-output", TRACE_FILE);
            IProof<String> proof = JsonStringProofParser.getInstance().fromFile(workDir.resolve(TRACE_FILE).toFile());
            if (proof == null)
                throw new IOException("error reading the trace of Nemo");
            return proof;
        } finally {
            deleteRecursively(workDir);
        }
    }

    /** the facts that the program exports */
    public TraceExport export(OWLOntology ontology, TracedProgram program) throws IOException, NemoExecException {
        Path workDir = createWorkDir(ontology, program.getText());
        try {
            runNemo(workDir);
            return TraceExport.read(program, workDir.resolve(EXPORT_DIR));
        } finally {
            deleteRecursively(workDir);
        }
    }

    /** stops the running Nemo process; proof or export then throws an exception */
    public void cancel() {
        cancelled = true;
        // a local copy, since runNemo may set the field to null in between
        Process running = process;
        if (running != null)
            running.destroy();
    }

    /** undoes cancel() for the next run */
    public void resetCancelled() {
        cancelled = false;
    }

    /** deletes a file or directory with its contents, if it exists */
    public static void deleteRecursively(Path path) throws IOException {
        if (path == null || !Files.exists(path))
            return;
        try (Stream<Path> paths = Files.walk(path)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList()))
                Files.delete(p);
        }
    }

    /*
     * the command that starts Nemo: a path with a directory, absolute or relative to the working directory of Java,
     * made absolute, since Nemo runs in another directory; a bare name is looked up in the PATH
     */
    String nemoCommand() throws NemoExecException {
        if (nemoExecPath == null || nemoExecPath.isEmpty())
            throw new NemoExecException("no path to the NEMO executable. call setNemoExecPath()");
        if (!nemoExecPath.contains(File.separator))
            return nemoExecPath;
        return new File(nemoExecPath).getAbsolutePath();
    }

    /*
     * a new temporary directory with the ontology in import/ and the program; the property is read on each run, and
     * made absolute, since Nemo runs in this directory
     */
    private static Path createWorkDir(OWLOntology ontology, String program) throws IOException {
        Path workDir = Files.createTempDirectory(Paths.get(System.getProperty("java.io.tmpdir")).toAbsolutePath(),
                "nemo");
        boolean prepared = false;
        try {
            Path importDir = Files.createDirectory(workDir.resolve(IMPORT_DIR));
            try {
                ontology.saveOntology(new TurtleDocumentFormat(), IRI.create(importDir.resolve(ONTOLOGY_FILE).toUri()));
            } catch (OWLOntologyStorageException e) {
                throw new IOException("error saving the ontology for Nemo", e);
            }
            Files.write(workDir.resolve(PROGRAM_FILE), program.getBytes(StandardCharsets.UTF_8));
            prepared = true;
            return workDir;
        } finally {
            if (!prepared)
                deleteRecursively(workDir);
        }
    }

    /*
     * runs Nemo in the working directory on the program, with import/ and export/ and further options; its output
     * goes to a file, which is read only for the debug log or an error
     */
    private void runNemo(Path workDir, String... options) throws NemoExecException, IOException {
        List<String> command = new ArrayList<>(Arrays.asList(nemoCommand(), "-I", IMPORT_DIR, "-D", EXPORT_DIR));
        command.addAll(Arrays.asList(options));
        command.add(PROGRAM_FILE);
        Path output = workDir.resolve(OUTPUT_FILE);
        ProcessBuilder builder = new ProcessBuilder(command).directory(workDir.toFile()).redirectErrorStream(true)
                .redirectOutput(output.toFile());

        int exitCode;
        try {
            process = builder.start();
            if (cancelled)
                process.destroy();
            exitCode = process.waitFor();
        } catch (IOException e) {
            throw new NemoExecException("No NEMO executable at " + nemoExecPath, e);
        } catch (InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new NemoExecException("interrupted while running nemo", e);
        } finally {
            process = null;
        }

        boolean failed = exitCode != 0 && !cancelled;
        String text = logger.isDebugEnabled() || failed
                ? new String(Files.readAllBytes(output), StandardCharsets.UTF_8) : null;
        if (logger.isDebugEnabled())
            logger.debug("nemo output:\n" + text);
        if (cancelled)
            throw new NemoExecException("nemo was cancelled");
        if (failed)
            throw new NemoExecException("error running nemo. Exit code " + exitCode + ":\n"
                    + (text.length() > OUTPUT_IN_EXCEPTION
                    ? "..." + text.substring(text.length() - OUTPUT_IN_EXCEPTION) : text));
    }
}
