package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import de.tu_dresden.inf.lat.evee.nemo.ECalculus;

public class EveeNemoBasedHofmannProofService extends EveeNemoBasedProofService {

    public EveeNemoBasedHofmannProofService() {
        super(ECalculus.HOFMANN, EveeNemoBasedProofPreferencesManager.HOFMANN_ID);
    }
}
