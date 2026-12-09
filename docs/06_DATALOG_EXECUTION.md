# 06 — Datalog execution

[Documentation index](INDEX.md)

The Java application writes source programs only. The commands below are POSIX shell examples from the repository root after successful translation, using the supplied `q01_inference.sparql`. Install the engines and check their help/version first. I-DLV options are intended for the research workflow using I-DLV 1.1.7; the Soufflé commands use its conventional CLI (e.g. 2.5). These examples have not been executed against this snapshot.

## I-DLV

### Materialization and query

```sh
idlv --t --no-magic-sets output/output.dl > output/materialized.dl
idlv --query output/materialized.dl output/q01_inference_dlv.dl
```

Check the materialized file and engine diagnostics: it must contain the expected textual ground facts and no unexpected solver output. I-DLV is also a grounder; integrity-constraint handling and consistency must not be inferred simply from a successful grounding. `output.dl` preserves integrity constraints; use appropriate DLV solving/validation for them if necessary.

### Direct evaluation without Magic Sets

```sh
idlv --t --no-magic-sets --filter=query_result/1   output/output_MagicSets.dl output/q01_inference_dlv.dl
```

The filter arity must match the SELECT projection (2 for `q02_metaquery`). The constraint-free ontology program is used here to align with the Magic Sets experiment. Validate consistency separately before comparing results.

### Magic Sets query evaluation

```sh
idlv --query output/output_MagicSets.dl output/q01_inference_dlv.dl
```

This file omits integrity constraints; `--query` requests query answering, with the engine's Magic Sets optimization where applicable. A filename or enabled option does not prove that the engine actually transformed the program. Inspect engine diagnostics when measuring the optimization.

## Soufflé

### Materialize, then query

```sh
mkdir -p output/materialization output/materialized_facts output/answers/q01
souffle -j1 -D output/materialization output/output_souffle.dl
for f in output/materialization/*.csv; do
  [ -f "$f" ] || continue
  cp "$f" "output/materialized_facts/$(basename "$f" .csv).facts"
done
souffle -j1 -F output/materialized_facts -D output/answers/q01   output/q01_inference_souffle.dl
```

Soufflé defaults to tab-separated relation output with `.csv` filenames and reads tab-separated `.facts` files for `.input` directives. The copy step changes filenames, not delimiters. Keep every relation exported by the materialization, including empty files. The query declares and loads all ontology relations except the inconsistency indicator. Its answer file is `output/answers/q01/query_result.csv`. Use a separate answer directory per query.

The materialization prints the cardinality of `inconsistent()`; 0 means no encoded constraint was violated, 1 means at least one was violated. This is not a complete OWL consistency checker. Do not compare answers on inconsistent input.

### Cardinality-only experiment

```sh
souffle -j1 output/output_souffle_benchmark.dl
```

This program prints relation sizes (`.printsize`) rather than exporting all relation data. It cannot replace the materialization files needed for `.input` queries.

### Magic Sets

```sh
cd output
mkdir -p answers/q01_magic
souffle -j1 -D answers/q01_magic q01_inference_souffle_magic.dl
cd ..
```

The generated query contains `#include "output_souffle_base.dl"` and `.pragma "magic-transform" "*"`. The base and query must remain together. It recomputes relevant ontology inference rather than reading a previous materialization. The base has no `.printsize` or `.output` directives, so independently check encoded consistency before this run. The optimization may not change every program.

For fair comparison, keep execution mode (interpreter or compiled `-c`), thread count (`-j1` shown), engine version and output handling consistent. Official documentation: [I-DLV](https://i-dlv.readthedocs.io/en/latest/), [Soufflé execution](https://www.souffle-lang.com/execute), [Soufflé directives](https://www.souffle-lang.com/directives).
