package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.json.JsonProofParser;
import de.tu_dresden.inf.lat.evee.proofs.json.JsonProofWriter;
import de.tu_dresden.inf.lat.evee.proofs.tools.evaluators.CorrectnessEvaluator;

public class ProofTest {

    // the path of the Nemo binary, e.g. mvn test -DskipTests=false -Dnemo.path=/path/to/nmo
    private final String nemoPath = System.getProperty("nemo.path");

    @BeforeEach
    public void requireNemo(){
        assumeTrue(nemoPath != null, "set -Dnemo.path to the Nemo binary to run these tests");
    }

    private final String [] taskFiles = {
        "task_disjoint.json",
        "task_EL.json",
        "task_EL_simple.json",
        "task_roleChain_concat.json",
        "task_roleChain_simple.json",
        "task_roleChain.json",
        "task_roleInc.json",
        "task_transProp.json",
        "task00001.json",
        "task00003.json",
        "task00024.json",
        "task00200.json"
    };

    // without role chains and transitivity, which the Hofmann calculus doesn't support
    private final String [] taskFilesHofmann = {
        "task_disjoint.json",
        "task_EL.json",
        "task_EL_simple.json",
        "task_roleInc.json",
        "task00001.json",
        "task00003.json",
        "task00024.json",
        "task00200.json"
    };

       private final String [] taskFilesTextbook = {
        "task_disjoint.json",
        "task_EL.json",
        "task_EL_simple.json",
        "task00001.json",
        "task00003.json",
        "task_roleInc.json",
        "task00024.json",
        "task00200.json"
    };

    @Test
    public void testAllTasks_ELK() throws OWLOntologyCreationException, ProofGenerationException{
 
        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();

        for(String taskFile : taskFiles){
            System.out.println("-------- runnning task "+ taskFile+ " ---------");

            IInference<OWLAxiom> task = readTask(taskFile);
            IProof<OWLAxiom> proof = runTask(task, ECalculus.ELK);
            evaluator.setTask(task);

            assertTrue(evaluator.evaluate(proof)==1d);
        }
    }

    @Test
    public void testAllTasks_ENVELOPE() throws OWLOntologyCreationException, ProofGenerationException{
 
        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();

        for(String taskFile : taskFiles){
            System.out.println("-------- runnning task "+ taskFile+ " ---------");

            IInference<OWLAxiom> task = readTask(taskFile);
            IProof<OWLAxiom> proof = runTask(task, ECalculus.ENVELOPE);
            evaluator.setTask(task);

            assertTrue(evaluator.evaluate(proof)==1d);
        }
    }

    @Test
    public void testAllTasks_TEXTBOOK() throws OWLOntologyCreationException, ProofGenerationException{
 
        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();

        for(String taskFile : taskFilesTextbook){
            System.out.println("-------- runnning task "+ taskFile+ " ---------");

            IInference<OWLAxiom> task = readTask(taskFile);
            IProof<OWLAxiom> proof = runTask(task, ECalculus.TEXTBOOK);
            evaluator.setTask(task);

            assertTrue(evaluator.evaluate(proof)==1d);
        }
    }

    @Test
    public void testAllTasks_HOFMANN() throws OWLOntologyCreationException, ProofGenerationException{
        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();

        for(String taskFile : taskFilesHofmann){
            System.out.println("-------- runnning task "+ taskFile+ " ---------");

            IInference<OWLAxiom> task = readTask(taskFile);
            IProof<OWLAxiom> proof = runTask(task, ECalculus.HOFMANN);
            evaluator.setTask(task);

            assertTrue(evaluator.evaluate(proof)==1d, taskFile);
        }
    }

    //for dev purposes
    //@Disabled("For dev purposes")
    @Test
    public void testTask() throws OWLOntologyCreationException, ProofGenerationException{
        IInference<OWLAxiom> task = readTask(  "task00024.json");
        IProof<OWLAxiom> proof = runTask(task, ECalculus.TEXTBOOK);

        System.out.println(proof.toString());
        System.out.println("final conclusion: " + proof.getFinalConclusion());

        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();
        evaluator.setTask(task);
        assertTrue(evaluator.evaluate(proof)==1d);
    }

//    @Disabled("For dev purposes")
    @Test
    public void testTask2() throws OWLOntologyCreationException, ProofGenerationException{
        IInference<OWLAxiom> task = readTask(  "task_unsup01.json");
        IProof<OWLAxiom> proof = runTask(task, ECalculus.ELK);

        System.out.println(proof.toString());
        System.out.println("final conclusion: " + proof.getFinalConclusion());

        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();
        evaluator.setTask(task);
        assertEquals(1d, evaluator.evaluate(proof), 0.0);
    }


    /**
     * The trace derives class(A) from an axiom about A that the proof doesn't need, whose class expression isn't in the
     * trace; found with Nemo 0.10.1, may depend on Nemo's choice of derivation.
     */
    @Test
    public void unusedAxiomsInTrace() throws OWLOntologyCreationException, ProofGenerationException {
        OWLDataFactory factory = OWLManager.getOWLDataFactory();
        OWLClass a = cls("A"), b = cls("B"), c = cls("C"), e = cls("E"), f = cls("F");
        OWLObjectProperty r = factory.getOWLObjectProperty(IRI.create("http://ex.org/r"));
        List<IInference<OWLAxiom>> tasks = Arrays.asList(
                new Inference<>(factory.getOWLSubClassOfAxiom(a, c), "task", Arrays.asList(
                        factory.getOWLSubClassOfAxiom(a, factory.getOWLObjectIntersectionOf(c, e)),
                        factory.getOWLSubClassOfAxiom(a, factory.getOWLObjectIntersectionOf(b, c)))),
                new Inference<>(factory.getOWLSubClassOfAxiom(a, f), "task", Arrays.asList(
                        factory.getOWLSubClassOfAxiom(factory.getOWLObjectSomeValuesFrom(r, a), a),
                        factory.getOWLSubClassOfAxiom(a, factory.getOWLObjectIntersectionOf(f,
                                factory.getOWLObjectSomeValuesFrom(r, c))))));
        CorrectnessEvaluator evaluator = new CorrectnessEvaluator();
        for (IInference<OWLAxiom> task : tasks)
            for (ECalculus calculus : ECalculus.values()) {
                evaluator.setTask(task);
                assertEquals(1d, evaluator.evaluate(runTask(task, calculus)), 0.0,
                        calculus + ": " + task.getConclusion());
            }
    }

    //for dev purposes
    @Disabled
    @Test
    public void exportProofJson() throws Exception{
        IInference<OWLAxiom> task = readTask(  "task_unsup02.json");
        IProof<OWLAxiom> proof = runTask(task, ECalculus.ELK);

        JsonProofWriter<OWLAxiom> jsonWriter = new JsonProofWriter<>();
        try{
            jsonWriter.writeToFile(proof, "filePath");
        }catch(Exception e){
            System.out.println(e);
        }
    }

    private IProof<OWLAxiom> runTask(IInference<OWLAxiom> task, ECalculus calculus) throws ProofGenerationException, OWLOntologyCreationException{
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();

        OWLOntology ontology = manager.createOntology();
		manager.addAxioms(ontology, new HashSet<OWLAxiom>(task.getPremises()));

        NemoProofGenerator generator = new NemoProofGenerator(ontology);
        generator.setCalculus(calculus);
        generator.setNemoExecPath(nemoPath);

        return generator.getProof(task.getConclusion());
    }

    private static OWLClass cls(String name) {
        return OWLManager.getOWLDataFactory().getOWLClass(IRI.create("http://ex.org/" + name));
    }

    private IInference<OWLAxiom> readTask(String fileName){
        String path = Thread.currentThread().getContextClassLoader().getResource(fileName).getPath();
        File taskFile = new File(path);

        return JsonProofParser.getInstance().fromFile(taskFile).getInferences().get(0);
    }

}
