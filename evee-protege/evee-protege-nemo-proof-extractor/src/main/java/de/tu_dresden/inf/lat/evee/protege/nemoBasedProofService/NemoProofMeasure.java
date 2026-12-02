package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import org.semanticweb.owlapi.model.OWLAxiom;

import de.tu_dresden.inf.lat.evee.proofs.interfaces.IRecursiveMeasure;
import de.tu_dresden.inf.lat.evee.proofs.tools.measures.DepthMeasure;
import de.tu_dresden.inf.lat.evee.proofs.tools.measures.OWLAxiomSizeWeightedTreeSizeMeasure;
import de.tu_dresden.inf.lat.evee.proofs.tools.measures.TreeSizeMeasure;

/** How the Nemo services choose a proof: minimal in the derivation structure, or Nemo's trace. */
public enum NemoProofMeasure {
    SIZE("Optimized for size"),
    DEPTH("Optimized for depth"),
    WEIGHTED_SIZE("Optimized for weighted size"),
    TRACE("Nemo's trace (one derivation, faster)");

    private final String label;

    NemoProofMeasure(String label) {
        this.label = label;
    }

    /** the measure to minimise, or null for the trace */
    public IRecursiveMeasure<OWLAxiom> createMeasure() {
        switch (this) {
            case SIZE:
                return new TreeSizeMeasure<>();
            case DEPTH:
                return new DepthMeasure<>();
            case WEIGHTED_SIZE:
                return new OWLAxiomSizeWeightedTreeSizeMeasure();
            default:
                return null;
        }
    }

    @Override
    public String toString() {
        return label;
    }
}
