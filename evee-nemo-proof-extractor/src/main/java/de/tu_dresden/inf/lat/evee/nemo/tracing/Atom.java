package de.tu_dresden.inf.lat.evee.nemo.tracing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** an atom of a Nemo rule: a predicate and its terms (variables ?x, existential variables !x, _ or constants), as written */
public class Atom {

    private final String predicate;
    private final List<String> terms;

    public Atom(String predicate, List<String> terms) {
        this.predicate = predicate;
        this.terms = Collections.unmodifiableList(new ArrayList<>(terms));
    }

    public String getPredicate() {
        return predicate;
    }

    public List<String> getTerms() {
        return terms;
    }

    /** the atom with the terms replaced as given by the map; other terms stay */
    public Atom replace(Map<String, String> replacement) {
        List<String> replaced = new ArrayList<>();
        for (String term : terms)
            replaced.add(replacement.getOrDefault(term, term));
        return new Atom(predicate, replaced);
    }

    public static boolean isVariable(String term) {
        return term.startsWith("?");
    }

    public static boolean isExistentialVariable(String term) {
        return term.startsWith("!");
    }

    public static boolean isAnonymousVariable(String term) {
        return term.equals("_");
    }

    @Override
    public String toString() {
        return predicate + "(" + String.join(",", terms) + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Atom))
            return false;
        Atom other = (Atom) o;
        return predicate.equals(other.predicate) && terms.equals(other.terms);
    }

    @Override
    public int hashCode() {
        return Objects.hash(predicate, terms);
    }
}
