# 09 — Limitations and troubleshooting

[Documentation index](INDEX.md)

## Scope and known issues from static source inspection

| Area | Limitation / recommended precaution |
| --- | --- |
| OWL coverage | No complete input validation; unsupported axioms may be skipped or raise exceptions. Restrict inputs to the documented forms. |
| Imports | Import closure is not explicitly included in encoding loops. Use self-contained input or verify imported axioms separately. |
| Symbol collisions | `IriMapper` ensures uniqueness among mapped IRIs, but does not reserve internal constants or generated witness/complement symbols. For instance, an input local name `w_lion` can collide with the witness for `lion`; `not_lion` can collide with its complement. Avoid these names and internal constants, or implement a reserved/disjoint naming scheme before general deployment. |
| Built-ins | Ontology encoding uses the general mapper even for explicit OWL built-in IRIs (e.g. `owl:Thing` may become `thing`), while query and reasoning rules use `topC`, `bottomC`, `topR`, `bottomR`. Explicit built-in axioms require normalization and regression tests. |
| Top role | Explicit `owl:topObjectProperty` queries use individual-signature membership. A variable predicate does not automatically enumerate all top-role pairs. |
| Reflexivity naming | The query translator's header comment mentions `refl`/`irrefl`, but the active query mapping and role inference use `reflexive`/`irreflexive`. Verify built-in role-characteristic handling separately. |
| SPARQL | Positive set-valued fragment only; no full SPARQL semantics. |
| Consistency | DLV constraint-free programs omit checks, Soufflé represents violations via an auxiliary relation. No uniform inconsistency policy or complete consistency validator is supplied. |
| Error handling | Main catches and prints exceptions without explicit nonzero exit; a failed run may leave partial or old files. |
| Testing | No automated tests or executable engine binaries are included. |

The example avoids deliberate symbol collisions and explicit top/bottom axioms. The above limitations are not claims of measured failures for the research benchmark; they follow from the current source behavior and should be covered by tests before expanding the supported scope.

## Common problems

| Symptom | Action |
| --- | --- |
| Maven cannot compile release 21 | Verify `mvn -version` and `JAVA_HOME`; use JDK 21. |
| No `.owl` or `.sparql` file found | Check working directory and required inputs; at least one query is mandatory. |
| Wrong ontology selected | Keep exactly one `.owl` file in `ontology/`. |
| Prefix or syntax error | Declare every namespace explicitly and validate the SPARQL fragment. |
| Unsafe query | Bind all projected variables in every UNION branch; avoid projection expressions. |
| Missing Soufflé `.facts` file | Materialize the matching ontology, copy all `.csv` files to corresponding `.facts` files and pass the correct `-F` directory. |
| Missing base include | Keep the Magic Sets query next to `output_souffle_base.dl` and run from that directory. |
| Empty or unexpected answers | Check ontology axioms, mappings, signatures, consistency, old files, input restrictions and engine diagnostics. |
| Different answers across engines | Compare the same consistent input and mapping, normalized tuple sets and projection order. Confirm that inputs were fully materialized. |

When reporting an issue, include a minimal ontology/query, source revision, tool versions, exact commands, logs and expected vs observed results. Remove private data first.
