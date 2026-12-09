# 05 — SPARQL and metaqueries

[Documentation index](INDEX.md)

The query translator accepts SELECT, SELECT DISTINCT and SELECT * with at least one projected variable, positive triple patterns, conjunctions and UNION. Every projected variable must be bound in every translated alternative. Each alternative produces a safe rule with the same `query_result` head. Answers are sets of tuples, including for plain SELECT; duplicate counts, ordering and unbound values are not preserved as in full SPARQL.

## Triple mapping

| SPARQL pattern | Datalog body (schematic) |
| --- | --- |
| `?x rdf:type ?c` | `classInstF(X,C)` |
| `?x ex:someRole ?y` | `roleInstF(X,Y,someRole)` |
| `?x ?r ?y` | `roleInstF(X,Y,R)` |
| `?c rdfs:subClassOf ?d` | `subClassF(C,D)` |
| `?r rdfs:subPropertyOf ?s` | `subRoleF(R,S)` |
| `?r rdfs:domain ?c` | `domain(C,R)` plus class/role signature checks |
| `?r rdfs:range ?c` | `rangeP(C,R)` plus class/role signature checks |
| `?r owl:inverseOf ?s` | `inverse(R,S)` plus role signature checks |
| `?c owl:disjointWith ?d` | `disjC(C,D)` plus class signature checks |
| `?r owl:propertyDisjointWith ?s` | `disjR(R,S)` plus role signature checks |
| `?x owl:differentFrom ?y` | `distinct(X,Y)` plus general signature checks |
| `?c rdf:type owl:Class` / `rdfs:Class` | `inSignatureC(C)` |
| `?r rdf:type owl:ObjectProperty` / `rdf:Property` | `inSignatureR(R)` |
| `?x rdf:type owl:NamedIndividual` | `inSignatureI(X)` |
| `?r rdf:type owl:ReflexiveProperty` | `reflexive(R)` plus role signature check |
| `?r rdf:type owl:IrreflexiveProperty` | `irreflexive(R)` plus role signature check |
| `?x owl:topObjectProperty ?y` | `inSignatureI(X), inSignatureI(Y)` |
| `?x owl:bottomObjectProperty ?y` | `roleInstF(X,Y,bottomR)` |

`rdf:type owl:Thing` and `rdf:type owl:Nothing` map to `classInstF` with `topC` and `bottomC`. See the built-in limitations before relying on explicit built-in IRIs. `?x ?r ?y` enumerates represented object-property assertions, not arbitrary RDF triples or the complete top-property Cartesian product.

## Metaquery example

```sparql
PREFIX ex: <https://example.org/rewriter#>
PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#>
SELECT DISTINCT ?animal ?taxon WHERE {
  ?animal rdf:type ?taxon .
  ?taxon rdf:type ex:Taxon .
}
```

Schematic rule (actual variable names may differ):

```prolog
query_result(Animal,Taxon) :- classInstF(Animal,Taxon), classInstF(Taxon,taxon).
```

The shared variable denotes a class in one triple and an individual in another, expressing a metaquery. The example ontology declares `Lion` in both categories.

## Namespaces and restrictions

The translator adds missing `rdf`, `rdfs`, `owl` prefixes and the legacy convenience defaults `wd` (`http://www.wikidata.org/entity/`), `wdt` (`http://www.wikidata.org/prop/direct/`), `ex` (`http://example.org/taxonomy/`). Declare all prefixes explicitly, on separate lines, to avoid reliance on benchmark-specific defaults.

Unsupported: ASK, CONSTRUCT, DESCRIBE, OPTIONAL, FILTER, BIND, MINUS, subqueries, GRAPH, SERVICE, VALUES, aggregations, GROUP BY, HAVING, ORDER BY, LIMIT, OFFSET, FROM/FROM NAMED, nontrivial property paths, literals and blank nodes. Project plain variables, not computed expressions. Unknown reserved RDF/RDFS/OWL predicates or types are rejected. A UNION with branch-specific unbound projected variables is rejected. Most unsupported patterns raise exceptions; some messages remain in Italian.
