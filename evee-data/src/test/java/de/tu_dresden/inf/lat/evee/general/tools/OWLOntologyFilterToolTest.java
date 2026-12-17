package de.tu_dresden.inf.lat.evee.general.tools;

import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.*;

import java.util.Arrays;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

public class OWLOntologyFilterToolTest {

    private final OWLDataFactory factory = OWLManager.getOWLDataFactory();

    private OWLClass cls(String name) {
        return factory.getOWLClass(IRI.create("http://ex.org/" + name));
    }

    /** the filtered ontology contains the supported axioms of the imports closure (#60) */
    @Test
    public void importedAxioms() throws OWLOntologyCreationException {
        OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
        OWLAxiom supported = factory.getOWLSubClassOfAxiom(cls("A"), factory.getOWLObjectSomeValuesFrom(
                factory.getOWLObjectProperty(IRI.create("http://ex.org/r")), cls("B")));
        OWLAxiom unsupported = factory.getOWLSubClassOfAxiom(cls("A"), factory.getOWLObjectOneOf(
                factory.getOWLNamedIndividual(IRI.create("http://ex.org/a"))));
        IRI importedIRI = IRI.create("http://ex.org/imported");
        manager.createOntology(new HashSet<>(Arrays.asList(supported, unsupported)), importedIRI);
        OWLOntology ontology = manager.createOntology(IRI.create("http://ex.org/main"));
        manager.applyChange(new AddImport(ontology, factory.getOWLImportsDeclaration(importedIRI)));
        OWLAxiom own = factory.getOWLSubClassOfAxiom(cls("B"), cls("C"));
        manager.addAxiom(ontology, own);

        OWLOntologyFilterTool filterTool = new OWLOntologyFilterTool(new OWLOntologyFilterTool.ALCHFilter());
        filterTool.setOntology(ontology);
        OWLOntology filtered = filterTool.filterOntology();

        assertEquals(new HashSet<>(Arrays.asList(supported, own)), filtered.getLogicalAxioms());
        assertTrue(filterTool.ontologyContainsIgnoredElements());
    }
}
