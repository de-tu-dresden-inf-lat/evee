package de.tu_dresden.inf.lat.evee.nemo.parser;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofGenerationException;
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException;

import org.semanticweb.owlapi.model.*;

import de.tu_dresden.inf.lat.evee.nemo.parser.exceptions.ConceptTranslationError;
import de.tu_dresden.inf.lat.evee.nemo.tracing.TraceExport;
import de.tu_dresden.inf.lat.evee.proofs.data.Inference;
import de.tu_dresden.inf.lat.evee.proofs.data.Proof;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IInference;
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProof;
import de.tu_dresden.inf.lat.evee.proofs.tools.MinimalProofExtractor;
import de.tu_dresden.inf.lat.evee.proofs.tools.ProofTools;
import de.tu_dresden.inf.lat.evee.proofs.tools.measures.TreeSizeMeasure;

public class NemoProofParser {

    private AbstractAtomParser atomParser;
    // translations of atoms, valid for the facts the atom parser was last initialised with
    private final Map<String, OWLAxiom> translations = new HashMap<>();

    public NemoProofParser(){}

    public void setAtomParser(AbstractAtomParser atomParser){
        this.atomParser = atomParser;
        translations.clear();
    }

    public String subClassAxiomToNemoString(OWLSubClassOfAxiom axiom){
        String superClass = formatTopAndBottom(axiom.getSuperClass().asOWLClass());
        String subClass = formatTopAndBottom(axiom.getSubClass().asOWLClass());

        return String.format("mainSubClassOf(%s,%s)", subClass, superClass);
    }

    private String EquivClassAxiomToNemString(OWLEquivalentClassesAxiom axiom) {
        List<OWLClassExpression> classes = axiom.getClassExpressionsAsList();

        return String.format("mainEquivClass(%s, %s)", formatTopAndBottom(classes.get(0)),
                formatTopAndBottom(classes.get(1)));
    }

    private String formatTopAndBottom(OWLClassExpression clsExpression) {
        if (clsExpression.isOWLNothing())
            return "<http://www.w3.org/2002/07/owl#Nothing>";
        if (clsExpression.isOWLThing())
            return "<http://www.w3.org/2002/07/owl#Thing>";
        return clsExpression.toString();
    }

    public String axiomToNemoString(OWLAxiom axiom) throws ProofGenerationException {
        if (axiom.isOfType(AxiomType.SUBCLASS_OF))
            return subClassAxiomToNemoString((OWLSubClassOfAxiom) axiom);
        if (axiom.isOfType(AxiomType.EQUIVALENT_CLASSES))
            return EquivClassAxiomToNemString((OWLEquivalentClassesAxiom) axiom);
            
        throw new ProofNotSupportedException("Axiom type is not supported by this proof generator!");
    }

    /*
     * parses IProof<String> to IProof<OWLAxiom>
     * a AtomParser needs to be set before calling this method (via constructor or setAtomParser())
     */
    public IProof<OWLAxiom> toProofOWL(IProof<String> proofStr) throws ProofNotSupportedException, ConceptTranslationError{
        if (atomParser == null)
            throw new IllegalStateException("no AtomParser configured");

        atomParser.initFacts(proofStr.getInferences());
        translations.clear();

        String finalConc = proofStr.getFinalConclusion();
        IProof<OWLAxiom>  proof = new Proof<>(toOwlAxiom(finalConc));

        for(IInference<String> infStr:proofStr.getInferences()){
            IInference<OWLAxiom> parsedInf = toInferenceOWL(infStr);
            if (parsedInf != null)
                proof.addInference(parsedInf);
        }

        return mininmizeProof(proof);
    }

    /*
     * parses the inferences of an export to a derivation structure with the goal as final conclusion; atoms that
     * parse to the same axioms give one inference, and the axioms in notAsserted get no inference without premises
     */
    public IProof<OWLAxiom> toDerivationStructureOWL(TraceExport export, OWLAxiom goal, Set<OWLAxiom> notAsserted)
            throws ProofNotSupportedException, ConceptTranslationError {
        initFacts(export.getFacts());
        Set<IInference<OWLAxiom>> inferences = new LinkedHashSet<>();
        for (IInference<String> infStr : export.getInferences()) {
            IInference<OWLAxiom> inference = toInferenceOWL(infStr);
            if (inference != null && !(ProofTools.ASSERTED_1.equals(inference.getRuleName())
                    && notAsserted.contains(inference.getConclusion())))
                inferences.add(inference);
        }
        return new Proof<>(goal.getAxiomWithoutAnnotations(), new ArrayList<>(inferences));
    }

    /*
     * sets the facts from which toInferenceOWL parses placeholders: TRIPLE, repOf and repOfProp, as Nemo writes them
     * in a trace; toProofOWL takes them from the proof instead
     */
    public void initFacts(Collection<String> facts){
        if (atomParser == null)
            throw new IllegalStateException("no AtomParser configured");

        atomParser.initFacts(facts);
        translations.clear();
    }

    /*
     * parses IInference<String> to IInference<OWLAxiom>, or null if the conclusion is no axiom or the inference is
     * a tautology (its conclusion is among its premises); premises that are no axioms are left out
     */
    public IInference<OWLAxiom> toInferenceOWL(IInference<String> infStr) throws ProofNotSupportedException, ConceptTranslationError{
        if (atomParser == null)
            throw new IllegalStateException("no AtomParser configured");

        OWLAxiom conclusion = toOwlAxiom(infStr.getConclusion());
        if (conclusion == atomParser.getDefaultAxiom())
            return null;

        List<OWLAxiom> premises = parsePremises(infStr.getPremises());
        if (premises.contains(conclusion))
            return null;

        return new Inference<>(conclusion, infStr.getRuleName(), premises);
    }

    // the translation of an atom; atoms recur in many inferences, so each is translated once per set of facts
    private OWLAxiom toOwlAxiom(String atom) throws ProofNotSupportedException, ConceptTranslationError{
        OWLAxiom axiom = translations.get(atom);
        if (axiom == null) {
            axiom = atomParser.toOwlAxiom(atom);
            translations.put(atom, axiom);
        }
        return axiom;
    }

    private List<OWLAxiom> parsePremises(List<? extends String> premises) throws ProofNotSupportedException, ConceptTranslationError{
        List<OWLAxiom> result = new ArrayList<>();
        for(String p : premises) {
            OWLAxiom parsed = toOwlAxiom(p);
            if (parsed == atomParser.getDefaultAxiom())
                continue;
            
            result.add(parsed);
        }
        
        return result;
    }

    private IProof<OWLAxiom> mininmizeProof(IProof<OWLAxiom> proof){
        try {
            proof = new MinimalProofExtractor<>(new TreeSizeMeasure<OWLAxiom>()).extract(proof);
        }catch (Exception e){}

        return proof;
    }
}
