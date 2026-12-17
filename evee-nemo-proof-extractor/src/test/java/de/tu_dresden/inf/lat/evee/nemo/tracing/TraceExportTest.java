package de.tu_dresden.inf.lat.evee.nemo.tracing;

import de.tu_dresden.inf.lat.evee.nemo.parser.EnvelopeAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.NemoProofParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.exceptions.ConceptTranslationError;
import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.tools.ProofTools;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Facts that Nemo exports for a traced program are read into inferences, which translate into OWL. */
public class TraceExportTest {

    @TempDir
    Path folder;

    private static final String NF = "http://rulewerk.semantic-web.org/normalForm/";
    private static final String EX = "http://ex.org/";
    private static final String OWL = "http://www.w3.org/2002/07/owl#";
    private static final String RDFS = "http://www.w3.org/2000/01/rdf-schema#";

    // a part of the envelope calculus
    private static final String PROGRAM = "@prefix nf: <" + NF + "> .\n"
            + "@prefix owl: <" + OWL + "> .\n"
            + "@prefix rdfs: <" + RDFS + "> .\n"
            + "@import TRIPLE :- rdf{resource=\"ont.ttl\"} .\n"
            + "#[name(\"init\")]\n"
            + "S(?C,?C) :- nf:class(?C) .\n"
            + "#[name(\"C1\")]\n"
            + "S(?C,?E) :- S(?C,?D), nf:subClassOf(?D,?E) .\n"
            + "#[name(\"C3\")]\n"
            + "R(?C,?R,?E) :- S(?C,?D), nf:supClassEx(?D,?R,?E) .\n"
            + "#[name(\"taut\")]\n"
            + "nf:supClassEx(?D,?R,?E) :- TRIPLE(?D,owl:someValuesFrom,?E), TRIPLE(?D,owl:onProperty,?R) .\n"
            + "nf:subClassOf(?C,?D) :- TRIPLE(?C,rdfs:subClassOf,?D) .\n"
            + "#[name(\"disjoint\")]\n"
            + "TRIPLE(!C, owl:intersectionOf, ?X), TRIPLE(!C,rdfs:subClassOf, owl:Nothing) :- TRIPLE(?X,owl:disjointWith,?Y) .\n";

    private static final String A = "<" + EX + "A>", B = "<" + EX + "B>", r = "<" + EX + "r>";

    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();

    @Test
    public void csvValues() {
        assertEquals(Arrays.asList("http://ex.org/A", "_:0", "a, \"b\"", ""), TraceExport.splitCsvLine("http://ex.org/A,_:0,\"a, \"\"b\"\"\","));
        assertEquals("<http://ex.org/A>", TraceExport.toTraceTerm("http://ex.org/A"));
        assertEquals("_:12", TraceExport.toTraceTerm("_:12"));
        assertEquals("5", TraceExport.toTraceTerm("5"));
    }

    @Test
    public void instantiate() {
        TracedProgram traced = tracedProgram();
        assertEquals(Collections.singletonList(new Inference<>("R(" + A + ", " + r + ", " + B + ")", "C3",
                        Arrays.asList("S(" + A + ", _:0)", NF + "supClassEx(_:0, " + r + ", " + B + ")"))),
                traced.instantiate(predicate(traced, "C3"), Arrays.asList(A, "_:0", r, B)));

        // the null of the head gets the value of its variable, and each head atom its own inference
        List<String> premises = Collections.singletonList("TRIPLE(<" + EX + "E>, <" + OWL + "disjointWith>, <" + EX + "F>)");
        assertEquals(Arrays.asList(
                        new Inference<>("TRIPLE(_:5, <" + OWL + "intersectionOf>, <" + EX + "E>)", "disjoint", premises),
                        new Inference<>("TRIPLE(_:5, <" + RDFS + "subClassOf>, <" + OWL + "Nothing>)", "disjoint", premises)),
                traced.instantiate(predicate(traced, "disjoint"), Arrays.asList("<" + EX + "E>", "<" + EX + "F>", "_:5")));

        try {
            traced.instantiate(predicate(traced, "C3"), Arrays.asList(A, B));
            fail();
        } catch (IllegalArgumentException expected) {
        }
    }

    /** A ⊑ B and B ⊑ ∃r.C, so A ⊑ ∃r.C, written as Nemo would export it */
    @Test
    public void readAndTranslate() throws Exception {
        TracedProgram traced = tracedProgram();
        Path dir = Files.createTempDirectory(folder, "test");
        Map<String, String> csv = new HashMap<>();
        csv.put("init", "http://ex.org/A\n");
        csv.put("C1", "http://ex.org/A,http://ex.org/A,http://ex.org/B\n"
                + "http://ex.org/A,http://ex.org/B,_:0\n");
        csv.put("C3", "http://ex.org/A,_:0,http://ex.org/r,http://ex.org/C\n");
        csv.put("taut", "_:0,http://ex.org/C,http://ex.org/r\n");
        csv.put(null, "http://ex.org/A,http://ex.org/B\n"
                + "http://ex.org/B,_:0\n");
        csv.put("disjoint", "");
        for (Map.Entry<String, String> file : csv.entrySet())
            write(dir, predicate(traced, file.getKey()), file.getValue());
        write(dir, "TRIPLE", tripleCsv("http://ex.org/C"));

        TraceExport export = TraceExport.read(traced, dir);
        assertEquals(4, export.getFacts().size());
        assertTrue(export.getFacts().contains("TRIPLE(_:0, <" + OWL + "onProperty>, " + r + ")"),
                export.getFacts().toString());
        String asserted = "TRIPLE(" + B + ", <" + RDFS + "subClassOf>, _:0)";
        assertTrue(export.getInferences().contains(new Inference<>(asserted, ProofTools.ASSERTED_1, Collections.emptyList())));
        assertTrue(export.getInferences().contains(new Inference<>("S(" + A + ", _:0)", "C1",
                Arrays.asList("S(" + A + ", " + B + ")", NF + "subClassOf(" + B + ", _:0)"))));
        assertEquals(7 + 4, export.getInferences().size());

        NemoProofParser parser = new NemoProofParser();
        parser.setAtomParser(new EnvelopeAtomParser());
        parser.initFacts(export.getFacts());
        Set<IInference<OWLAxiom>> inferences = new HashSet<>();
        for (IInference<String> inference : export.getInferences()) {
            IInference<OWLAxiom> owl = parser.toInferenceOWL(inference);
            if (owl != null)
                inferences.add(owl);
        }
        OWLClass a = cls("A"), b = cls("B");
        OWLClassExpression rC = some("r", "C");
        OWLAxiom aB = factory.getOWLSubClassOfAxiom(a, b), bRC = factory.getOWLSubClassOfAxiom(b, rC);
        // the inferences whose conclusion is among their premises are left out: the second rule turns the
        // asserted TRIPLEs into nf:subClassOf, C1 with S(A,A), and C3, which only reads ∃r.C as R(A,r,C)
        Set<IInference<OWLAxiom>> expected = new HashSet<>(Arrays.asList(
                new Inference<>(factory.getOWLSubClassOfAxiom(a, a), "init", Collections.emptyList()),
                new Inference<>(factory.getOWLSubClassOfAxiom(a, rC), "C1", Arrays.asList(aB, bRC)),
                new Inference<>(factory.getOWLSubClassOfAxiom(rC, rC), "taut", Collections.emptyList()),
                new Inference<>(aB, ProofTools.ASSERTED_1, Collections.emptyList()),
                new Inference<>(bRC, ProofTools.ASSERTED_1, Collections.emptyList())));
        assertEquals(expected, inferences);
    }

    /** translations are cached per atom, and only as long as the facts that give the placeholders their meaning */
    @Test
    public void translationCache() throws Exception {
        TracedProgram traced = tracedProgram();
        CountingAtomParser atomParser = new CountingAtomParser();
        NemoProofParser parser = new NemoProofParser();
        parser.setAtomParser(atomParser);
        parser.initFacts(facts(traced, "http://ex.org/C"));
        IInference<String> c1 = new Inference<>("S(" + A + ", _:0)", "C1",
                Arrays.asList("S(" + A + ", " + B + ")", NF + "subClassOf(" + B + ", _:0)"));
        IInference<OWLAxiom> first = parser.toInferenceOWL(c1);
        assertEquals(factory.getOWLSubClassOfAxiom(cls("A"), some("r", "C")), first.getConclusion());
        assertEquals(3, atomParser.calls);
        assertEquals(first, parser.toInferenceOWL(c1));
        assertEquals(3, atomParser.calls);

        // in another export, _:0 stands for ∃r.D
        parser.initFacts(facts(traced, "http://ex.org/D"));
        assertEquals(factory.getOWLSubClassOfAxiom(cls("A"), some("r", "D")), parser.toInferenceOWL(c1).getConclusion());
        assertEquals(6, atomParser.calls);
    }

    private static class CountingAtomParser extends EnvelopeAtomParser {
        int calls;

        @Override
        public OWLAxiom toOwlAxiom(String atom) throws ProofNotSupportedException, ConceptTranslationError {
            calls++;
            return super.toOwlAxiom(atom);
        }
    }

    /** the TRIPLE facts of A ⊑ B and B ⊑ ∃r.filler */
    private static String tripleCsv(String filler) {
        return "http://ex.org/A," + RDFS + "subClassOf,http://ex.org/B\n"
                + "http://ex.org/B," + RDFS + "subClassOf,_:0\n"
                + "_:0," + OWL + "someValuesFrom," + filler + "\n"
                + "_:0," + OWL + "onProperty,http://ex.org/r\n";
    }

    private List<String> facts(TracedProgram traced, String filler) throws Exception {
        Path dir = Files.createTempDirectory(folder, "test");
        for (String predicate : traced.getTracedRules().keySet())
            write(dir, predicate, "");
        write(dir, "TRIPLE", tripleCsv(filler));
        return TraceExport.read(traced, dir).getFacts();
    }

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create(EX + name));
    }

    private OWLClassExpression some(String property, String filler) {
        return factory.getOWLObjectSomeValuesFrom(factory.getOWLObjectProperty(IRI.create(EX + property)), cls(filler));
    }

    private static TracedProgram tracedProgram() {
        return new TracedProgram(RuleProgram.parse(PROGRAM), new EnvelopeAtomParser().getAxiomPredicates());
    }

    /** the tracing predicate of the rule with this name, or of the rule without name */
    private static String predicate(TracedProgram traced, String name) {
        for (Map.Entry<String, Rule> rule : traced.getTracedRules().entrySet())
            if (Objects.equals(rule.getValue().getName(), name))
                return rule.getKey();
        throw new AssertionError("no rule " + name);
    }

    private static void write(Path dir, String predicate, String content) throws Exception {
        Files.write(dir.resolve(TracedProgram.exportFileName(predicate)), content.getBytes(StandardCharsets.UTF_8));
    }
}
