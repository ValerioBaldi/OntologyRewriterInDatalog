# 10 — Glossary

[Documentation index](INDEX.md)

| Term | Meaning in this project |
| --- | --- |
| OWL 2 QL | OWL 2 profile designed for scalable query answering; only the implemented fragment is supported here. |
| MSER | Metamodeling Semantics Entailment Regime, the intended semantics of the research rewriting. |
| ABox | Assertions about individuals, their class memberships and relationships. |
| TBox | Schema-level axioms such as class and role inclusions. |
| Metaquery | Query that can relate schema entities and their use as individuals, or query class/property positions. |
| IRI | Internationalized Resource Identifier used for ontology entities. |
| Punning | Use of the same IRI in different entity categories; the rewriting uses one mapped symbol for the same IRI. |
| Datalog | Rule-based relational language used as the target representation. |
| Fact / rule | Ground atom / implication with a head and body. |
| Integrity constraint | Headless rule expressing a prohibited condition. |
| Signature | Represented ontology vocabulary; tracked through category-specific and general predicates. |
| Witness | Auxiliary symbol introduced for reasoning; filtered from answer-facing predicates via signature conditions. |
| Materialization | Computation of derived relations before evaluating queries. |
| Direct evaluation | Evaluation of ontology and query together without reusing a saved materialization. |
| Magic Sets | Query-directed transformation intended to restrict bottom-up computation to relevant bindings. |
| Safe rule | Every head variable occurs in the body (for these positive rules). |
| `query_result` | Generated answer predicate; its ordered arguments correspond to the projected SPARQL variables. |
