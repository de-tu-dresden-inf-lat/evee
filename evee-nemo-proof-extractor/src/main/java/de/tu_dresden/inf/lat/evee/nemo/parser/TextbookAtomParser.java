package de.tu_dresden.inf.lat.evee.nemo.parser;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;

import com.google.common.collect.Sets;

import de.tu_dresden.inf.lat.evee.nemo.parser.exceptions.ConceptTranslationError;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;

public class TextbookAtomParser extends AbstractAtomParser{

    private final String
        EQUIVALENCE_MAIN = "mainEquivClass",
        SUBOF_MAIN = "mainSubClassOf",
        SUBOF_INF = "http://rulewerk.semantic-web.org/inferred/subClassOf",
        SUBOF_NF = "http://rulewerk.semantic-web.org/normalForm/subClassOf",
        SUBOF_PREPARE = "prepareSco",

        SUBPROP = "http://rulewerk.semantic-web.org/normalForm/subProp",
        SUBPROP_DIR = "directSubProp",

        SUB_CONJ_INF = "http://rulewerk.semantic-web.org/inferred/subClassConj",
        SUB_EX_INF = "http://rulewerk.semantic-web.org/inferred/subClassEx",
        SUP_EX_INF = "http://rulewerk.semantic-web.org/inferred/supClassEx";
        
    private final Set<String> subClassOfNames = Sets.newHashSet(SUBOF_MAIN, SUBOF_INF, SUBOF_NF, SUBOF_PREPARE);

    public TextbookAtomParser(){}

    @Override
    public Set<String> getAxiomPredicates(){
        Set<String> predicates = Sets.newHashSet(EQUIVALENCE_MAIN, SUBPROP, SUBPROP_DIR, SUB_CONJ_INF, SUB_EX_INF, SUP_EX_INF, TRIPLE);
        predicates.addAll(subClassOfNames);
        return predicates;
    }

    @Override
    public OWLAxiom toOwlAxiom(String atom) throws ProofNotSupportedException, ConceptTranslationError {
        String predName = parsingHelper.getPredicateName(atom);
        List<String> args = parsingHelper.getPredicateArguments(atom);

        if(subClassOfNames.contains(predName))
            return parseSubClassAxiom(args);
        else if(predName.equals(EQUIVALENCE_MAIN))
            return parseEquivalenceClassesAxiom(args);
        else if(predName.equals(SUBPROP) || predName.equals(SUBPROP_DIR))
            return parseSubProperty(args);
        else if(predName.equals(SUB_CONJ_INF))
            return parseSubClassConjunction(args);
        else if(predName.equals(SUB_EX_INF))
            return parseSubClassExistential(args);
        else if(predName.equals(SUP_EX_INF))
            return parseSupClassExistential(args);
        else if(predName.equals(TRIPLE))
            return parseTriple(args);

        return defaultAxiom;
    }

    private OWLAxiom parseEquivalenceClassesAxiom(List<String> args) throws ProofNotSupportedException, ConceptTranslationError {
        return parseEquivalenceClassesAxiom(args.get(0), args.get(1));
    }

    private OWLAxiom parseSubClassAxiom(List<String> args) throws ProofNotSupportedException, ConceptTranslationError{
        return parseSubClassAxiom(args.get(0), args.get(1));
    }
    
    private OWLAxiom parseSubProperty(List<String> args) {      
		return parseSubProperty(args.get(0), args.get(1));
	}
    
    private OWLAxiom parseSubClassConjunction(List<String> args) throws ProofNotSupportedException, ConceptTranslationError{
        OWLClassExpression sup;
        Set<OWLClassExpression> conjuncts = new HashSet<>();

        sup = placeholderParser.parseConceptOrPlaceholder(args.get(2));
        conjuncts.add(placeholderParser.parseConceptOrPlaceholder(args.get(0)));
        conjuncts.add(placeholderParser.parseConceptOrPlaceholder(args.get(1)));

        return owlHelper.getOWLSubClassOfAxiom(owlHelper.getOWLConjunction(conjuncts), sup);
    }

    private OWLAxiom parseSubClassExistential(List<String> args) throws ProofNotSupportedException, ConceptTranslationError{
        OWLClassExpression sup, existCls;
        OWLObjectPropertyExpression prop = parseProp(parsingHelper.format(args.get(0)));

        sup = placeholderParser.parseConceptOrPlaceholder(args.get(2));
        existCls = placeholderParser.parseConceptOrPlaceholder(args.get(1));

        OWLClassExpression restriction = owlHelper.getOWLExistentialRestriction(prop, existCls);
        
        return owlHelper.getOWLSubClassOfAxiom(restriction, sup);
    }

    private OWLAxiom parseSupClassExistential(List<String> args) throws ProofNotSupportedException, ConceptTranslationError{
        OWLClassExpression sub, existCls;
        OWLObjectPropertyExpression prop = parseProp(parsingHelper.format(args.get(1)));

        sub = placeholderParser.parseConceptOrPlaceholder(args.get(0));
        existCls = placeholderParser.parseConceptOrPlaceholder(args.get(2));
   
        OWLClassExpression restriction = owlHelper.getOWLExistentialRestriction(prop, existCls);
        
        return owlHelper.getOWLSubClassOfAxiom(sub, restriction);
    }  
    
}
