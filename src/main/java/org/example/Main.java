package org.example;

import org.example.model.Program;
import org.example.serializer.DatalogSerializerDLV;
import org.example.serializer.DatalogSerializerSouffle;
import org.example.Translator.IriMapper;
import org.example.Translator.OntologyTranslator;
import org.example.Translator.QueryTranslator;

import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public class Main {

    public static void main(String[] args) {

        try {

            // =========================================================
            // PATHS
            // =========================================================

            String ontologyDirectory = "ontology";
            String queryDirectory = "queries";
            String outputDirectory = "output";

            Files.createDirectories(Paths.get(outputDirectory));

            String mappingPath =
                    outputDirectory + "/iri-mapping.properties";

            // -------------------------
            // DLV
            // -------------------------

            String dlvProgramPath =
                    outputDirectory + "/output.dl";

            String dlvMagicSetsProgramPath =
                    outputDirectory + "/output_MagicSets.dl";

            // -------------------------
            // SOUFFLE
            // -------------------------

            String souffleProgramPath =
                    outputDirectory + "/output_souffle.dl";

            String souffleBenchmarkProgramPath =
                    outputDirectory + "/output_souffle_benchmark.dl";

            /*
             * .output/.printsize included by query Soufflé.
             */
            String souffleBaseProgramPath =
                    outputDirectory + "/output_souffle_base.dl";

            // -------------------------
            // CSV
            // -------------------------

            String translationCsvPath =
                    outputDirectory + "/translation_times.csv";

            String queryCsvPath =
                    outputDirectory + "/query_translation_times.csv";


            // =========================================================
            // FIND ONTOLOGY
            // =========================================================

            Path ontologyFile;

            try (Stream<Path> files =
                         Files.list(Paths.get(ontologyDirectory))) {

                ontologyFile = files
                        .filter(Files::isRegularFile)
                        .filter(path ->
                                path.toString()
                                        .toLowerCase(Locale.ROOT)
                                        .endsWith(".owl")
                        )
                        .sorted()
                        .findFirst()
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "No .owl file found in directory: "
                                                + ontologyDirectory
                                )
                        );
            }

            String ontologyPath =
                    ontologyFile.toString();

            String ontologyFileName =
                    ontologyFile.getFileName().toString();


            // =========================================================
            // FIND QUERIES
            // =========================================================

            List<Path> queryFiles;

            try (Stream<Path> files =
                         Files.list(Paths.get(queryDirectory))) {

                queryFiles = files
                        .filter(Files::isRegularFile)
                        .filter(path ->
                                path.toString()
                                        .toLowerCase(Locale.ROOT)
                                        .endsWith(".sparql")
                        )
                        .sorted()
                        .toList();
            }

            if (queryFiles.isEmpty()) {
                throw new IllegalStateException(
                        "No .sparql files found in directory: "
                                + queryDirectory
                );
            }


            // =========================================================
            // INPUT SUMMARY
            // =========================================================

            System.out.println();
            System.out.println(
                    "Ontology selected: " + ontologyFileName
            );

            System.out.println(
                    "Queries found: " + queryFiles.size()
            );

            for (Path queryFile : queryFiles) {
                System.out.println(
                        " - " + queryFile.getFileName()
                );
            }


            // =========================================================
            // TOTAL PIPELINE START
            // =========================================================

            /*
                * Total execution time is measured after input file discovery.
                * Therefore, it does not include directory scanning.
             */
            long totalStart =
                    System.nanoTime();


            // =========================================================
            // 1. OWL PARSING
            // =========================================================

            /*
              * The creation of the OWLOntologyManager is excluded
              * from parsingTime, so that it primarily measures
              * the loading and parsing of the OWL file.
             */
            OWLOntologyManager manager =
                    OWLManager.createOWLOntologyManager();

            long parsingStart =
                    System.nanoTime();

            OWLOntology ontology =
                    manager.loadOntologyFromOntologyDocument(
                            new File(ontologyPath)
                    );

            long parsingEnd =
                    System.nanoTime();

            double parsingTime =
                    toMilliseconds(
                            parsingEnd - parsingStart
                    );


            // =========================================================
            // 2. OWL -> ABSTRACT DATALOG PROGRAM
            // =========================================================

            /*
              * The same IriMapper instance is shared with the
              * QueryTranslator, avoiding repeated loading and saving
              * of the mapping during query translation.
             */
            IriMapper iriMapper =
                    new IriMapper();

            OntologyTranslator ontologyTranslator =
                    new OntologyTranslator(iriMapper);

            long translationStart =
                    System.nanoTime();

            Program program =
                    ontologyTranslator.translate(ontology);

            long translationEnd =
                    System.nanoTime();

            double translationTime =
                    toMilliseconds(
                            translationEnd - translationStart
                    );


            // =========================================================
            // 3. DLV SERIALIZATION
            // =========================================================

            long dlvSerializationStart =
                    System.nanoTime();

            DatalogSerializerDLV.writeProgramToFile(
                    program,
                    dlvProgramPath
            );

            long dlvSerializationEnd =
                    System.nanoTime();

            double dlvSerializationTime =
                    toMilliseconds(
                            dlvSerializationEnd
                                    - dlvSerializationStart
                    );


            // =========================================================
            // 4. DLV MAGIC SETS SERIALIZATION
            // =========================================================

            long dlvMagicSetsSerializationStart =
                    System.nanoTime();

            DatalogSerializerDLV.writeProgramWithoutConstraints(
                    program,
                    dlvMagicSetsProgramPath
            );

            long dlvMagicSetsSerializationEnd =
                    System.nanoTime();

            double dlvMagicSetsSerializationTime =
                    toMilliseconds(
                            dlvMagicSetsSerializationEnd
                                    - dlvMagicSetsSerializationStart
                    );


            // =========================================================
            // 5. SOUFFLE MATERIALIZATION PROGRAM
            // =========================================================

            long souffleSerializationStart =
                    System.nanoTime();

            DatalogSerializerSouffle.writeProgramToFile(
                    program,
                    souffleProgramPath,
                    DatalogSerializerSouffle.OutputMode.MATERIALIZE
            );

            long souffleSerializationEnd =
                    System.nanoTime();

            double souffleSerializationTime =
                    toMilliseconds(
                            souffleSerializationEnd
                                    - souffleSerializationStart
                    );


            // =========================================================
            // 6. SOUFFLE BENCHMARK PROGRAM
            // =========================================================

            long souffleBenchmarkSerializationStart =
                    System.nanoTime();

            DatalogSerializerSouffle.writeProgramToFile(
                    program,
                    souffleBenchmarkProgramPath,
                    DatalogSerializerSouffle.OutputMode.BENCHMARK
            );

            long souffleBenchmarkSerializationEnd =
                    System.nanoTime();

            double souffleBenchmarkSerializationTime =
                    toMilliseconds(
                            souffleBenchmarkSerializationEnd
                                    - souffleBenchmarkSerializationStart
                    );


            // =========================================================
            // 7. SOUFFLE BASE PROGRAM FOR QUERIES
            // =========================================================

            long souffleBaseSerializationStart =
                    System.nanoTime();

            DatalogSerializerSouffle.writeBaseProgramForQuery(
                    program,
                    souffleBaseProgramPath
            );

            long souffleBaseSerializationEnd =
                    System.nanoTime();

            double souffleBaseSerializationTime =
                    toMilliseconds(
                            souffleBaseSerializationEnd
                                    - souffleBaseSerializationStart
                    );


            // =========================================================
            // 8. TRANSLATE ALL QUERIES
            // =========================================================

            for (Path queryFile : queryFiles) {

                String queryFileName =
                        queryFile.getFileName().toString();

                String queryName =
                        removeExtension(queryFileName);

                System.out.println();
                System.out.println(
                        "--------------------------------------------"
                );
                System.out.println(
                        "Translating query: " + queryFileName
                );
                System.out.println(
                        "--------------------------------------------"
                );


                // -----------------------------------------------------
                // READ SPARQL QUERY
                // -----------------------------------------------------

                String queryString =
                        Files.readString(
                                queryFile,
                                StandardCharsets.UTF_8
                        );


                // -----------------------------------------------------
                // SPARQL -> ABSTRACT DATALOG QUERY
                // -----------------------------------------------------

                Program queryProgram =
                        new Program();

                /*
                  Translate the query using the shared IRI mapper.
                 */
                QueryTranslator queryTranslator =
                        new QueryTranslator(iriMapper);

                long queryTranslationStart =
                        System.nanoTime();

                queryTranslator.translate(
                        queryString,
                        queryProgram
                );

                long queryTranslationEnd =
                        System.nanoTime();

                double queryTranslationTime =
                        toMilliseconds(
                                queryTranslationEnd
                                        - queryTranslationStart
                        );


                // -----------------------------------------------------
                // OUTPUT PATHS
                // -----------------------------------------------------

                String dlvQueryPath =
                        outputDirectory
                                + "/"
                                + queryName
                                + "_dlv.dl";

                String souffleQueryPath =
                        outputDirectory
                                + "/"
                                + queryName
                                + "_souffle.dl";


                String souffleMagicQueryPath =
                        outputDirectory
                                + "/"
                                + queryName
                                + "_souffle_magic.dl";
                // -----------------------------------------------------
                // DLV QUERY SERIALIZATION
                // -----------------------------------------------------

                long dlvQuerySerializationStart =
                        System.nanoTime();

                DatalogSerializerDLV.writeQueryProgramToFile(
                        queryProgram,
                        dlvQueryPath
                );

                long dlvQuerySerializationEnd =
                        System.nanoTime();

                double dlvQuerySerializationTime =
                        toMilliseconds(
                                dlvQuerySerializationEnd
                                        - dlvQuerySerializationStart
                        );


                // -----------------------------------------------------
                // SOUFFLE QUERY SERIALIZATION
                // -----------------------------------------------------

                long souffleQuerySerializationStart =
                        System.nanoTime();

                /*
                 * Generate a Souffle query program for direct evaluation
                 * using Magic Sets, including the base ontology program.
                 */
                DatalogSerializerSouffle.writeQueryProgramToFile(
                        queryProgram,
                        program,
                        souffleQueryPath
                );

                long souffleQuerySerializationEnd =
                        System.nanoTime();

                double souffleQuerySerializationTime =
                        toMilliseconds(
                                souffleQuerySerializationEnd
                                        - souffleQuerySerializationStart
                        );


                // -----------------------------------------------------
                // SOUFFLE MAGIC SETS QUERY SERIALIZATION
                // -----------------------------------------------------

                long souffleMagicQuerySerializationStart =
                        System.nanoTime();

                DatalogSerializerSouffle.writeMagicQueryProgramToFile(
                        queryProgram,
                        souffleMagicQueryPath
                );

                long souffleMagicQuerySerializationEnd =
                        System.nanoTime();

                double souffleMagicQuerySerializationTime =
                        toMilliseconds(
                                souffleMagicQuerySerializationEnd
                                        - souffleMagicQuerySerializationStart
                        );
                
                // -----------------------------------------------------
                // QUERY CSV
                // -----------------------------------------------------

                appendQueryTimesToCsv(
                        queryCsvPath,
                        ontologyFileName,
                        queryFileName,
                        queryTranslationTime,
                        dlvQuerySerializationTime,
                        souffleQuerySerializationTime
                );


                // -----------------------------------------------------
                // TERMINAL
                // -----------------------------------------------------

                System.out.printf(
                        Locale.US,
                        "Query translation:           %.3f ms%n",
                        queryTranslationTime
                );

                System.out.printf(
                        Locale.US,
                        "DLV serialization:           %.3f ms%n",
                        dlvQuerySerializationTime
                );

                System.out.printf(
                        Locale.US,
                        "Souffle serialization:       %.3f ms%n",
                        souffleQuerySerializationTime
                );

                System.out.println(
                        "DLV output:     "
                                + dlvQueryPath
                );

                System.out.println(
                        "Souffle output: "
                                + souffleQueryPath
                );

                System.out.println(
                        "Souffle Magic Sets output: "
                                + souffleMagicQueryPath
                );
            }


            // =========================================================
            // 9. SAVE IRI MAPPING
            // =========================================================

            /*
                * The IRI mapping is saved after translating all queries.
                *
                * This ensures that if a query contains an IRI not previously
                * encountered in the ontology and IriMapper assigns a symbol
                * to it, the corresponding mapping is also persisted.
                *
                * The mapping saving time is excluded from translationTime.
             */
            long mappingStart =
                    System.nanoTime();

            iriMapper.save(mappingPath);

            long mappingEnd =
                    System.nanoTime();

            double mappingSaveTime =
                    toMilliseconds(
                            mappingEnd - mappingStart
                    );


            // =========================================================
            // TOTAL
            // =========================================================

            long totalEnd =
                    System.nanoTime();

            double totalTime =
                    toMilliseconds(
                            totalEnd - totalStart
                    );

            double coreTranslationTime =
                    parsingTime
                            + translationTime;


            // =========================================================
            // TRANSLATION CSV
            // =========================================================

            /*
                 * This CSV contains only timing measurements related
                 * to the ontology and the overall translation pipeline.
                 *
                 * Individual query translation times are stored in
                 * query_translation_times.csv.
             */
            appendTranslationTimesToCsv(
                    translationCsvPath,
                    ontologyFileName,
                    queryFiles.size(),
                    parsingTime,
                    translationTime,
                    mappingSaveTime,
                    dlvSerializationTime,
                    dlvMagicSetsSerializationTime,
                    souffleSerializationTime,
                    souffleBenchmarkSerializationTime,
                    souffleBaseSerializationTime,
                    coreTranslationTime,
                    totalTime
            );


            // =========================================================
            // FINAL TERMINAL OUTPUT
            // =========================================================

            System.out.println();
            System.out.println(
                    "=============================================="
            );
            System.out.println(
                    "OWL -> Datalog translation completed"
            );
            System.out.println(
                    "=============================================="
            );

            System.out.println(
                    "Ontology:                       "
                            + ontologyFileName
            );

            System.out.println(
                    "Queries translated:             "
                            + queryFiles.size()
            );

            System.out.printf(
                    Locale.US,
                    "OWL parsing:                    %.3f ms%n",
                    parsingTime
            );

            System.out.printf(
                    Locale.US,
                    "OWL -> Datalog translation:     %.3f ms%n",
                    translationTime
            );

            System.out.printf(
                    Locale.US,
                    "IRI mapping save:               %.3f ms%n",
                    mappingSaveTime
            );

            System.out.printf(
                    Locale.US,
                    "DLV serialization:              %.3f ms%n",
                    dlvSerializationTime
            );

            System.out.printf(
                    Locale.US,
                    "DLV Magic Sets serialization:   %.3f ms%n",
                    dlvMagicSetsSerializationTime
            );

            System.out.printf(
                    Locale.US,
                    "Souffle serialization:          %.3f ms%n",
                    souffleSerializationTime
            );

            System.out.printf(
                    Locale.US,
                    "Souffle benchmark serialization:%.3f ms%n",
                    souffleBenchmarkSerializationTime
            );

            System.out.printf(
                    Locale.US,
                    "Souffle base serialization:     %.3f ms%n",
                    souffleBaseSerializationTime
            );

            System.out.printf(
                    Locale.US,
                    "Core translation time:          %.3f ms%n",
                    coreTranslationTime
            );

            System.out.printf(
                    Locale.US,
                    "Total execution time:           %.3f ms%n",
                    totalTime
            );

            System.out.println();
            System.out.println("Generated files:");

            System.out.println(
                    "DLV program:              "
                            + dlvProgramPath
            );

            System.out.println(
                    "DLV Magic Sets:           "
                            + dlvMagicSetsProgramPath
            );

            System.out.println(
                    "Souffle program:          "
                            + souffleProgramPath
            );

            System.out.println(
                    "Souffle benchmark:        "
                            + souffleBenchmarkProgramPath
            );

            System.out.println(
                    "Souffle base program:     "
                            + souffleBaseProgramPath
            );

            System.out.println(
                    "Translation timing CSV:   "
                            + translationCsvPath
            );

            System.out.println(
                    "Query timing CSV:         "
                            + queryCsvPath
            );


        } catch (Exception e) {

            System.err.println(
                    "Error during translation:"
            );

            e.printStackTrace();
        }
    }


    // =============================================================
    // HELPERS
    // =============================================================

    private static double toMilliseconds(
            long nanoseconds) {

        return nanoseconds / 1_000_000.0;
    }


    private static String removeExtension(
            String fileName) {

        int dotIndex =
                fileName.lastIndexOf('.');

        if (dotIndex > 0) {
            return fileName.substring(
                    0,
                    dotIndex
            );
        }

        return fileName;
    }


    // =============================================================
    // TRANSLATION CSV
    // =============================================================

    private static void appendTranslationTimesToCsv(
            String csvPath,
            String ontologyFileName,
            int queryCount,
            double parsingTime,
            double translationTime,
            double mappingSaveTime,
            double dlvSerializationTime,
            double dlvMagicSetsSerializationTime,
            double souffleSerializationTime,
            double souffleBenchmarkSerializationTime,
            double souffleBaseSerializationTime,
            double coreTranslationTime,
            double totalTime
    ) throws IOException {

        Path path =
                Paths.get(csvPath);

        boolean fileExists =
                Files.exists(path);

        if (!fileExists) {

            String header =
                    "timestamp,"
                            + "ontology,"
                            + "query_count,"
                            + "parsing_ms,"
                            + "translation_ms,"
                            + "mapping_save_ms,"
                            + "dlv_serialization_ms,"
                            + "dlv_magicsets_serialization_ms,"
                            + "souffle_serialization_ms,"
                            + "souffle_benchmark_serialization_ms,"
                            + "souffle_base_serialization_ms,"
                            + "core_translation_ms,"
                            + "total_ms"
                            + System.lineSeparator();

            Files.writeString(
                    path,
                    header,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE
            );
        }

        String timestamp =
                currentTimestamp();

        String row =
                String.format(
                        Locale.US,

                        "%s,%s,%d,"
                                + "%.6f,%.6f,%.6f,"
                                + "%.6f,%.6f,"
                                + "%.6f,%.6f,%.6f,"
                                + "%.6f,%.6f%n",

                        timestamp,
                        csvEscape(ontologyFileName),
                        queryCount,

                        parsingTime,
                        translationTime,
                        mappingSaveTime,

                        dlvSerializationTime,
                        dlvMagicSetsSerializationTime,

                        souffleSerializationTime,
                        souffleBenchmarkSerializationTime,
                        souffleBaseSerializationTime,

                        coreTranslationTime,
                        totalTime
                );

        Files.writeString(
                path,
                row,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }


    // =============================================================
    // QUERY CSV
    // =============================================================

    private static void appendQueryTimesToCsv(
            String csvPath,
            String ontologyFileName,
            String queryFileName,
            double queryTranslationTime,
            double dlvSerializationTime,
            double souffleSerializationTime
    ) throws IOException {

        Path path =
                Paths.get(csvPath);

        boolean fileExists =
                Files.exists(path);

        if (!fileExists) {

            String header =
                    "timestamp,"
                            + "ontology,"
                            + "query,"
                            + "query_translation_ms,"
                            + "dlv_query_serialization_ms,"
                            + "souffle_query_serialization_ms"
                            + System.lineSeparator();

            Files.writeString(
                    path,
                    header,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE
            );
        }

        String timestamp =
                currentTimestamp();

        String row =
                String.format(
                        Locale.US,

                        "%s,%s,%s,"
                                + "%.6f,%.6f,%.6f%n",

                        timestamp,
                        csvEscape(ontologyFileName),
                        csvEscape(queryFileName),

                        queryTranslationTime,
                        dlvSerializationTime,
                        souffleSerializationTime
                );

        Files.writeString(
                path,
                row,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }


    // =============================================================
    // CSV HELPERS
    // =============================================================

    private static String currentTimestamp() {

        return LocalDateTime.now().format(
                DateTimeFormatter.ofPattern(
                        "yyyy-MM-dd HH:mm:ss"
                )
        );
    }


    private static String csvEscape(
            String value) {

        if (value == null) {
            return "";
        }

        boolean needsQuotes =
                value.contains(",")
                        || value.contains("\"")
                        || value.contains("\n")
                        || value.contains("\r");

        String escaped =
                value.replace(
                        "\"",
                        "\"\""
                );

        if (needsQuotes) {
            return "\"" + escaped + "\"";
        }

        return escaped;
    }
}
