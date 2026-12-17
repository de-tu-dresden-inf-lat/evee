package scala.de.tu_dresden.inf.lat.evee.eliminationProofs.fame

import de.tu_dresden.inf.lat.evee.eliminationProofs.{FameBasedHeuristicProofGenerator, FameBasedSizeMinimalProofGenerator, FameBasedSymbolMinimalProofGenerator, FameBasedWeightedSizeMinimalProofGenerator}
import de.tu_dresden.inf.lat.evee.general.tools.BasicProgressBar
import de.tu_dresden.inf.lat.evee.proofs.data.Inference
import de.tu_dresden.inf.lat.evee.proofs.data.exceptions.ProofNotSupportedException
import de.tu_dresden.inf.lat.evee.proofs.interfaces.IProofGenerator
import de.tu_dresden.inf.lat.evee.proofs.tools.evaluators.CorrectnessEvaluator
import de.tu_dresden.inf.lat.prettyPrinting.formatting.SimpleOWLFormatterCl
import org.junit.jupiter.api.Assertions.{assertEquals, fail}
import org.junit.jupiter.api.Test
import org.semanticweb.owlapi.apibinding.OWLManager
import org.semanticweb.owlapi.model.{AddImport, IRI, OWLAxiom, OWLOntology}

import java.io.File
import scala.collection.JavaConverters._
import scala.io.Source

class DiscoveredFameBugsTests {

  // Issue 36
  @Test
  def testSpicyPizzaBug(): Unit = {

    val manager = OWLManager.createOWLOntologyManager()
    val factory = manager.getOWLDataFactory()
    val ontology = manager.loadOntology(IRI.create("http://protege.stanford.edu/ontologies/pizza/pizza.owl"))

    val axiom =  factory.getOWLEquivalentClassesAxiom(
      factory.getOWLClass(IRI.create("http://www.co-ode.org/ontologies/pizza/pizza.owl#SpicyPizza")),
      factory.getOWLClass(IRI.create("http://www.co-ode.org/ontologies/pizza/pizza.owl#SpicyPizzaEquivalent"))
    )

    val proofGenerator1 = new FameBasedHeuristicProofGenerator()

    proofGenerator1.setOntology(ontology)

    val proof1 = proofGenerator1.getProof(axiom)

    print(proof1)


    val proofGenerator2 = new FameBasedSizeMinimalProofGenerator()

    proofGenerator2.setOntology(ontology)

    val proof2 = proofGenerator2.getProof(axiom)

    print(proof2)


    val proofGenerator3 = new FameBasedSymbolMinimalProofGenerator()

    proofGenerator3.setOntology(ontology)

    val proof3 = proofGenerator3.getProof(axiom)

    print(proof3)
  }

  // Issue ??
  //@Test
  def testPizzaBug(): Unit = {

    val manager = OWLManager.createOWLOntologyManager()
    val factory = manager.getOWLDataFactory()
    val ontology = manager.loadOntology(IRI.create("http://protege.stanford.edu/ontologies/pizza/pizza.owl"))

    val axiom = factory.getOWLSubClassOfAxiom(
      factory.getOWLClass(IRI.create("http://www.co-ode.org/ontologies/pizza/pizza.owl#FourSeasons")),
      factory.getOWLClass(IRI.create("http://www.co-ode.org/ontologies/pizza/pizza.owl#MeatyPizza"))
    )

    val proofGenerator = new FameBasedSizeMinimalProofGenerator()

    proofGenerator.setOntology(ontology)

    val proof = proofGenerator.getProof(axiom)

    print(proof)
  }

  // Issue #21
  //@Test
  def testLUBMBug() = {

    val manager = OWLManager.createOWLOntologyManager()
    val factory = manager.getOWLDataFactory()
    val ontStream = getClass.getClassLoader.getResourceAsStream("univ-bench.owl.xml")
    val ontology = manager.loadOntologyFromOntologyDocument(ontStream)

    val axiom = factory.getOWLSubClassOfAxiom(
      factory.getOWLClass(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#ResearchAssistant")),
      factory.getOWLObjectIntersectionOf(
        factory.getOWLClass(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#Person")),
        factory.getOWLObjectSomeValuesFrom(
          factory.getOWLObjectProperty(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#worksFor")),
          factory.getOWLClass(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#Organization"))
        )
      )
    )

    val proofGenerator = new FameBasedSymbolMinimalProofGenerator()

    proofGenerator.setOntology(ontology)
    val proof = proofGenerator.getProof(axiom)
    println(proof)
  }

  // Related to Issue #21
  @Test
  def testLUBMBug2() = {

    val manager = OWLManager.createOWLOntologyManager()
    val factory = manager.getOWLDataFactory()
    val ontStream = getClass.getClassLoader.getResourceAsStream("univ-bench.owl.xml")
    val ontology = manager.loadOntologyFromOntologyDocument(ontStream)

    val axiom = factory.getOWLSubClassOfAxiom(
      factory.getOWLClass(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#ResearchAssistant")),
      factory.getOWLObjectIntersectionOf(
        factory.getOWLClass(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#Person")),
        factory.getOWLObjectSomeValuesFrom(
          factory.getOWLObjectProperty(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#worksFor")),
          factory.getOWLClass(IRI.create("http://swat.cse.lehigh.edu/onto/univ-bench.owl#Organization"))
        )
      )
    )

    val proofGenerator = new FameBasedHeuristicProofGenerator()

    proofGenerator.setOntology(ontology)
    val proof = proofGenerator.getProof(axiom)
    println(proof)
  }
  // Issue #26
  //@Test
  def testMatchError() = {

    val manager = OWLManager.createOWLOntologyManager()
    val factory = manager.getOWLDataFactory()
    val ontStream = getClass.getClassLoader.getResourceAsStream("dco-debugit.debugit-core-ontology.1.owl.xml")
    val ontology = manager.loadOntologyFromOntologyDocument(ontStream)

    val proofGenerator = new FameBasedWeightedSizeMinimalProofGenerator()

    val axiom = factory.getOWLSubClassOfAxiom(
      factory.getOWLClass(IRI.create("http://purl.org/imbi/dco/dco#VentilatorAssociatedPneumoniaProcess")),
      factory.getOWLClass(IRI.create("http://purl.org/biotop/biotop.owl#NoncanonicalProcessualEntity"))
    )

    proofGenerator.addProgressTracker(new BasicProgressBar())

    proofGenerator.setOntology(ontology)

    val proof = proofGenerator.getProof(axiom)
    println(proof)
  }

  // Issue #28
  @Test
  def testLostWhileForgetting(): Unit ={
    val manager = OWLManager.createOWLOntologyManager()
    val factory = manager.getOWLDataFactory()
    val ontStream = getClass.getClassLoader.getResourceAsStream("spo.skin-physiology-ontology.1.owl.xml")
    val ontology = manager.loadOntologyFromOntologyDocument(ontStream)

    val proofGenerator = new FameBasedWeightedSizeMinimalProofGenerator()

    val axiom = factory.getOWLSubClassOfAxiom(
      factory.getOWLClass(IRI.create("http://www.semanticweb.org/ontologies/2008/8/MultiscaleSkinPhysiologyOntology.owl#SebaceousGland")),
      factory.getOWLObjectIntersectionOf(
        factory.getOWLClass(IRI.create("http://www.semanticweb.org/ontologies/2008/8/MultiscaleSkinPhysiologyOntology.owl#Gland")),
        factory.getOWLObjectSomeValuesFrom(
          factory.getOWLObjectProperty(IRI.create("http://www.obofoundry.org/ro/ro.owl#agent_in")),
          factory.getOWLClass(IRI.create("http://www.semanticweb.org/ontologies/2008/8/SPO_lightweight_merged.owl#SecretionByLysis"))
        )
      )
    )

    proofGenerator.setOntology(ontology)
    val proof = proofGenerator.getProof(axiom)
  }


  // related to Issue #28
  @Test
  def testLostWhileForgettingHeuristic(): Unit ={
    val manager = OWLManager.createOWLOntologyManager()
    val factory = manager.getOWLDataFactory()
    val ontStream = getClass.getClassLoader.getResourceAsStream("spo.skin-physiology-ontology.1.owl.xml")
    val ontology = manager.loadOntologyFromOntologyDocument(ontStream)

    val proofGenerator = new FameBasedHeuristicProofGenerator()

    val axiom = factory.getOWLSubClassOfAxiom(
      factory.getOWLClass(IRI.create("http://www.semanticweb.org/ontologies/2008/8/MultiscaleSkinPhysiologyOntology.owl#SebaceousGland")),
      factory.getOWLObjectIntersectionOf(
        factory.getOWLClass(IRI.create("http://www.semanticweb.org/ontologies/2008/8/MultiscaleSkinPhysiologyOntology.owl#Gland")),
        factory.getOWLObjectSomeValuesFrom(
          factory.getOWLObjectProperty(IRI.create("http://www.obofoundry.org/ro/ro.owl#agent_in")),
          factory.getOWLClass(IRI.create("http://www.semanticweb.org/ontologies/2008/8/SPO_lightweight_merged.owl#SecretionByLysis"))
        )
      )
    )

    proofGenerator.setOntology(ontology)
    val proof = proofGenerator.getProof(axiom)
    println(proof)
  }


  private val factory = OWLManager.getOWLDataFactory()
  private def cls(name: String) = factory.getOWLClass(IRI.create("http://ex.org/" + name))
  private val r = factory.getOWLObjectProperty(IRI.create("http://ex.org/r"))

  private def generators: Seq[IProofGenerator[OWLAxiom, OWLOntology]] = Seq(new FameBasedHeuristicProofGenerator(),
    new FameBasedSymbolMinimalProofGenerator(), new FameBasedSizeMinimalProofGenerator(),
    new FameBasedWeightedSizeMinimalProofGenerator())

  /** an ontology that imports the given axioms */
  private def importing(axioms: OWLAxiom*): OWLOntology = {
    val manager = OWLManager.createOWLOntologyManager()
    val imported = IRI.create("http://ex.org/imported")
    manager.createOntology(axioms.toSet[OWLAxiom].asJava, imported)
    val ontology = manager.createOntology(IRI.create("http://ex.org/main"))
    manager.applyChange(new AddImport(ontology, factory.getOWLImportsDeclaration(imported)))
    ontology
  }

  /** A ⊑ ∃r.B, A ⊑ ∀r.C, ∃r.(B ⊓ C) ⊑ D entail A ⊑ D, also if they are imported, as in the wine ontology (#35) */
  @Test
  def importedAxioms(): Unit = {
    val goal = factory.getOWLSubClassOfAxiom(cls("A"), cls("D"))
    val axioms = Seq[OWLAxiom](
      factory.getOWLSubClassOfAxiom(cls("A"), factory.getOWLObjectSomeValuesFrom(r, cls("B"))),
      factory.getOWLSubClassOfAxiom(cls("A"), factory.getOWLObjectAllValuesFrom(r, cls("C"))),
      factory.getOWLSubClassOfAxiom(factory.getOWLObjectSomeValuesFrom(r,
        factory.getOWLObjectIntersectionOf(cls("B"), cls("C"))), cls("D")))
    val evaluator = new CorrectnessEvaluator()
    evaluator.setTask(new Inference[OWLAxiom](goal, "task", axioms.asJava))
    for (generator <- generators) {
      generator.setOntology(importing(axioms: _*))
      assertEquals(1d, evaluator.evaluate(generator.getProof(goal)), 0d, generator.toString)
    }
  }

  /**
   * As Country ⊑ DomainConcept in the pizza ontology (#35): only Country ≡ DomainConcept ⊓ {a, b} entails it, and
   * ALC has no nominals
   */
  @Test
  def notEntailedInALC(): Unit = {
    val goal = factory.getOWLSubClassOfAxiom(cls("Country"), cls("DomainConcept"))
    val definition = factory.getOWLEquivalentClassesAxiom(cls("Country"), factory.getOWLObjectIntersectionOf(
      cls("DomainConcept"), factory.getOWLObjectOneOf(factory.getOWLNamedIndividual(IRI.create("http://ex.org/a")),
        factory.getOWLNamedIndividual(IRI.create("http://ex.org/b")))))
    for (generator <- generators)
      try {
        generator.setOntology(OWLManager.createOWLOntologyManager().createOntology(Set[OWLAxiom](definition).asJava))
        generator.getProof(goal)
        fail(generator.toString)
      } catch {
        case _: ProofNotSupportedException =>
      }
  }

}
