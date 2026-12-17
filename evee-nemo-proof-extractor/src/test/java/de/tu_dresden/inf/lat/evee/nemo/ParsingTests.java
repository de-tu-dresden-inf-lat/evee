package de.tu_dresden.inf.lat.evee.nemo;

import de.tu_dresden.inf.lat.evee.nemo.parser.PlaceholderParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.exceptions.ConceptTranslationError;
import de.tu_dresden.inf.lat.evee.nemo.parser.tools.ParsingHelper;
import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLObjectIntersectionOf;
import org.semanticweb.owlapi.model.OWLObjectSomeValuesFrom;

public class ParsingTests {

    ParsingHelper helper = ParsingHelper.getInstance();

    private String[] predicateInput = {
        "mainSubClassOf(<http://www.example.com/test/A>, <http://www.example.com/test/B>)",
        "http://rulewerk.semantic-web.org/inferred/subClassOf(<http://www.example.com/test/C>,<http://www.example.com/test/D>)",
        "unkownPredicate(<ArgumentA>, <ArgumentB>)"
    };

    // @Test
    // public void testToOWLAxiom(){
    //     //AtomParser atomParser = new AtomParser()
    //     NemoProofParser parser = NemoProofParser.getInstance();

    //     for (String axiom : testInput) {
    //         OWLAxiom owlAxiom = parser.toOWlAxiom(axiom);
    //         System.out.println(owlAxiom + "\n");
    //     }
    // }
    
    @Test
    public void TestTriplePlaceholderParsing() throws ConceptTranslationError, ProofNotSupportedException{

        Set<List<String>> parsingBase = new HashSet<>();
        Map<String, String> repOfs = new HashMap<>();
        //_:1 = Er.A & _:21 = _:1
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:1, <http://www.w3.org/2002/07/owl#someValuesFrom>, <http://www.w3.org/2002/07/A>)"));
        parsingBase.add(helper.getPredicateArguments(	"TRIPLE(_:1, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/r>)"));
        repOfs.put("_:21", "_:1");

        //_:2 = Er.(Es.B)   where Es.B = _:3
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:2, <http://www.w3.org/2002/07/owl#someValuesFrom>, _:3)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:2, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/r>)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:3, <http://www.w3.org/2002/07/owl#someValuesFrom>, <http://www.w3.org/2002/07/B>)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:3, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/s>)"));

        //_:4 = A n B n C
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:4, <http://www.w3.org/2002/07/owl#intersectionOf>, _:5)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:5, <http://www.w3.org/1999/02/22-rdf-syntax-ns#first>, <http://www.w3.org/2002/07/A>)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:5, <http://www.w3.org/1999/02/22-rdf-syntax-ns#rest>, _:6)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:6, <http://www.w3.org/1999/02/22-rdf-syntax-ns#first>, <http://www.w3.org/2002/07/B>)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:6, <http://www.w3.org/1999/02/22-rdf-syntax-ns#rest>, _:7)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:7, <http://www.w3.org/1999/02/22-rdf-syntax-ns#first>, <http://www.w3.org/2002/07/C>)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:7, <http://www.w3.org/1999/02/22-rdf-syntax-ns#rest>, <http://www.w3.org/1999/02/22-rdf-syntax-ns#nil>)"));

        //_:36 = _:8 = K n Er.A
        repOfs.put("_:36", "_:8");
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:8, <http://www.w3.org/2002/07/owl#intersectionOf>, _:9)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:9, <http://www.w3.org/1999/02/22-rdf-syntax-ns#first>, <http://www.w3.org/2002/07/K>)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:9, <http://www.w3.org/1999/02/22-rdf-syntax-ns#rest>, _:10)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:10, <http://www.w3.org/1999/02/22-rdf-syntax-ns#first>, _:1)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:10, <http://www.w3.org/1999/02/22-rdf-syntax-ns#rest>, <http://www.w3.org/1999/02/22-rdf-syntax-ns#nil>)"));



        PlaceholderParser parser = new PlaceholderParser();
        parser.setParsingBase(parsingBase);
        parser.setEquivalentPlaceholders(repOfs);

        OWLClassExpression placeholder1 = parser.getConceptFromPlaceholder("_:1");
        OWLClassExpression placeholder21 = parser.getConceptFromPlaceholder("_:21");
        OWLClassExpression placeholder2 = parser.getConceptFromPlaceholder("_:2");
        OWLClassExpression placeholder3 = parser.getConceptFromPlaceholder("_:3");
        OWLClassExpression placeholder4 = parser.getConceptFromPlaceholder("_:4");
        OWLClassExpression placeholder36 = parser.getConceptFromPlaceholder("_:36");


        System.out.println(placeholder1);
        assertTrue(placeholder1 instanceof OWLObjectSomeValuesFrom);

        System.out.println("placeholder21: " + placeholder21);
        assertTrue(placeholder21 instanceof OWLObjectSomeValuesFrom);

        System.out.println(placeholder2);
        assertTrue(placeholder2 instanceof OWLObjectSomeValuesFrom);

        System.out.println(placeholder3);
        assertTrue(placeholder3 instanceof OWLObjectSomeValuesFrom);

        System.out.println(placeholder4);
        assertTrue(placeholder4 instanceof OWLObjectIntersectionOf);

        System.out.println(placeholder36);
        assertTrue(placeholder36 instanceof OWLObjectIntersectionOf);
    }

    @Test
    public void TestHelperGetPredicateName(){

        String[] expected = {
            "mainSubClassOf",
            "http://rulewerk.semantic-web.org/inferred/subClassOf",
            "unkownPredicate"
        };

        for (int i = 0; i < predicateInput.length; i++) {
            assertEquals(expected[i], helper.getPredicateName(predicateInput[i]));
        }
    }

    @Test
    public void TestHelperGetPredicateArgs(){

        String[][] expected = {
            {"<http://www.example.com/test/A>", "<http://www.example.com/test/B>"},
            {"<http://www.example.com/test/C>", "<http://www.example.com/test/D>"},
            {"<ArgumentA>", "<ArgumentB>"},
        };

        for (int i = 0; i < predicateInput.length; i++) {
            List<String> args = helper.getPredicateArguments(predicateInput[i]);

            assertArrayEquals(expected[i], args.toArray());
        }
    }

    @Test
    public void TestHelperGetPlaceholders(){

        String[] input = {
            "synConj(_:8, <http://www.w3.org/2002/07/K>, _:7)",
            "prepareSco(_:8, <http://www.w3.org/2002/07/B>)",
            "TRIPLE(_:7, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/r>)",
            "http://rulewerk.semantic-web.org/normalForm/conj(_:39, _:32, _:34)",
            "mainSubClassOf(<http://www.example.com/test/A>, <http://www.example.com/test/B>)",

        };

        String[][] expected = {
            {"_:8", "_:7"},
            {"_:8"},
            {"_:7"},
            {"_:39", "_:32", "_:34"},
            {}
        };

        for (int i = 0; i < input.length; i++) {
            List<String> placeholders = helper.getPlaceholders(input[i]);

            assertArrayEquals(expected[i], placeholders.toArray());
        }
    }

    @Test
    public void TestHelperIsTriple(){

        String[] input = {
            "TRIPLE(arg1, pred, arg2)",
            "TRIPLE(_:7, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/r>)",
            "TRIPLE()",
            "TRIPLE(",
            "synConj(_:8, <http://www.w3.org/2002/07/K>, _:7)"
        };

        boolean [] expected = {true, true, true, false, false};

        for (int i = 0; i < input.length; i++) {
            assertEquals(expected[i], helper.isRdfTriple(input[i]));
        }
    }


    @Test
    public void TestHelperGetRuleName(){
        String[] input = {
            "exists^+: http://rulewerk.semantic-web.org/inferred/subClassOf(<http://www.example.com/test/A>, _:3) :- http://rulewerk.semantic-web.or.....",
            "sqsubseteq: http://rulewerk.semantic-web.org/inferred/subClassOf(<http://w.....",
            "http://rulewerk.semantic-web.org/inferred/subClassOf(<http://w....."
        };

        String[] expected = {
            "exists^+",
            "sqsubseteq",
            ""
        };

        for (int i = 0; i < input.length; i++) {
            assertEquals(expected[i], helper.getRuleName(input[i]));
        }
    }


    private static final String NS = "http://www.w3.org/2002/07/";

    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();

    private OWLClassExpression exists(String property, String filler){
        return factory.getOWLObjectSomeValuesFrom(factory.getOWLObjectProperty(IRI.create(NS + property)),
                factory.getOWLClass(IRI.create(NS + filler)));
    }

    private IInference<String> asserted(String triple){
        return new Inference<>(triple, "Asserted", Collections.emptyList());
    }

    // Nemo numbers placeholders beyond 999 in larger ontologies
    @Test
    public void TestPlaceholderWithManyDigits() throws ConceptTranslationError, ProofNotSupportedException{
        assertTrue(helper.isPlaceholder("_:1000"));

        Set<List<String>> parsingBase = new HashSet<>();
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:1000, <http://www.w3.org/2002/07/owl#someValuesFrom>, <http://www.w3.org/2002/07/A>)"));
        parsingBase.add(helper.getPredicateArguments("TRIPLE(_:1000, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/r>)"));
        PlaceholderParser parser = new PlaceholderParser();
        parser.setParsingBase(parsingBase);
        parser.setEquivalentPlaceholders(new HashMap<>());

        assertEquals(exists("r", "A"), parser.parseConceptOrPlaceholder("_:1000"));
    }

    // each run of Nemo numbers the placeholders anew, so a new parsing base must not reuse parsed placeholders
    @Test
    public void TestNewParsingBaseForgetsPlaceholders() throws ConceptTranslationError, ProofNotSupportedException{
        PlaceholderParser parser = new PlaceholderParser();

        parser.initParsingBase(Arrays.asList(
            asserted("TRIPLE(_:1, <http://www.w3.org/2002/07/owl#someValuesFrom>, <http://www.w3.org/2002/07/A>)"),
            asserted("TRIPLE(_:1, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/r>)")));
        assertEquals(exists("r", "A"), parser.getConceptFromPlaceholder("_:1"));

        parser.initParsingBase(Arrays.asList(
            asserted("TRIPLE(_:1, <http://www.w3.org/2002/07/owl#someValuesFrom>, <http://www.w3.org/2002/07/B>)"),
            asserted("TRIPLE(_:1, <http://www.w3.org/2002/07/owl#onProperty>, <http://www.w3.org/2002/07/s>)")));
        assertEquals(exists("s", "B"), parser.getConceptFromPlaceholder("_:1"));
    }

    // the parsing base holds all triples with placeholders, which for derivation structures is a whole ontology
    @Test
    @Timeout(10)
    public void TestManyPlaceholders() throws ConceptTranslationError, ProofNotSupportedException{
        int n = 20000;
        Set<List<String>> parsingBase = new HashSet<>();
        for (int i = 0; i < n; i++) {
            parsingBase.add(Arrays.asList("_:" + i, "<http://www.w3.org/2002/07/owl#someValuesFrom>", "<" + NS + "A" + i + ">"));
            parsingBase.add(Arrays.asList("_:" + i, "<http://www.w3.org/2002/07/owl#onProperty>", "<" + NS + "r>"));
        }
        PlaceholderParser parser = new PlaceholderParser();
        parser.setParsingBase(parsingBase);
        parser.setEquivalentPlaceholders(new HashMap<>());

        long start = System.nanoTime();
        for (int i = 0; i < n; i++)
            assertEquals(exists("r", "A" + i), parser.getConceptFromPlaceholder("_:" + i));
        System.out.println("parsed " + n + " placeholders in " + (System.nanoTime() - start) / 1000000 + " ms");
    }
}
