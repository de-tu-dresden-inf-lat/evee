package de.tu_dresden.inf.lat.evee.nemo.tracing;

/** a body literal of a Nemo rule: an atom, maybe negated, or other text such as a comparison */
public class Literal {

    private final Atom atom;
    private final boolean negated;
    private final String text;

    private Literal(Atom atom, boolean negated, String text) {
        this.atom = atom;
        this.negated = negated;
        this.text = text;
    }

    public static Literal positive(Atom atom) {
        return new Literal(atom, false, null);
    }

    public static Literal negated(Atom atom) {
        return new Literal(atom, true, null);
    }

    public static Literal other(String text) {
        return new Literal(null, false, text);
    }

    /** the atom, or null if the literal is no atom */
    public Atom getAtom() {
        return atom;
    }

    public boolean isNegated() {
        return negated;
    }

    public boolean isPositiveAtom() {
        return atom != null && !negated;
    }

    @Override
    public String toString() {
        return atom == null ? text : (negated ? "~" : "") + atom;
    }
}
