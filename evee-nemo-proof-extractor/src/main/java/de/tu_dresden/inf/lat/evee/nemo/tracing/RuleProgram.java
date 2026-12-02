package de.tu_dresden.inf.lat.evee.nemo.tracing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A Nemo program, read as far as the rule files of Evee use Nemo's syntax: directives such as @prefix, facts, and
 * rules over several lines with an annotation #[name("...")], the variables ?x, !x and _, negation ~ and comments %.
 * Body literals that are no atoms, e.g. comparisons, are kept as text.
 */
public class RuleProgram {

    private static final Pattern PREFIX = Pattern.compile("@prefix\\s+([\\w-]*):\\s*<([^>]*)>\\s*\\.", Pattern.DOTALL);
    private static final Pattern ANNOTATIONS = Pattern.compile("^(?:#\\[[^\\]]*\\]\\s*)+");
    private static final Pattern NAME = Pattern.compile("#\\[name\\(\"([^\"]*)\"\\)\\]");
    private static final Pattern ATOM = Pattern.compile("(~?)\\s*([A-Za-z_][\\w-]*(?::[\\w-]+)?|<[^>]*>)\\s*\\((.*)\\)", Pattern.DOTALL);
    private static final Pattern PREFIXED_NAME = Pattern.compile("([A-Za-z_][\\w-]*):([\\w-]*)");

    /** a directive, fact or rule, at [start, end) of the text, with comments removed */
    static class Statement {
        final int start, end;
        final String content;

        Statement(int start, int end, String content) {
            this.start = start;
            this.end = end;
            this.content = content;
        }

        boolean isDirective() {
            return content.startsWith("@");
        }
    }

    private final String text;
    private final List<Statement> statements;
    private final List<Rule> rules = new ArrayList<>();
    private final Map<String, String> prefixes = new HashMap<>();

    private RuleProgram(String text) {
        this.text = text;
        this.statements = split(text);
        for (Statement statement : statements) {
            if (statement.isDirective()) {
                Matcher prefix = PREFIX.matcher(statement.content + ".");
                if (prefix.matches())
                    prefixes.put(prefix.group(1), prefix.group(2));
            } else {
                Rule rule = parseRule(statement.content);
                if (rule != null)
                    rules.add(rule);
            }
        }
    }

    public static RuleProgram parse(String text) {
        return new RuleProgram(text);
    }

    public String getText() {
        return text;
    }

    public List<Rule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    /** the text without the directives @export */
    public String withoutExports() {
        StringBuilder result = new StringBuilder();
        int last = 0;
        for (Statement statement : statements)
            if (statement.content.startsWith("@export")) {
                result.append(text, last, statement.start);
                last = statement.end;
            }
        return result.append(text.substring(last)).toString();
    }

    /** the name of a predicate as Nemo writes it, with its prefix expanded */
    public String expandPredicate(String predicate) {
        if (predicate.startsWith("<") && predicate.endsWith(">"))
            return predicate.substring(1, predicate.length() - 1);
        Matcher prefixed = PREFIXED_NAME.matcher(predicate);
        if (prefixed.matches() && prefixes.containsKey(prefixed.group(1)))
            return prefixes.get(prefixed.group(1)) + prefixed.group(2);
        return predicate;
    }

    /** a constant as Nemo writes it in a trace, an IRI in angle brackets */
    public String expandConstant(String constant) {
        Matcher prefixed = PREFIXED_NAME.matcher(constant);
        if (prefixed.matches() && prefixes.containsKey(prefixed.group(1)))
            return "<" + prefixes.get(prefixed.group(1)) + prefixed.group(2) + ">";
        return constant;
    }

    /** the statements of the text, each ending with a '.' outside of IRIs, strings and comments */
    private static List<Statement> split(String text) {
        List<Statement> result = new ArrayList<>();
        StringBuilder content = new StringBuilder();
        int start = -1;
        boolean inIri = false, inString = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                content.append(c);
                if (c == '\\' && i + 1 < text.length())
                    content.append(text.charAt(++i));
                else if (c == '"')
                    inString = false;
                continue;
            }
            if (inIri) {
                content.append(c);
                if (c == '>')
                    inIri = false;
                continue;
            }
            if (c == '%') {
                while (i + 1 < text.length() && text.charAt(i + 1) != '\n')
                    i++;
                continue;
            }
            if (start < 0 && !Character.isWhitespace(c))
                start = i;
            if (c == '.' && (i + 1 == text.length() || Character.isWhitespace(text.charAt(i + 1)) || text.charAt(i + 1) == '%')) {
                result.add(new Statement(start, i + 1, content.toString().trim()));
                content = new StringBuilder();
                start = -1;
                continue;
            }
            if (c == '"')
                inString = true;
            else if (c == '<' && isIriStart(text, i))
                inIri = true;
            content.append(c);
        }
        if (!content.toString().trim().isEmpty())
            throw new IllegalArgumentException("no '.' at the end of: " + content.toString().trim());
        return result;
    }

    // '<' starts an IRI unless it is a comparison: "?x < 5", "?x <= 5"
    private static boolean isIriStart(String text, int i) {
        return i + 1 < text.length() && !Character.isWhitespace(text.charAt(i + 1)) && text.charAt(i + 1) != '=';
    }

    /** the rule in a statement, or null if it is a fact */
    private static Rule parseRule(String content) {
        String name = null;
        Matcher annotations = ANNOTATIONS.matcher(content);
        if (annotations.find()) {
            Matcher nameMatcher = NAME.matcher(annotations.group());
            if (nameMatcher.find())
                name = nameMatcher.group(1);
            content = content.substring(annotations.end());
        }
        List<String> parts = splitTopLevel(content, ":-");
        if (parts.size() < 2)
            return null;
        if (parts.size() > 2)
            throw new IllegalArgumentException("more than one ':-' in: " + content);
        List<Atom> head = new ArrayList<>();
        for (String atom : splitTopLevel(parts.get(0), ",")) {
            Literal literal = parseLiteral(atom);
            if (!literal.isPositiveAtom())
                throw new IllegalArgumentException("no atom in the head: " + atom);
            head.add(literal.getAtom());
        }
        List<Literal> body = new ArrayList<>();
        for (String literal : splitTopLevel(parts.get(1), ","))
            body.add(parseLiteral(literal));
        return new Rule(name, head, body);
    }

    private static Literal parseLiteral(String text) {
        Matcher matcher = ATOM.matcher(text);
        if (!matcher.matches())
            return Literal.other(text);
        Atom atom = new Atom(matcher.group(2), splitTopLevel(matcher.group(3), ","));
        return matcher.group(1).isEmpty() ? Literal.positive(atom) : Literal.negated(atom);
    }

    /** the non-empty, trimmed parts of the text between the separators outside of parentheses, IRIs and strings */
    static List<String> splitTopLevel(String text, String separator) {
        List<String> parts = new ArrayList<>();
        int depth = 0, last = 0;
        boolean inIri = false, inString = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                if (c == '\\')
                    i++;
                else if (c == '"')
                    inString = false;
            } else if (inIri) {
                if (c == '>')
                    inIri = false;
            } else if (c == '"')
                inString = true;
            else if (c == '<' && isIriStart(text, i))
                inIri = true;
            else if (c == '(')
                depth++;
            else if (c == ')')
                depth--;
            else if (depth == 0 && text.startsWith(separator, i)) {
                parts.add(text.substring(last, i).trim());
                last = i + separator.length();
                i = last - 1;
            }
        }
        parts.add(text.substring(last).trim());
        parts.removeIf(String::isEmpty);
        return parts;
    }
}
