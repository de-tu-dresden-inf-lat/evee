package de.tu_dresden.inf.lat.evee.nemo;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import de.tu_dresden.inf.lat.evee.nemo.parser.tools.OWLHelper;
import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.formats.TurtleDocumentFormat;
import org.semanticweb.owlapi.model.*;

import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.json.JsonStringProofParser;

public class NemoReasoner {

    private static final Logger logger = LogManager.getLogger(NemoReasoner.class);
    private final OWLHelper owlHelper= OWLHelper.getInstance();

    private final String
            ELK_FILENAME = "elk",
            ENVELOPE_FILENAME = "envelope",
            TEXTBOOK_FILENAME = "textbook",
            NEMO_RULE_FILE_SUFFIX = ".rls",
            ONTOLOGY_EXPORT_FILE_NAME = "ont.ttl",
            // in the working directory of Nemo
            IMPORT_DIR = "import",
            EXPORT_DIR = "export",
            TRACE_FILE = "trace.json";
    
    //path to nemo executable
    private String nemoExecPath;

    private OWLOntology ontology;
    private Collection<OWLClassExpression> goalExpressions;
    
    public NemoReasoner(){
        this.goalExpressions = Collections.emptyList();
    }

      public NemoReasoner(OWLOntology ontology){
        this.goalExpressions = Collections.emptyList();
        this.ontology = ontology;
    }

    public void setNemoExecPath(String nemoExecPath){
        this.nemoExecPath = nemoExecPath;
    }

    public void setOntology(OWLOntology ontology){
        this.ontology = ontology;
    }

    public void setOptionalGoalExpressions(Collection<OWLClassExpression> expressions){
        this.goalExpressions = new HashSet<>(expressions);
    }

    public IProof<String> proof(String axiom, ECalculus calculus) throws IOException, NemoExcecException {
        logger.debug("generating proof");

        if(ontology == null)
            throw new NemoExcecException("no ontology found. call setOntology()");

        // a new working directory for Nemo, deleted afterwards; the property is read on each run and made absolute
        Path workDir = Files.createTempDirectory(Paths.get(System.getProperty("java.io.tmpdir")).toAbsolutePath(),
                "nemo");
        try {
            prepareImportDir(workDir, ontology, this.goalExpressions);
            File ruleFile = prepareRuleFile(workDir, getRuleFileName(calculus));

            logger.debug("running nemo");
            int exitCode = runNemo(workDir, ruleFile.getName(), axiom);
            if (exitCode != 0)
               throw new NemoExcecException("error running nemo. Exit code " + exitCode);

            JsonStringProofParser proofParser = JsonStringProofParser.getInstance();
            IProof<String> proof = proofParser.fromFile(workDir.resolve(TRACE_FILE).toFile());
            if (proof == null)
                throw new IOException("Error reading nemo trace file");

            return proof;
        } finally {
            deleteRecursively(workDir);
        }
    }

    /** deletes a file or directory with its contents, if it exists */
    static void deleteRecursively(Path path) throws IOException {
        if (path == null || !Files.exists(path))
            return;
        try (Stream<Path> paths = Files.walk(path)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList()))
                Files.delete(p);
        }
    }
    String getRuleFileName(ECalculus calculus){
        switch (calculus) {
            case ELK:
                return ELK_FILENAME;
            case ENVELOPE:
                return ENVELOPE_FILENAME;
            case TEXTBOOK:
                return TEXTBOOK_FILENAME;
            default:
                return "";
        }
    }

    File prepareRuleFile(Path workDir, String ruleFile) throws IOException{
        
            // the rule files are in the package of this class, so that the Protégé plugin embeds them with it
            try(InputStream isSrcFile =  NemoReasoner.class.getResourceAsStream(ruleFile + NEMO_RULE_FILE_SUFFIX)){
                if(isSrcFile == null)
                    throw new FileNotFoundException("Could not locate the rule file");

            File ruleDstFile = workDir.resolve(ruleFile + NEMO_RULE_FILE_SUFFIX).toFile();

            Files.copy(isSrcFile, ruleDstFile.toPath(), StandardCopyOption.REPLACE_EXISTING);

            return ruleDstFile;
        }
    }

    Path prepareImportDir(Path workDir, OWLOntology ontology, Collection<OWLClassExpression> goalExpressions) throws IOException {
        OWLOntology extended = extendOntology(ontology, goalExpressions);

        Path importDir = Files.createDirectory(workDir.resolve(IMPORT_DIR));

        File ontFile = new File(importDir + "/" + ONTOLOGY_EXPORT_FILE_NAME);
        try{
            extended.saveOntology(new TurtleDocumentFormat(), IRI.create(ontFile.toURI()));
        }catch(OWLOntologyStorageException e){
            throw new IOException("error saving Ontology to file: ", e);
        }

        return importDir;
    }

    // a copy of the ontology with the axioms X SubClassOf X for the goal expressions; the ontology itself stays unchanged
    private OWLOntology extendOntology(OWLOntology ontology, Collection<OWLClassExpression> owlClassExpressions) throws IOException {
        OWLOntologyManager m = OWLManager.createOWLOntologyManager();
        OWLOntology extended;
        try{
            extended = m.createOntology();
        }catch(OWLOntologyCreationException e){
            throw new IOException("error copying the ontology: ", e);
        }
        for(OWLAxiom axiom : ontology.getAxioms())
            m.addAxiom(extended, axiom);
        owlClassExpressions.forEach(expression->{
            m.addAxiom(extended,owlHelper.getOWLSubClassOfAxiom(expression, expression));
        });
        return extended;
    }

    /*
     * the command that starts Nemo: a path with a directory, absolute or relative to the working directory, made
     * absolute, since Nemo runs in its working directory; a bare name is looked up in the PATH
     */
    String nemoCommand() throws NemoExcecException {
        if (nemoExecPath == null || nemoExecPath.isEmpty())
            throw new NemoExcecException("no path to the NEMO executable. call setNemoExecPath()");
        if (!nemoExecPath.contains(File.separator))
            return nemoExecPath;
        return new File(nemoExecPath).getAbsolutePath();
    }

    // runs Nemo in the working directory, with paths relative to it
    private int runNemo(Path workDir, String ruleFile, String axiom) throws NemoExcecException {
        ProcessBuilder pb = new ProcessBuilder(nemoCommand(), "-I", IMPORT_DIR, ruleFile, "--trace-output",
                TRACE_FILE, "--trace", axiom, "-D", EXPORT_DIR).inheritIO();

        pb.directory(workDir.toFile());
         
        int exitCode;
        try{
            Process p = pb.start();
            exitCode = p.waitFor();
        }
        catch(IOException i){
            throw new NemoExcecException("No NEMO executable at " + nemoExecPath);
        }
        catch(Exception e){
            throw new NemoExcecException("error running nemo: " + e, e);
        }

        return exitCode;
    }
}