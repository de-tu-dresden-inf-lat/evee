package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import de.tu_dresden.inf.lat.evee.nemo.ECalculus;

public class EveeNemoBasedEnvelopeProofService extends EveeNemoBasedProofService {

    public EveeNemoBasedEnvelopeProofService() {
        super(ECalculus.ENVELOPE, EveeNemoBasedProofPreferencesManager.ENVELOPE_ID);
    }
}
