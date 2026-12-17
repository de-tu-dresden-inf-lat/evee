package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import de.tu_dresden.inf.lat.evee.nemo.parser.PlaceholderParser;
import de.tu_dresden.inf.lat.evee.nemo.tracing.RuleProgram;
import de.tu_dresden.inf.lat.evee.nemo.tracing.TraceExport;
import de.tu_dresden.inf.lat.evee.nemo.tracing.TracedProgram;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;

/**
 * With -Dnemo.path: the rule files give equal class expressions one null, not one per occurrence, and proofs over
 * these nulls are still found.
 */
public class EqualExpressionsTest {

    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();
    private final OWLClass a = cls("A"), b = cls("B"), c = cls("C"), d = cls("D"), e = cls("E");
    // ∃r.(B ⊓ D), which occurs three times
    private final OWLClassExpression rBD = factory.getOWLObjectSomeValuesFrom(
            factory.getOWLObjectProperty(IRI.create("http://ex.org/r")), factory.getOWLObjectIntersectionOf(b, d));

    private OWLOntology ontology;
    private String nemo;

    @BeforeEach
    public void setUp() throws Exception {
        nemo = System.getProperty("nemo.path");
        assumeTrue(nemo != null, "set -Dnemo.path to the Nemo binary to run this test");
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        ontology = manager.createOntology(IRI.create("http://ex.org/o"));
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(a, rBD));
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(e, rBD));
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(rBD, c));
    }

    /** one null for B ⊓ D and one for ∃r.(B ⊓ D), in every calculus */
    @Test
    public void oneNullPerExpression() throws Exception {
        for (ECalculus calculus : ECalculus.values()) {
            NemoReasoner reasoner = new NemoReasoner();
            reasoner.setNemoExecPath(nemo);
            TraceExport export = reasoner.export(ontology, new TracedProgram(RuleProgram.parse(calculus.getRules()),
                    calculus.createAtomParser().getAxiomPredicates()));

            Set<String> nulls = new HashSet<>();
            for (String fact : export.getFacts())
                if (fact.startsWith(PlaceholderParser.REPOF + "(")) {
                    String value = fact.substring(fact.indexOf(',') + 1, fact.lastIndexOf(')')).trim();
                    if (value.startsWith("_:"))
                        nulls.add(value);
                }
            assertEquals(2, nulls.size(), calculus + ": " + nulls);

            PlaceholderParser parser = new PlaceholderParser();
            parser.initParsingBase(export.getFacts());
            Set<OWLClassExpression> expressions = new HashSet<>();
            for (String n : nulls)
                expressions.add(parser.getConceptFromPlaceholder(n));
            assertEquals(new HashSet<>(Arrays.asList(
                    factory.getOWLObjectIntersectionOf(b, d), rBD)), expressions, calculus.toString());
        }
    }

    /** both generators prove A ⊑ C and E ⊑ C, whose proofs go through the shared nulls */
    @Test
    public void proofsThroughSharedNulls() throws Exception {
        for (ECalculus calculus : ECalculus.values())
            for (OWLClass sub : new OWLClass[] { a, e }) {
                OWLAxiom goal = factory.getOWLSubClassOfAxiom(sub, c);

                NemoProofGenerator traced = new NemoProofGenerator(ontology);
                traced.setCalculus(calculus);
                traced.setNemoExecPath(nemo);
                assertEquals(goal, traced.getProof(goal).getFinalConclusion(), calculus + ": " + goal);

                NemoDerivationStructureGenerator structure = new NemoDerivationStructureGenerator(ontology);
                structure.setCalculus(calculus);
                structure.setNemoExecPath(nemo);
                IProof<OWLAxiom> proof = structure.getProof(goal);
                assertTrue(proof.getInferences().stream().anyMatch(inference -> inference.getConclusion().equals(goal)),
                        calculus + ": " + goal);
            }
    }

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/" + name));
    }
}
