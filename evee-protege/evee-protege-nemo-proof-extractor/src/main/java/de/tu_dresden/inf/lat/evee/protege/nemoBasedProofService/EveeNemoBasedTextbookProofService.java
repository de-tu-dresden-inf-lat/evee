package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import de.tu_dresden.inf.lat.evee.nemo.ECalculus;

public class EveeNemoBasedTextbookProofService extends EveeNemoBasedProofService {

    public EveeNemoBasedTextbookProofService() {
        super(ECalculus.TEXTBOOK, EveeNemoBasedProofPreferencesManager.TEXTBOOK_ID);
    }
}
