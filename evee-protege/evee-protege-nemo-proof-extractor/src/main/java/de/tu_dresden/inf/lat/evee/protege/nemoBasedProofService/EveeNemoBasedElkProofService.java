package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import de.tu_dresden.inf.lat.evee.nemo.ECalculus;

public class EveeNemoBasedElkProofService extends EveeNemoBasedProofService {

    public EveeNemoBasedElkProofService() {
        super(ECalculus.ELK, EveeNemoBasedProofPreferencesManager.ELK_ID);
    }
}
