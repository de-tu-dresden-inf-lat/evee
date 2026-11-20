package de.tu_dresden.inf.lat.evee.nemo.tracing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** a rule of a Nemo program: an optional name from #[name("...")], the head atoms and the body literals */
public class Rule {

    static final String ANONYMOUS_PREFIX = "?evee_anonymous_", NULL_PREFIX = "?evee_null_";

    private final String name;
    private final List<Atom> head;
    private final List<Literal> body;

    public Rule(String name, List<Atom> head, List<Literal> body) {
        this.name = name;
        this.head = Collections.unmodifiableList(new ArrayList<>(head));
        this.body = Collections.unmodifiableList(new ArrayList<>(body));
    }

    /** the name given by #[name("...")], or null */
    public String getName() {
        return name;
    }

    public List<Atom> getHead() {
        return head;
    }

    public List<Literal> getBody() {
        return body;
    }

    /** the atoms of the positive body literals */
    public List<Atom> getPositiveBodyAtoms() {
        return body.stream().filter(Literal::isPositiveAtom).map(Literal::getAtom).collect(Collectors.toList());
    }

    /**
     * the rule with a variable for each anonymous variable _ in a positive body atom and for each existential
     * variable !N in the head; it is no rule for Nemo then, but each of its instances is an instance of this rule
     */
    public Rule withNamedVariables() {
        Map<String, String> nulls = new HashMap<>();
        List<Atom> namedHead = new ArrayList<>();
        for (Atom atom : head) {
            atom.getTerms().stream().filter(Atom::isExistentialVariable)
                    .forEach(term -> nulls.put(term, NULL_PREFIX + term.substring(1)));
            namedHead.add(atom.replace(nulls));
        }
        List<Literal> namedBody = new ArrayList<>();
        int anonymous = 0;
        for (Literal literal : body)
            if (literal.isPositiveAtom()) {
                List<String> terms = new ArrayList<>();
                for (String term : literal.getAtom().getTerms())
                    terms.add(Atom.isAnonymousVariable(term) ? ANONYMOUS_PREFIX + ++anonymous : term);
                namedBody.add(Literal.positive(new Atom(literal.getAtom().getPredicate(), terms)));
            } else
                namedBody.add(literal);
        return new Rule(name, namedHead, namedBody);
    }

    /** the variables of the positive body atoms, then the other variables of the head */
    public List<String> getVariables() {
        Set<String> variables = new LinkedHashSet<>();
        for (Atom atom : getPositiveBodyAtoms())
            atom.getTerms().stream().filter(Atom::isVariable).forEach(variables::add);
        for (Atom atom : head)
            atom.getTerms().stream().filter(Atom::isVariable).forEach(variables::add);
        return new ArrayList<>(variables);
    }

    @Override
    public String toString() {
        return (name == null ? "" : "#[name(\"" + name + "\")]\n")
                + head.stream().map(Atom::toString).collect(Collectors.joining(", ")) + " :- "
                + body.stream().map(Literal::toString).collect(Collectors.joining(", ")) + " .";
    }
}
