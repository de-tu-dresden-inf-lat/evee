package de.tu_dresden.inf.lat.evee.proofs;

import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.tools.evaluators.inferences.C11LaconicGCICountEvaluator;
import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The number of laconic GCIs follows the structural transformation and the weakenings of Horridge, Parsia, Sattler:
 * Laconic and precise justifications in OWL (ISWC 2008).
 */
public class C11LaconicGCICountEvaluatorTest {

    private static final OWLDataFactory factory = OWLManager.getOWLDataFactory();

    private static OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/o#" + name));
    }

    private static OWLObjectProperty property(String name) {
        return factory.getOWLObjectProperty(IRI.create("http://ex.org/o#" + name));
    }

    /** the role inclusion r ⊑ s is not split, but it is needed for the justification, which has one GCI (#58) */
    @Test
    public void unsplitPremisesAreKept() {
        OWLObjectProperty r = property("r"), s = property("s");
        OWLAxiom conclusion = factory.getOWLSubClassOfAxiom(cls("A"), cls("C"));
        Inference<OWLAxiom> inference = new Inference<>(conclusion, "rule", Arrays.asList(
                factory.getOWLSubObjectPropertyOfAxiom(r, s),
                factory.getOWLSubClassOfAxiom(cls("A"), factory.getOWLObjectSomeValuesFrom(r, cls("B"))),
                factory.getOWLSubClassOfAxiom(factory.getOWLObjectSomeValuesFrom(s, cls("B")), cls("C"))));
        assertEquals(1d, new C11LaconicGCICountEvaluator().evaluate(inference), 0d);
    }

    /** A ≡ ∃r.B is needed in both directions; a laconic version may contain the equivalence itself, which is no GCI */
    @Test
    public void equivalenceNeededInBothDirections() {
        OWLObjectProperty r = property("r");
        OWLAxiom conclusion = factory.getOWLEquivalentClassesAxiom(cls("A"), factory.getOWLObjectSomeValuesFrom(r, cls("C")));
        Inference<OWLAxiom> inference = new Inference<>(conclusion, "rule", Arrays.asList(
                factory.getOWLEquivalentClassesAxiom(cls("A"), factory.getOWLObjectSomeValuesFrom(r, cls("B"))),
                factory.getOWLEquivalentClassesAxiom(cls("B"), cls("C"))));
        assertEquals(0d, new C11LaconicGCICountEvaluator().evaluate(inference), 0d);
    }
}
