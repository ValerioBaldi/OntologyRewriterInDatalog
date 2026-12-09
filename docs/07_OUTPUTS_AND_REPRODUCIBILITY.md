# 07 — Outputs and reproducibility

[Documentation index](INDEX.md)

See the complete file list in the [README](../README.md#generated-files). The query name is the input filename without its last extension. Soufflé represents all ontology arguments as `symbol`; DLV uses unquoted normalized constants and variable names beginning with uppercase letters. Every query uses `query_result` with arity determined by the projected variables.

## Serialization variants

- DLV full program preserves headless integrity constraints. The `output_MagicSets.dl` variant removes them.
- Soufflé converts a headless constraint to `inconsistent() :- body.`. Materialization exports ordinary relations and prints inconsistency cardinality. Benchmark mode prints cardinalities, not ordinary relation files. Base mode emits declarations, facts and rules only.
- Soufflé materialized query files load the complete relation set via `.input`; Magic Sets query files instead include the base program. Both emit `query_result`.

`iri-mapping.properties` stores IRI keys and Datalog symbol values in Java Properties format (escaped characters may appear). Use a Properties parser when decoding, not a naive split on every equals sign. Mapping is shared within a run and saved after all queries. The main pipeline starts fresh on each run; mapping timestamps and allocation order may differ between runs. Keep mapping, generated ontology and query programs from the same run.

## Translation measurements

All numeric timings are wall-clock intervals from `System.nanoTime()`, converted to milliseconds. CSV uses comma separators, a dot decimal separator and local timestamp strings (`yyyy-MM-dd HH:mm:ss`). The Java pipeline does not measure external Datalog evaluation, materialization duration, memory or actual Magic Sets effectiveness.

### `translation_times.csv`

| Column | Meaning |
| --- | --- |
| `timestamp`, `ontology`, `query_count` | Run time, ontology basename and number of input query files |
| `parsing_ms` | OWL document loading; excludes manager creation |
| `translation_ms` | Ontology-to-abstract-Datalog translation |
| `mapping_save_ms` | Mapping persistence |
| `dlv_serialization_ms`, `dlv_magicsets_serialization_ms` | Full and constraint-free ontology serialization |
| `souffle_serialization_ms`, `souffle_benchmark_serialization_ms`, `souffle_base_serialization_ms` | Three Soufflé ontology serialization variants |
| `core_translation_ms` | `parsing_ms + translation_ms` |
| `total_ms` | Overall pipeline after input discovery, through mapping save; includes query processing and query CSV writing, excludes final translation CSV writing and summary |

### `query_translation_times.csv`

`timestamp`, `ontology`, `query`, `query_translation_ms`, `dlv_query_serialization_ms`, `souffle_query_serialization_ms`. The Soufflé Magic Sets query serialization interval is calculated in Java but not exported as a separate field. Query file reading is excluded from query translation time.

## Repeated runs

Datalog files and the mapping are overwritten when names coincide, while timing CSV rows are appended (headers written when a file does not exist). Old query files are not automatically removed if inputs change. Archive or clear generated files between independent experiments. Use fresh directories for each materialization and answer run.

Record the source revision, SHA-256 of inputs, engine/JDK/Maven versions, flags, machine and memory settings, thread count, number of repetitions and whether I/O is included. Compare answers as unordered sets of tuples; preserve the SELECT column order and decode using the matching mapping. Compare equal consistency policies. No benchmark inputs or measured results are distributed here; the small example is a smoke-test fixture, not a performance benchmark.
