package de.tu_dresden.inf.lat.evee.nemo;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertTrue;

/** The rule files of all calculi are found in the package of NemoReasoner, where the Protégé plugin embeds them. */
public class RuleFileTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void ruleFilesOfAllCalculi() throws IOException {
        NemoReasoner reasoner = new NemoReasoner();
        for (ECalculus calculus : ECalculus.values()) {
            File ruleFile = reasoner.prepareRuleFile(folder.getRoot().toPath(), reasoner.getRuleFileName(calculus));
            assertTrue(calculus + ": " + ruleFile, ruleFile.length() > 0);
        }
    }
}
