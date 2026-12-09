# 04 — Supported ontology fragment

[Documentation index](INDEX.md)

The following table is based on the actual branches in `OntologyTranslator.OntologyEncoding`, not on the full OWL 2 QL specification. Use named classes, named individuals and named object properties. The parser is OWL API; accepted parsing syntax does not imply supported reasoning semantics.

| Axiom family | Implemented form / encoding |
| --- | --- |
| Class assertion | Named individual and named class -> `classInst` |
| Object-property assertion | Named subject, object and property -> `roleInst` |
| Different individuals | Named pairs -> symmetric `distinct` facts |
| Subclass | Named class to named class -> `subClass` |
| Negative class inclusion | Named class to complement of named class -> complement-based disjointness encoding |
| Disjoint classes | Pairs of named classes -> complement-based subclass encoding |
| Sub-object-property | Named subproperty and superproperty -> `subRole` |
| Disjoint object properties | Pairs of named properties -> complement-based subrole encoding |
| Object-property domain | Named property and named class -> `domain(class,role)` |
| Object-property range | Named property and named class -> `rangeP(class,role)` |
| Inverse object properties | Two named properties -> symmetric `inverse` facts |
| Reflexive / irreflexive properties | Named property -> `reflexive` / `irreflexive` |
| Entity vocabulary | Named individuals, classes and object properties -> signature facts |

Class/role disjointness is initially encoded using auxiliary complement symbols; inference rules derive the relations used by queries. N-ary different-individual and disjointness axioms are expanded over applicable named pairs.

The same IRI may be used in more than one supported entity category. A shared symbol allows the rewriting to express metaqueries connecting class and individual uses. A declaration contributes to the signature; it is not itself a general logical assertion.

## Unsupported or unverified input

No dedicated translation branch exists for data property axioms, literals, equality (`SameIndividual`), general existential restrictions, equivalent classes/properties, property chains, negative property assertions or arbitrary complex class expressions. Some constructs may be skipped and others may fail on conversion to named OWL entities. OWL imports are not explicitly traversed using an imports-included closure in the encoding; prefer self-contained inputs. The program does not validate the full input against an OWL 2 QL profile or the implemented fragment.

Use consistent ontologies. Explicit `owl:Thing`, `owl:Nothing`, top/bottom object properties and generated auxiliary names need additional checks due to the symbol mapping described in [limitations](09_LIMITATIONS_AND_TROUBLESHOOTING.md). Do not interpret parser acceptance as a completeness guarantee.
