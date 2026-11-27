package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

/** The ontology given to Nemo gets the axioms for the goal's classes, but the user's ontology stays unchanged. */
public class OntologyUnchangedTest {

    @Test
    public void goalAxiomsOnlyInTheCopy() throws Exception {
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLDataFactory factory = manager.getOWLDataFactory();
        OWLClass a = factory.getOWLClass(IRI.create("http://ex.org/A"));
        OWLClass b = factory.getOWLClass(IRI.create("http://ex.org/B"));
        OWLClass goal = factory.getOWLClass(IRI.create("http://ex.org/Goal"));
        OWLOntology ontology = manager.createOntology(IRI.create("http://ex.org/o"));
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(a, b));
        manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(b, goal));
        Set<OWLAxiom> before = new HashSet<>(ontology.getAxioms());

        OWLOntology copy = new NemoProofGenerator(ontology).prepareProof(factory.getOWLSubClassOfAxiom(a, goal));

        assertEquals(before, ontology.getAxioms());
        assertEquals(1, manager.getOntologies().size());
        assertTrue(copy.getAxioms().containsAll(before));
        assertTrue(copy.containsAxiom(factory.getOWLSubClassOfAxiom(a, a)));
        assertTrue(copy.containsAxiom(factory.getOWLSubClassOfAxiom(goal, goal)));
    }
}
