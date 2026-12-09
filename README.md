# OWL-to-Datalog Rewriter

A Java/Maven research prototype for rewriting OWL 2 QL ontologies (within the implemented fragment) and SPARQL metaqueries into Datalog programs, targeting the Metamodeling Semantics Entailment Regime (MSER).

The project separates ontology encoding, query translation and engine-specific serialization. The generated programs can be evaluated externally using I-DLV/DLV or Soufflé. It does not execute a Datalog engine itself and is not a general-purpose OWL reasoner or SPARQL endpoint.

## Features

- OWL ontology parsing with OWL API and SPARQL parsing with Apache Jena.
- Datalog encoding of selected class and object-property axioms, signature predicates, witnesses, disjointness and inequality, and inference rules.
- Translation of positive SELECT queries, including joins, safe UNION alternatives and metaqueries.
- DLV and Soufflé serializers for materialization, query answering and Magic Sets workflows.
- Shared IRI-to-symbol mapping and CSV measurements of translation and serialization times.

## Requirements

Java Development Kit 21 and Apache Maven. For external evaluation, install I-DLV and/or Soufflé separately. Maven resolves the Java dependencies; the Datalog engines are not bundled.

## Quick start

From the repository root, place one `.owl` file in `ontology/` and at least one `.sparql` file in `queries/`. Alternatively, copy the included example (POSIX shell):

```sh
mkdir -p ontology queries
cp examples/ontology/example.owl ontology/
cp examples/queries/*.sparql queries/
mvn clean compile
mvn exec:java
```

Run from the root directory. The translator chooses the first `.owl` file in sorted path order and processes all `.sparql` files in sorted order. The `output/` directory is created automatically. For PowerShell, external evaluation and example details, see [Getting started](docs/01_GETTING_STARTED.md).

## Generated files

| File in `output/` | Purpose |
| --- | --- |
| `output.dl` | DLV ontology program with integrity constraints |
| `output_MagicSets.dl` | DLV ontology program without integrity constraints |
| `output_souffle.dl` | Soufflé materialization program |
| `output_souffle_benchmark.dl` | Soufflé relation cardinalities |
| `output_souffle_base.dl` | Soufflé base program without output directives |
| `<query>_dlv.dl` | DLV query rules and query literal |
| `<query>_souffle.dl` | Soufflé query over materialized relations |
| `<query>_souffle_magic.dl` | Soufflé query including the base program and Magic Sets pragma |
| `iri-mapping.properties` | Original IRIs mapped to Datalog symbols |
| `translation_times.csv`, `query_translation_times.csv` | Translation measurements in milliseconds |

## Documentation

Read the [documentation index](docs/INDEX.md) for architecture, axiom and query coverage, external engine workflows, experiments, limitations and the SHA-256 inventory.

## Scope and reproducibility

This is research code. Use consistent ontologies restricted to the documented fragment; unsupported ontology constructs may be ignored or fail rather than being rejected uniformly. The implementation uses set-valued query results, not full SPARQL bag semantics. Internal symbol collisions, explicit OWL built-ins and certain top-role queries require particular care. See [Limitations](docs/09_LIMITATIONS_AND_TROUBLESHOOTING.md) before applying it to new ontologies. No automated test suite is included in this source snapshot. The examples describe expected logical answers, not measured executions.

## Research and citation

The implementation concerns MSER query answering by Datalog rewriting. See [Research context and references](docs/08_RESEARCH_CONTEXT_AND_REFERENCES.md) for background and upstream documentation. Cite the associated thesis/publication using its verified bibliographic details when available.
