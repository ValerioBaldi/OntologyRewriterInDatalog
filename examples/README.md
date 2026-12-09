# Minimal example

This synthetic, self-contained ontology contains three named classes (`Mammal`, `Lion`, `Taxon`), two named individuals (`Lion`, `Simba`) and three logical axioms: `Lion` is a subclass of `Mammal`, `Simba` is an instance of `Lion`, and `Lion` (as an individual) is an instance of `Taxon`. Class/individual punning makes the join in the metaquery meaningful. There are no external data dependencies.

Copy the ontology and all three queries into the local input directories as described in [Getting started](../docs/01_GETTING_STARTED.md).

| Query | Intended result (local symbols; not measured) |
| --- | --- |
| `q01_inference.sparql` | `simba` (inferred mammal membership) |
| `q02_metaquery.sparql` | `(simba, lion)` (class/individual join) |
| `q03_union.sparql` | `simba` once (set-valued UNION) |

The corresponding full IRIs use `https://example.org/rewriter#`. Consult the run's mapping file to decode answers. These are expected logical results to check, not an execution log or proof of engine agreement. The example is not part of the original benchmark and is not a substitute for regression tests.
