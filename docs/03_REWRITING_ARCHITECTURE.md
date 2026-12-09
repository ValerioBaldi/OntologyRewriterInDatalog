# 03 — Rewriting architecture

[Documentation index](INDEX.md)

## Pipeline

```text
OWL document -> OWL API -> OntologyTranslator -> Program (facts + rules)
                                  ^                   |
                                  |                   +--> DLV serializers
                               IriMapper              +--> Souffle serializers
                                  |
SPARQL query -> Apache Jena -> QueryTranslator -> query Program
                                  |
                                  +--> query serializers
```

`Main` constructs a fresh `IriMapper`, translates the ontology, writes five ontology programs, translates every query with the same mapper and finally persists the mapping. External Datalog engines evaluate the resulting programs in a separate step.

## Ontology rewriting modules

The method names below match the implementation:

| Stage | Methods / responsibility |
| --- | --- |
| Input encoding | `OntologyEncoding`: translate selected ABox and TBox axioms into facts |
| Vocabulary | `addComplementPredicates`, `addSignaturePredicates`: complement and signature information |
| Built-ins | `encodingTopAndBottomPredicates`, `TopAndBottomAxioms`: designated top/bottom symbols and associated rules |
| Consistency | `addInconsistencyAxioms`: integrity constraints for selected violations |
| Witnesses | `createWitnesses`: auxiliary class and role witnesses |
| Positive inference | `InferenceOfABoxFacts`, `PositiveTboxAxioms`: derive class/property assertions and TBox consequences |
| Negative information | `EncodingDisjointedness`, `SymmetryOfDisjointednessAndInverse`, `EncodingDistinct`: disjointness, inverse symmetry and inequality |
| Role characteristics | `TBoxReflexivity`, `ABoxReflexivity`: reflexivity and irreflexivity propagation |
| Answer-facing predicates | `RemoveWitnessesAndAuxiliaryAxioms`: derive `classInstF`, `roleInstF`, `subClassF`, `subRoleF` using signature conditions |

The rules are modularly organized in Java. The internal rule language uses positive body atoms, single heads and headless constraints; it does not generate disjunctive rule heads. This is not a claim of linear Datalog in the technical sense of at most one recursive body atom per rule.

## Encoding examples

For `Lion ⊑ Mammal` and `Lion(Simba)`, the ontology encoding contains `subClass(lion,mammal)` and `classInst(simba,lion)` (assuming no naming collision). Inference rules can derive membership of Simba in Mammal. `classInstF` exposes derived assertions over the signature. A property assertion uses the order `roleInst(subject,object,property)` rather than a binary predicate named after each OWL property. This uniform representation enables variables in positions that refer to classes or roles.

Witnesses are generated using `w_`, `ws_` and `wo_` prefixes. Complements use `not_`. The IRI mapper lowercases the first character, replaces unsupported local-name characters and adds suffixes to resolve collisions between mapped IRIs. Generated auxiliary symbols are not protected by a global reservation scheme; consult the limitations before using unfamiliar vocabularies.

Rule 17 is intentionally not active: the implementation avoids materializing every pair for the top object property. An explicit top-property query is rewritten to two individual-signature conditions. This optimization does not imply equivalent behavior for all variable-predicate metaqueries.
