package de.tu_dresden.inf.lat.evee.nemo;

import java.util.Set;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLEntity;
import org.semanticweb.owlapi.model.OWLOntology;

import uk.ac.manchester.cs.owlapi.modularity.ModuleType;
import uk.ac.manchester.cs.owlapi.modularity.SyntacticLocalityModuleExtractor;

/**
 * Extracts STAR modules, keeping the extractor of the last ontology until {@link #clear()}. Several generators can
 * share one, see {@link AbstractNemoProofGenerator#setModuleExtractorCache(ModuleExtractorCache)}.
 */
public class ModuleExtractorCache {

    private OWLOntology ontology;
    private SyntacticLocalityModuleExtractor extractor;
    // counts the calls of clear()
    private long version;

    /** the STAR module of the ontology for the signature */
    public Set<OWLAxiom> extract(OWLOntology ontology, Set<OWLEntity> signature) {
        SyntacticLocalityModuleExtractor extractor = extractor(ontology);
        synchronized (extractor) {
            return extractor.extract(signature);
        }
    }

    /** to be called whenever the ontology changes */
    public synchronized void clear() {
        ontology = null;
        extractor = null;
        version++;
    }

    protected SyntacticLocalityModuleExtractor createExtractor(OWLOntology ontology) {
        return new SyntacticLocalityModuleExtractor(OWLManager.createOWLOntologyManager(), ontology, ModuleType.STAR);
    }

    // created outside the lock, so that clear() does not wait for it
    private SyntacticLocalityModuleExtractor extractor(OWLOntology ontology) {
        long start;
        synchronized (this) {
            if (ontology == this.ontology && extractor != null)
                return extractor;
            start = version;
        }
        SyntacticLocalityModuleExtractor created = createExtractor(ontology);
        synchronized (this) {
            if (version == start) {
                this.ontology = ontology;
                this.extractor = created;
            }
        }
        return created;
    }
}
