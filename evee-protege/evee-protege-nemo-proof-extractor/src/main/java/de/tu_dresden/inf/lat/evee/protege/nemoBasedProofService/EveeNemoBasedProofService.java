package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import java.util.List;

import javax.annotation.Nonnull;

import org.semanticweb.owlapi.model.OWLOntologyChange;

import de.tu_dresden.inf.lat.evee.nemo.ECalculus;
import de.tu_dresden.inf.lat.evee.protege.abstractProofService.AbstractEveeProofService;
import de.tu_dresden.inf.lat.evee.protege.abstractProofService.ui.EveeDynamicProofLoadingUI;

/** The proof service of one calculus. */
public abstract class EveeNemoBasedProofService extends AbstractEveeProofService {

    protected EveeNemoBasedProofService(ECalculus calculus, String identifier) {
        this(calculus, new EveeNemoBasedProofPreferencesManager(identifier));
    }

    private EveeNemoBasedProofService(ECalculus calculus, EveeNemoBasedProofPreferencesManager preferencesManager) {
        super(new EveeNemoBasedDynamicProofAdapter(calculus, preferencesManager,
                new EveeDynamicProofLoadingUI(preferencesManager.getProofServiceName())));
    }

    @Override
    public void ontologiesChanged(@Nonnull List<? extends OWLOntologyChange> changes) {
        EveeNemoBasedDynamicProofAdapter.MODULES.clear();
        super.ontologiesChanged(changes);
    }

    @Override
    public void dispose() {
        EveeNemoBasedDynamicProofAdapter.MODULES.clear();
        super.dispose();
    }
}
