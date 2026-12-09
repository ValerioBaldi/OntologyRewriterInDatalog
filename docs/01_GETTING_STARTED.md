# 01 — Getting started

[Documentation index](INDEX.md)

## Installation

Install JDK 21 and Maven. Check `java -version` and `mvn -version`; the latter should report a Java installation compatible with release 21. The POM defines OWL API 5.5.1, Apache Jena 5.1.0, SLF4J Simple 2.0.9 and Exec Maven Plugin 3.1.0. No Maven Wrapper is supplied. Internet access or a populated local Maven cache is required to resolve dependencies.

## Input preparation

Run from the directory containing `pom.xml`. The program uses fixed, relative directories. Put one OWL ontology in `ontology/` and at least one SPARQL SELECT query in `queries/`. Files are recognized by `.owl` and `.sparql` extensions (case-insensitive). File names are otherwise arbitrary. Only the first ontology in sorted order is selected; all queries are processed. Subdirectories are not scanned. Command-line arguments are not used to configure these paths.

Use a new empty input directory or remove/move previous inputs before copying examples. Back up any existing output you want to retain.

### Linux, macOS or WSL

```sh
mkdir -p ontology queries
cp examples/ontology/example.owl ontology/
cp examples/queries/*.sparql queries/
mvn clean compile
mvn exec:java
```

### Windows PowerShell

```powershell
New-Item -ItemType Directory -Force ontology,queries | Out-Null
Copy-Item examples/ontology/example.owl ontology/
Copy-Item examples/queries/*.sparql queries/
mvn clean compile
mvn exec:java
```

The application prints the selected input names, timing summaries and generated paths. Check the `output/` directory. Successful translation produces Datalog source files, not query answers. The main method catches exceptions and prints a stack trace without explicitly setting a nonzero process exit code; inspect the log and output freshness rather than relying solely on Maven's status.

## Next steps

Read [execution](06_DATALOG_EXECUTION.md) to run generated programs using separately installed engines. See [example descriptions](../examples/README.md) for intended answers. No engine execution is necessary for the Java translation step.
