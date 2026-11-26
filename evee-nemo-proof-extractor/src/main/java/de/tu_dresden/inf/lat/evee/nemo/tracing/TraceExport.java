package de.tu_dresden.inf.lat.evee.nemo.tracing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.tools.ProofTools;

/**
 * The facts that Nemo exports for a {@link TracedProgram}, as inferences and facts over strings written as in a trace
 * of Nemo, e.g. S(&lt;http://ex.org/A&gt;, _:11):
 * <ul>
 *     <li>each fact of a tracing predicate gives the inferences of its rule instance, see
 *     {@link TracedProgram#instantiate};</li>
 *     <li>each TRIPLE fact that no rule instance concludes is an axiom of the ontology, and gets an inference
 *     without premises;</li>
 *     <li>the facts of TRIPLE, repOf and repOfProp are the facts from which placeholders are parsed.</li>
 * </ul>
 */
public class TraceExport {

    private static final String TRIPLE = "TRIPLE";
    // an absolute IRI, which Nemo exports without angle brackets
    private static final Pattern IRI = Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*:\\S*");

    private final List<IInference<String>> inferences = new ArrayList<>();
    private final List<String> facts = new ArrayList<>();

    private TraceExport() {
    }

    /** reads the CSV files that Nemo exported for the program into the directory */
    public static TraceExport read(TracedProgram program, Path exportDir) throws IOException {
        TraceExport export = new TraceExport();
        Set<String> conclusions = new HashSet<>();
        for (String predicate : program.getExportedPredicates()) {
            List<List<String>> rows = readCsv(exportDir.resolve(TracedProgram.exportFileName(predicate)));
            if (program.getTracedRules().containsKey(predicate))
                for (List<String> row : rows)
                    for (IInference<String> inference : program.instantiate(predicate, row)) {
                        export.inferences.add(inference);
                        conclusions.add(inference.getConclusion());
                    }
            else
                for (List<String> row : rows)
                    export.facts.add(program.toTraceAtom(new Atom(predicate, row)));
        }
        for (String fact : export.facts)
            if (fact.startsWith(TRIPLE + "(") && !conclusions.contains(fact))
                export.inferences.add(new Inference<>(fact, ProofTools.ASSERTED_1, Collections.emptyList()));
        return export;
    }

    /** the inferences of the rule instances, and of the TRIPLE facts of the ontology */
    public List<IInference<String>> getInferences() {
        return Collections.unmodifiableList(inferences);
    }

    /** the facts of TRIPLE, repOf and repOfProp, from which placeholders are parsed */
    public List<String> getFacts() {
        return Collections.unmodifiableList(facts);
    }

    /**
     * a value of a CSV file of Nemo as a term in a trace: an IRI gets angle brackets, a null _:N and other values
     * stay as they are
     */
    public static String toTraceTerm(String value) {
        if (value.startsWith("_:") || !IRI.matcher(value).matches())
            return value;
        return "<" + value + ">";
    }

    /** the rows of a CSV file, with the values as terms in a trace */
    static List<List<String>> readCsv(Path file) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            if (line.isEmpty())
                continue;
            List<String> row = new ArrayList<>();
            for (String value : splitCsvLine(line))
                row.add(toTraceTerm(value));
            rows.add(row);
        }
        return rows;
    }

    /** the values of a line of a CSV file, where a value in double quotes may contain commas and doubled quotes */
    static List<String> splitCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c != '"')
                    value.append(c);
                else if (i + 1 < line.length() && line.charAt(i + 1) == '"')
                    value.append(line.charAt(++i));
                else
                    quoted = false;
            } else if (c == '"')
                quoted = true;
            else if (c == ',') {
                values.add(value.toString());
                value = new StringBuilder();
            } else
                value.append(c);
        }
        values.add(value.toString());
        return values;
    }
}
