package de.tu_dresden.inf.lat.evee.nemo;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;

import de.tu_dresden.inf.lat.evee.nemo.parser.AbstractAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.ELKAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.EnvelopeAtomParser;
import de.tu_dresden.inf.lat.evee.nemo.parser.TextbookAtomParser;

/** The calculi of Nemo, each with its rule file and the parser for its atoms. */
public enum ECalculus {
    ELK("elk.rls", ELKAtomParser::new),
    ENVELOPE("envelope.rls", EnvelopeAtomParser::new),
    TEXTBOOK("textbook.rls", TextbookAtomParser::new),
    HOFMANN("hofmann.rls", TextbookAtomParser::new);

    // in the package of this class, where the Protégé plugin embeds it
    private final String ruleFile;
    private final Supplier<AbstractAtomParser> atomParser;

    ECalculus(String ruleFile, Supplier<AbstractAtomParser> atomParser) {
        this.ruleFile = ruleFile;
        this.atomParser = atomParser;
    }

    /** the rule program */
    public String getRules() throws IOException {
        try (InputStream in = ECalculus.class.getResourceAsStream(ruleFile)) {
            if (in == null)
                throw new FileNotFoundException("no rule file " + ruleFile);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** a new parser for the atoms of the rules */
    public AbstractAtomParser createAtomParser() {
        return atomParser.get();
    }
}
