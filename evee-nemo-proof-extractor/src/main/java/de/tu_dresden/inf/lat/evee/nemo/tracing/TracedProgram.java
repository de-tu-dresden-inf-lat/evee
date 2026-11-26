package de.tu_dresden.inf.lat.evee.nemo.tracing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import de.tu_dresden.inf.lat.evee.nemo.parser.PlaceholderParser;
import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;

/**
 * A Nemo program extended by tracing rules: each rule with a head atom that translates into an axiom gets a tracing
 * predicate trace_n, whose facts are exactly the instances of the rule that hold in the result. For instance,
 * <pre>
 * S(?C,?E) :- R(?C,?R,?D), S(?D,?Dp), nf:subClassEx(?R,?Dp,?E) .
 * </pre>
 * stays and gets the tracing rule
 * <pre>
 * trace_4(?C,?R,?D,?Dp,?E) :- R(?C,?R,?D), S(?D,?Dp), nf:subClassEx(?R,?Dp,?E) .
 * </pre>
 * The tracing rule is built from the traced rule with named variables (see {@link Rule#withNamedVariables()}). A
 * rule with existential variables !N keeps creating the nulls; its tracing rule also has the head atoms in its body,
 * with variables for the nulls, and finds them there. The program exports the tracing predicates and the
 * predicates that {@link PlaceholderParser} needs (TRIPLE, repOf, repOfProp); its own exports are removed.
 */
public class TracedProgram {

    public static final String TRACE_PREFIX = "trace_";
    private static final List<String> PLACEHOLDER_PREDICATES =
            List.of("TRIPLE", PlaceholderParser.REPOF, PlaceholderParser.REPOF_PROP);

    private final RuleProgram program;
    // the traced rules with named variables, by their tracing predicates
    private final Map<String, Rule> tracedRules = new LinkedHashMap<>();
    private final List<String> exportedPredicates = new ArrayList<>();
    private final String text;

    /**
     * @param axiomPredicates the predicates whose atoms translate into axioms, with prefixes expanded, see
     *                        {@link RuleProgram#expandPredicate}
     */
    public TracedProgram(RuleProgram program, Set<String> axiomPredicates) {
        this.program = program;
        Set<String> usedPredicates = new LinkedHashSet<>();
        for (Rule rule : program.getRules()) {
            rule.getHead().forEach(atom -> usedPredicates.add(atom.getPredicate()));
            rule.getBody().stream().filter(literal -> literal.getAtom() != null)
                    .forEach(literal -> usedPredicates.add(literal.getAtom().getPredicate()));
            if (rule.getHead().stream().anyMatch(atom -> axiomPredicates.contains(program.expandPredicate(atom.getPredicate())))) {
                String predicate = TRACE_PREFIX + (tracedRules.size() + 1);
                tracedRules.put(predicate, rule.withNamedVariables());
                exportedPredicates.add(predicate);
            }
        }
        for (String predicate : PLACEHOLDER_PREDICATES)
            if (usedPredicates.contains(predicate))
                exportedPredicates.add(predicate);

        StringBuilder text = new StringBuilder(program.withoutExports())
                .append("\n\n%%% Tracing rules and exports, added by Evee\n\n");
        for (String predicate : tracedRules.keySet())
            text.append(getTracingRule(predicate)).append("\n");
        text.append("\n");
        for (String predicate : exportedPredicates)
            text.append("@export ").append(predicate).append(" :- csv{resource=\"").append(exportFileName(predicate))
                    .append("\"} .\n");
        this.text = text.toString();
    }

    public RuleProgram getProgram() {
        return program;
    }

    /** the program with the tracing rules and exports */
    public String getText() {
        return text;
    }

    /**
     * the traced rules with named variables (see {@link Rule#withNamedVariables()}), by their tracing predicates, in
     * the order of the program: for a fact of a tracing predicate, the instance of its rule has the instantiated head
     * atoms as conclusions and the instantiated positive body atoms as premises
     */
    public Map<String, Rule> getTracedRules() {
        return Collections.unmodifiableMap(tracedRules);
    }

    /**
     * the tracing rule of a tracing predicate, e.g. trace_4(?C,?R,?D,?Dp,?E) :- R(?C,?R,?D), S(?D,?Dp), ... : the
     * traced rule with the tracing atom over its variables as head; if the head has variables for nulls, which no
     * positive body atom binds, the body also gets the head atoms
     */
    public Rule getTracingRule(String predicate) {
        Rule traced = tracedRules.get(predicate);
        List<Literal> body = new ArrayList<>(traced.getBody());
        Set<String> bound = new LinkedHashSet<>();
        traced.getPositiveBodyAtoms().forEach(atom -> bound.addAll(atom.getTerms()));
        if (!bound.containsAll(traced.getVariables()))
            traced.getHead().forEach(atom -> body.add(Literal.positive(atom)));
        return new Rule(traced.getName(), List.of(new Atom(predicate, traced.getVariables())), body);
    }

    /**
     * the instance of the traced rule for a fact of its tracing predicate: an inference for each head atom, with the
     * positive body atoms as premises, all written as in a trace of Nemo, e.g. S(&lt;http://ex.org/A&gt;, _:11)
     *
     * @param values the terms of the fact as in a trace, see {@link TraceExport#toTraceTerm}
     */
    public List<IInference<String>> instantiate(String predicate, List<String> values) {
        Rule traced = tracedRules.get(predicate);
        if (traced == null)
            throw new IllegalArgumentException("no tracing predicate: " + predicate);
        List<String> variables = traced.getVariables();
        if (variables.size() != values.size())
            throw new IllegalArgumentException(predicate + " has " + variables.size() + " terms, not " + values);
        Map<String, String> binding = new LinkedHashMap<>();
        for (int i = 0; i < variables.size(); i++)
            binding.put(variables.get(i), values.get(i));
        List<String> premises = new ArrayList<>();
        for (Atom atom : traced.getPositiveBodyAtoms())
            premises.add(toTraceAtom(atom.replace(binding)));
        List<IInference<String>> inferences = new ArrayList<>();
        for (Atom atom : traced.getHead())
            inferences.add(new Inference<>(toTraceAtom(atom.replace(binding)), traced.getName(), premises));
        return inferences;
    }

    /** an atom without variables as Nemo writes it in a trace: predicate and constants expanded */
    String toTraceAtom(Atom atom) {
        List<String> terms = new ArrayList<>();
        for (String term : atom.getTerms())
            terms.add(program.expandConstant(term));
        return program.expandPredicate(atom.getPredicate()) + "(" + String.join(", ", terms) + ")";
    }

    /** the predicates the program exports: the tracing predicates and those that the placeholders need */
    public List<String> getExportedPredicates() {
        return Collections.unmodifiableList(exportedPredicates);
    }

    /** the file in the export directory to which the program writes the facts of the predicate */
    public static String exportFileName(String predicate) {
        return predicate + ".csv";
    }
}
