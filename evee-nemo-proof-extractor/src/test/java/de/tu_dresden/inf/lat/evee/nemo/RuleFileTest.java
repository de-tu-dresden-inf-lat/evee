package de.tu_dresden.inf.lat.evee.nemo;

import static org.junit.Assert.assertFalse;

import java.io.IOException;

import org.junit.Test;

/** The rule files of all calculi are found in the package of ECalculus, where the Protégé plugin embeds them. */
public class RuleFileTest {

    @Test
    public void ruleFilesOfAllCalculi() throws IOException {
        for (ECalculus calculus : ECalculus.values())
            assertFalse(calculus.toString(), calculus.getRules().isEmpty());
    }
}
