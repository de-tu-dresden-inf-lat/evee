package de.tu_dresden.inf.lat.evee.nemo.tracing;

import de.tu_dresden.inf.lat.evee.nemo.ECalculus;
import de.tu_dresden.inf.lat.evee.nemo.NemoReasoner;
import de.tu_dresden.inf.lat.evee.nemo.parser.ELKAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.EnvelopeAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.NemoProofParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.TextbookAtomParser;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.tools.ProofTools;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Tracing rules are generated from the rule files of the calculi, and leave the results of the programs unchanged. */
public class TracedProgramTest {

    private static final String NF = "http://rulewerk.semantic-web.org/normalForm/";

    private static final String PROGRAM = "@prefix nf: <" + NF + "> .\n"
            + "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n"
            + "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
            + "% a comment with a full stop. and a :- \n"
            + "@import TRIPLE :- rdf{resource=\"ont.ttl\"} .\n"
            + "ClassObject(owl:someValuesFrom) .\n"
            + "#[name(\"disjoint\")]\n"
            + "TRIPLE(!C, owl:intersectionOf, ?X), TRIPLE(!C,rdfs:subClassOf, owl:Nothing)\n"
            + "\t:- TRIPLE(?X,owl:disjointWith,?Y).\n"
            + "nf:isMainClass(?X) :- class(?X), ~auxClass(?X) .\n"
            + "#[name(\"C4\")]\n"
            + "S(?C,?E) :- R(?C,?R,?D), S(?D,?Dp),\n"
            + "    nf:subClassEx(?R,?Dp,?E) . % a comment after a rule\n"
            + "#[name(\"role\")]\n"
            + "nf:subProp(?P,?P) :- nf:exists(_,?P,_) .\n"
            + "@export S :- csv{resource=\"out.csv.gz\"} .\n";

    @Test
    public void parse() {
        RuleProgram program = RuleProgram.parse(PROGRAM);
        List<Rule> rules = program.getRules();
        assertEquals(Arrays.asList("disjoint", null, "C4", "role"),
                rules.stream().map(Rule::getName).collect(Collectors.toList()));

        Rule c4 = rules.get(2);
        assertEquals(Collections.singletonList(new Atom("S", Arrays.asList("?C", "?E"))), c4.getHead());
        assertEquals(new Atom("nf:subClassEx", Arrays.asList("?R", "?Dp", "?E")), c4.getBody().get(2).getAtom());

        Rule mainClass = rules.get(1);
        assertFalse(mainClass.getBody().get(0).isNegated());
        assertTrue(mainClass.getBody().get(1).isNegated());
        assertEquals("auxClass", mainClass.getBody().get(1).getAtom().getPredicate());

        assertEquals(NF + "subClassEx", program.expandPredicate("nf:subClassEx"));
        assertEquals("S", program.expandPredicate("S"));
        assertEquals("<http://www.w3.org/2002/07/owl#Nothing>", program.expandConstant("owl:Nothing"));
        assertEquals("?X", program.expandConstant("?X"));

        assertFalse(program.withoutExports().contains("@export"));
        assertTrue(program.withoutExports().contains("@import TRIPLE"));
    }

    @Test
    public void tracingRules() {
        RuleProgram program = RuleProgram.parse(PROGRAM);
        TracedProgram traced = new TracedProgram(program, new HashSet<>(Arrays.asList("S", "TRIPLE", NF + "subProp")));
        assertEquals(Arrays.asList("disjoint", "C4", "role"),
                traced.getTracedRules().values().stream().map(Rule::getName).collect(Collectors.toList()));

        assertEquals(new Atom("trace_1", Arrays.asList("?X", "?Y", "?evee_null_C")), traced.getTracingRule("trace_1").getHead().get(0));
        assertEquals(new Atom("TRIPLE", Arrays.asList("?evee_null_C", "owl:intersectionOf", "?X")),
                traced.getTracedRules().get("trace_1").getHead().get(0));

        assertEquals(new Atom("trace_2", Arrays.asList("?C", "?R", "?D", "?Dp", "?E")), traced.getTracingRule("trace_2").getHead().get(0));
        assertEquals(3, traced.getTracedRules().get("trace_2").getPositiveBodyAtoms().size());

        assertEquals(Collections.singletonList(new Atom("nf:exists",
                Arrays.asList("?evee_anonymous_1", "?P", "?evee_anonymous_2"))), traced.getTracedRules().get("trace_3").getPositiveBodyAtoms());

        String text = traced.getText();
        assertTrue(text, text.contains("trace_2(?C,?R,?D,?Dp,?E) :- R(?C,?R,?D), S(?D,?Dp), nf:subClassEx(?R,?Dp,?E) ."));
        assertTrue(text, text.contains("trace_1(?X,?Y,?evee_null_C) :- TRIPLE(?X,owl:disjointWith,?Y), "
                + "TRIPLE(?evee_null_C,owl:intersectionOf,?X), TRIPLE(?evee_null_C,rdfs:subClassOf,owl:Nothing) ."));
        assertEquals(Arrays.asList("trace_1", "trace_2", "trace_3", "TRIPLE"), traced.getExportedPredicates());
        assertFalse(text.contains("out.csv.gz"));
        assertEquals(4 + 3, RuleProgram.parse(text).getRules().size());
    }

    /** the inference rules of each calculus are traced, and the traced program can be read again */
    @Test
    public void rulesOfTheCalculi() throws IOException {
        Map<ECalculus, List<String>> inferenceRules = new EnumMap<>(ECalculus.class);
        inferenceRules.put(ECalculus.ELK, Arrays.asList("R_0", "R_⊤", "R_⊓^-", "R_⊓^+", "R_∃^-", "R_∃^+", "R_⊑", "R_∘", "R_⊥"));
        inferenceRules.put(ECalculus.ENVELOPE, Arrays.asList("C1", "C2", "C3", "C4", "C5", "C10", "C11"));
        inferenceRules.put(ECalculus.TEXTBOOK, Arrays.asList("CR1", "CR2", "CR3", "CR4", "CR5", "R_⊥ (ELK)"));
        for (ECalculus calculus : ECalculus.values()) {
            TracedProgram traced = tracedProgram(calculus);
            Set<String> names = traced.getTracedRules().values().stream().map(Rule::getName).collect(Collectors.toSet());
            assertTrue(calculus + ": " + names, names.containsAll(inferenceRules.get(calculus)));
            assertTrue(calculus + ": " + traced.getExportedPredicates(),
                    traced.getExportedPredicates().containsAll(Arrays.asList("TRIPLE", "repOf")));
            int rules = traced.getProgram().getRules().size();
            assertEquals(calculus.toString(), rules + traced.getTracedRules().size(),
                    RuleProgram.parse(traced.getText()).getRules().size());
        }
    }

    /** with -Dnemo.path, Nemo derives the same subsumptions with and without the tracing rules, and traces them */
    @Test
    public void sameResultsWithNemo() throws Exception {
        String nemo = System.getProperty("nemo.path");
        assumeTrue("set -Dnemo.path to the Nemo binary to run this test", nemo != null);
        Map<ECalculus, String> existentialRule = new EnumMap<>(ECalculus.class);
        existentialRule.put(ECalculus.ELK, "R_∃^+");
        existentialRule.put(ECalculus.ENVELOPE, "C4");
        existentialRule.put(ECalculus.TEXTBOOK, "CR5");
        Path dir = Files.createTempDirectory("tracing");
        // A ⊑ ∃r.B, ∃r.(B ⊓ D) ⊑ C, B ⊑ D, so A ⊑ C; E and F are disjoint
        Files.write(dir.resolve("ont.ttl"), ("@prefix : <http://ex.org/> .\n"
                + "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n"
                + "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
                + ":r a owl:ObjectProperty .\n"
                + ":A a owl:Class . :B a owl:Class . :C a owl:Class . :D a owl:Class . :E a owl:Class . :F a owl:Class .\n"
                + ":A rdfs:subClassOf [ a owl:Restriction ; owl:onProperty :r ; owl:someValuesFrom :B ] .\n"
                + "[ a owl:Restriction ; owl:onProperty :r ; owl:someValuesFrom [ owl:intersectionOf ( :B :D ) ] ] "
                + "rdfs:subClassOf :C .\n"
                + ":B rdfs:subClassOf :D .\n"
                + ":E owl:disjointWith :F .\n").getBytes(StandardCharsets.UTF_8));
        String exportMain = "\n@export mainSubClassOf :- csv{resource=\"main.csv\"} .\n";
        for (ECalculus calculus : ECalculus.values()) {
            TracedProgram traced = tracedProgram(calculus);
            Set<String> plain = runNemo(nemo, dir, calculus + "-plain", traced.getProgram().withoutExports() + exportMain);
            Set<String> withTracing = runNemo(nemo, dir, calculus + "-traced", traced.getText() + exportMain);
            assertEquals(calculus.toString(), plain, withTracing);
            assertTrue(calculus + ": " + plain, plain.contains("http://ex.org/A,http://ex.org/C"));

            for (String predicate : traced.getTracedRules().keySet()) {
                Rule rule = traced.getTracingRule(predicate);
                Atom tracingAtom = rule.getHead().get(0);
                List<String> facts = Files.readAllLines(dir.resolve(calculus + "-traced")
                        .resolve(TracedProgram.exportFileName(tracingAtom.getPredicate())));
                if (rule.getName() != null && rule.getName().equals(existentialRule.get(calculus)) && !facts.isEmpty())
                    existentialRule.put(calculus, null);
                for (String fact : facts)
                    assertEquals(calculus + " " + rule.getName() + ": " + fact, tracingAtom.getTerms().size(), fact.split(",").length);
            }
            assertNull(calculus + ": no instance of " + existentialRule.get(calculus), existentialRule.get(calculus));

            // every instance translates into OWL, and A ⊑ C is derived
            TraceExport export = TraceExport.read(traced, dir.resolve(calculus + "-traced"));
            NemoProofParser parser = owlParser(calculus);
            parser.initFacts(export.getFacts());
            Set<OWLAxiom> conclusions = new HashSet<>();
            for (IInference<String> inference : export.getInferences()) {
                IInference<OWLAxiom> owl = parser.toInferenceOWL(inference);
                if (owl != null && !ProofTools.ASSERTED_1.equals(owl.getRuleName()))
                    conclusions.add(owl.getConclusion());
            }
            OWLDataFactory factory = OWLManager.getOWLDataFactory();
            assertTrue(calculus + ": " + conclusions, conclusions.contains(factory.getOWLSubClassOfAxiom(
                    factory.getOWLClass(IRI.create("http://ex.org/A")), factory.getOWLClass(IRI.create("http://ex.org/C")))));
        }
    }

    private static NemoProofParser owlParser(ECalculus calculus) {
        NemoProofParser parser = new NemoProofParser();
        switch (calculus) {
            case ELK:
                parser.setAtomParser(new ELKAtomParser());
                break;
            case ENVELOPE:
                parser.setAtomParser(new EnvelopeAtomParser());
                break;
            default:
                parser.setAtomParser(new TextbookAtomParser());
        }
        return parser;
    }

    private static TracedProgram tracedProgram(ECalculus calculus) throws IOException {
        String file = calculus.toString().toLowerCase() + ".rls";
        try (InputStream in = NemoReasoner.class.getResourceAsStream(file)) {
            assertNotNull(file, in);
            RuleProgram program = RuleProgram.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            switch (calculus) {
                case ELK:
                    return new TracedProgram(program, new ELKAtomParser().getAxiomPredicates());
                case ENVELOPE:
                    return new TracedProgram(program, new EnvelopeAtomParser().getAxiomPredicates());
                default:
                    return new TracedProgram(program, new TextbookAtomParser().getAxiomPredicates());
            }
        }
    }

    /** the facts of mainSubClassOf */
    private static Set<String> runNemo(String nemo, Path dir, String name, String program) throws Exception {
        Path rules = dir.resolve(name + ".rls");
        Files.write(rules, program.getBytes(StandardCharsets.UTF_8));
        Path out = dir.resolve(name);
        Process process = new ProcessBuilder(nemo, "-I", dir.toString(), "-D", out.toString(), "-o", rules.toString())
                .redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(name + ":\n" + output, 0, process.waitFor());
        return new HashSet<>(Files.readAllLines(out.resolve("main.csv")));
    }
}
