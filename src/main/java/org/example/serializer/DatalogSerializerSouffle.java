package org.example.serializer;

import org.example.model.Atom;
import org.example.model.Program;
import org.example.model.Rule;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Serializes the internal Datalog model using Souffle syntax.
 *
 * All arguments are represented as Souffle symbols because the current
 * OWL-to-Datalog encoding represents ontology entities as symbolic constants.
 */
public final class DatalogSerializerSouffle {

    private static final String INCONSISTENT = "inconsistent";

    public enum OutputMode {
        /** No .output/.printsize directives. Useful as a base program for queries. */
        NONE,

        /** Write the final materialized relations to CSV files. */
        MATERIALIZE,

        /** Compute final relations but print only their cardinalities. */
        BENCHMARK
    }

    private DatalogSerializerSouffle() {
        // Utility class.
    }

    /**
     * Default serialization: generate the final materialized relations as CSV.
     */
    public static void writeProgramToFile(
            Program program,
            String fileName) throws IOException {

        writeProgramToFile(program, fileName, OutputMode.MATERIALIZE);
    }

    /**
     * Writes a Souffle program with the requested output policy.
     */
    public static void writeProgramToFile(
            Program program,
            String fileName,
            OutputMode outputMode) throws IOException {

        validateProgram(program);

        Map<String, Integer> relations = collectRelations(program);

        try (BufferedWriter writer = Files.newBufferedWriter(
                Path.of(fileName), StandardCharsets.UTF_8)) {

            writeDeclarations(writer, relations);
            writer.newLine();

            writeFacts(writer, program);
            writer.newLine();

            writeRules(writer, program);
            writer.newLine();

            writeOutputDirectives(writer, relations, outputMode);
        }
    }

    /**
     * Writes the ontology program without output directives.
     *
     * This is the version that should be included by Souffle query files,
     * otherwise every query execution would also serialize classInstF,
     * roleInstF, subClassF and subRoleF.
     */
    public static void writeBaseProgramForQuery(
            Program program,
            String fileName) throws IOException {

        writeProgramToFile(program, fileName, OutputMode.NONE);
    }

    /**
    * Writes a Souffle query program that evaluates the query over an
     * already materialized ontology.
     *
     * Unlike the previous implementation, this method DOES NOT include
     * output_souffle_base.dl and therefore does not recompute the ontology
     * materialization.
     *
     * Every relation occurring in the ontology program is declared as an
     * input relation. The corresponding files are expected to be available
     * in the directory passed to Souffle through:
     *
     *     souffle -F <materialized-directory> query.dl
     *
     * For example:
     *
     *     .decl classInst(a0:symbol, a1:symbol)
     *     .input classInst
     *
     *     ...
     *
     *     .decl query_result(a0:symbol)
     *     query_result(X) :- ...
     *     .output query_result
     *
     * The synthetic relation "inconsistent" is excluded because it is not
     * persisted as a normal materialized relation.
     */
    public static void writeQueryProgramToFile(
            Program queryProgram,
            Program ontologyProgram,
            String fileName) throws IOException {

        validateQueryProgram(queryProgram);
        validateProgram(ontologyProgram);

        /*
        * Collect all ontology relations together with their arities.
        *
        * These are exactly the relations that were materialized by the
        * MATERIALIZE version of the Souffle program.
        */
        Map<String, Integer> materializedRelations =
                collectRelations(ontologyProgram);

        int queryArity =
                getQueryResultArity(queryProgram);

        try (BufferedWriter writer =
                    Files.newBufferedWriter(
                            Path.of(fileName),
                            StandardCharsets.UTF_8)) {

            // =========================================================
            // MATERIALIZED RELATIONS
            // =========================================================
            //
            // Declare every materialized relation and load it from the
            // corresponding <relation>.facts file.
            //
            // The directory containing those files is supplied at runtime
            // through Souffle's -F option.
            //

            for (Map.Entry<String, Integer> entry
                    : materializedRelations.entrySet()) {

                String relation =
                        entry.getKey();

                int arity =
                        entry.getValue();

                /*
                * inconsistent is an auxiliary relation introduced only
                * to represent DLV integrity constraints in Souffle.
                *
                * It is reported with .printsize during materialization
                * and is not stored as a normal .facts relation.
                */
                if (INCONSISTENT.equals(relation)) {
                    continue;
                }

                /*
                * query_result belongs to the query program and must not
                * be loaded from the ontology materialization.
                */
                if ("query_result".equals(relation)) {
                    continue;
                }

                writer.write(
                        declarationToString(
                                relation,
                                arity
                        )
                );
                writer.newLine();

                writer.write(
                        ".input " + relation
                );
                writer.newLine();

                writer.newLine();
            }


            // =========================================================
            // QUERY RESULT DECLARATION
            // =========================================================

            writer.write(
                    declarationToString(
                            "query_result",
                            queryArity
                    )
            );

            writer.newLine();
            writer.newLine();


            // =========================================================
            // QUERY RULES
            // =========================================================

            for (Rule rule : queryProgram.getRules()) {

                writer.write(
                        ruleToString(rule)
                );

                writer.newLine();
            }


            // =========================================================
            // QUERY OUTPUT
            // =========================================================

            writer.newLine();

            writer.write(
                    ".output query_result"
            );

            writer.newLine();
        }
    }

    /**
     * Writes a Souffle query program for direct evaluation using Magic Sets.
     *
     * Unlike writeQueryProgramToFile(), this method does NOT load already
     * materialized relations through .input directives.
     *
     * Instead, it includes output_souffle_base.dl, i.e. the complete ontology
     * Datalog program without .output directives, and asks Souffle to apply
     * Magic Sets to all eligible relations.
     *
     * The generated file has the form:
     *
     *     #include "output_souffle_base.dl"
     *
     *     .pragma "magic-transform" "*"
     *
     *     .decl query_result(...)
     *
     *     query_result(...) :- ...
     *
     *     .output query_result
     */
    public static void writeMagicQueryProgramToFile(
            Program queryProgram,
            String fileName) throws IOException {

        validateQueryProgram(queryProgram);

        int queryArity =
                getQueryResultArity(queryProgram);

        try (BufferedWriter writer =
                    Files.newBufferedWriter(
                            Path.of(fileName),
                            StandardCharsets.UTF_8)) {

            // =========================================================
            // INCLUDE ONTOLOGY PROGRAM
            // =========================================================

            writer.write(
                    "#include \"output_souffle_base.dl\""
            );

            writer.newLine();
            writer.newLine();


            // =========================================================
            // MAGIC SETS
            // =========================================================

            /*
            * IMPORTANT:
            *
            * Using:
            *
            *     .pragma "magic-transform" "query_result"
            *
            * is not sufficient in our benchmark because query_result
            * normally has only free output variables.
            *
            * Using "*" allows Souffle to propagate bindings appearing
            * inside the query body, e.g.
            *
            *     roleInstF(X, Y, "landPredatorOf")
            *
            * which produces the ffb adornment verified experimentally.
            */
            writer.write(
                    ".pragma \"magic-transform\" \"*\""
            );

            writer.newLine();
            writer.newLine();


            // =========================================================
            // QUERY RESULT DECLARATION
            // =========================================================

            writer.write(
                    declarationToString(
                            "query_result",
                            queryArity
                    )
            );

            writer.newLine();
            writer.newLine();


            // =========================================================
            // QUERY RULES
            // =========================================================

            for (Rule rule : queryProgram.getRules()) {

                writer.write(
                        ruleToString(rule)
                );

                writer.newLine();
            }


            // =========================================================
            // QUERY OUTPUT
            // =========================================================

            writer.newLine();

            writer.write(
                    ".output query_result"
            );

            writer.newLine();
        }
    }

    /**
     * Debug helper: prints the Souffle facts/rules, including the translation
     * of headless constraints into inconsistent().
     */
    public static void printProgram(Program program) {

        validateProgram(program);

        Map<String, Integer> relations = collectRelations(program);

        relations.forEach((predicate, arity) ->
                System.out.println(declarationToString(predicate, arity)));

        System.out.println();

        for (Atom atom : program.getFacts()) {
            System.out.println(factToString(atom));
        }

        System.out.println();

        for (Rule rule : program.getRules()) {
            System.out.println(ruleToString(rule));
        }
    }

    private static void writeDeclarations(
            BufferedWriter writer,
            Map<String, Integer> relations) throws IOException {

        for (Map.Entry<String, Integer> entry : relations.entrySet()) {
            writer.write(declarationToString(entry.getKey(), entry.getValue()));
            writer.newLine();
        }
    }

    private static void writeFacts(
            BufferedWriter writer,
            Program program) throws IOException {

        for (Atom atom : program.getFacts()) {
            writer.write(factToString(atom));
            writer.newLine();
        }
    }

    private static void writeRules(
            BufferedWriter writer,
            Program program) throws IOException {

        for (Rule rule : program.getRules()) {
            writer.write(ruleToString(rule));
            writer.newLine();
        }
    }

    private static void writeOutputDirectives(
            BufferedWriter writer,
            Map<String, Integer> relations,
            OutputMode outputMode) throws IOException {

        if (outputMode == OutputMode.NONE) {
            return;
        }

        /*
        * Materialize every relation occurring in the Datalog program.
        *
        * This makes Souffle materialization comparable with:
        *
        *     idlv --t output.dl
        *
        * which materializes all derived predicates.
        *
        * The synthetic nullary relation "inconsistent" is handled
        * separately because it represents DLV integrity constraints.
        */
        for (String relation : relations.keySet()) {

            if (INCONSISTENT.equals(relation)) {
                continue;
            }

            if (outputMode == OutputMode.MATERIALIZE) {

                writer.write(
                        ".output " + relation
                );

            } else if (outputMode == OutputMode.BENCHMARK) {

                writer.write(
                        ".printsize " + relation
                );
            }

            writer.newLine();
        }

        /*
        * DLV integrity constraints:
        *
        *     :- body.
        *
        * are translated into:
        *
        *     inconsistent() :- body.
        *
        * Cardinality 0 means the ontology is consistent with respect
        * to these constraints; cardinality 1 means that at least one
        * constraint has been violated.
        */
        if (relations.containsKey(INCONSISTENT)) {

            writer.write(
                    ".printsize " + INCONSISTENT
            );

            writer.newLine();
        }
    }

    private static Map<String, Integer> collectRelations(Program program) {

        Map<String, Integer> relations = new LinkedHashMap<>();

        for (Atom fact : program.getFacts()) {
            registerRelation(relations, fact);
        }

        for (Rule rule : program.getRules()) {

            if (rule.getHead() == null) {
                registerRelation(relations, INCONSISTENT, 0);
            } else {
                registerRelation(relations, rule.getHead());
            }

            for (Atom bodyAtom : rule.getBody()) {
                registerRelation(relations, bodyAtom);
            }
        }

        return relations;
    }

    private static void registerRelation(
            Map<String, Integer> relations,
            Atom atom) {

        if (atom == null) {
            throw new IllegalArgumentException("Cannot register a null atom.");
        }

        registerRelation(
                relations,
                atom.getPredicate(),
                atom.getTerms().size()
        );
    }

    private static void registerRelation(
            Map<String, Integer> relations,
            String predicate,
            int arity) {

        Integer previous = relations.putIfAbsent(predicate, arity);

        if (previous != null && previous != arity) {
            throw new IllegalArgumentException(
                    "Predicate '" + predicate + "' is used with different arities: "
                            + previous + " and " + arity
            );
        }
    }

    private static String declarationToString(String predicate, int arity) {

        validatePredicate(predicate);

        if (arity < 0) {
            throw new IllegalArgumentException("Negative arity for " + predicate);
        }

        if (arity == 0) {
            return ".decl " + predicate + "()";
        }

        String attributes = java.util.stream.IntStream
                .rangeClosed(1, arity)
                .mapToObj(i -> "a" + i + ":symbol")
                .collect(Collectors.joining(", "));

        return ".decl " + predicate + "(" + attributes + ")";
    }

    private static String factToString(Atom atom) {

        if (atom == null) {
            throw new IllegalArgumentException("Cannot serialize a null fact.");
        }

        for (String term : atom.getTerms()) {
            if (isVariable(term)) {
                throw new IllegalArgumentException(
                        "A Souffle fact cannot contain variables: "
                                + atom.getPredicate() + atom.getTerms()
                );
            }
        }

        return atomToString(atom) + ".";
    }

    private static String ruleToString(Rule rule) {

        if (rule == null) {
            throw new IllegalArgumentException("Cannot serialize a null rule.");
        }

        if (rule.getBody() == null || rule.getBody().isEmpty()) {
            throw new IllegalArgumentException(
                    "Rule has an empty or null body."
            );
        }

        Atom head = rule.getHead();

        String headString = head == null
                ? INCONSISTENT + "()"
                : atomToString(head);

        String bodyString = rule.getBody().stream()
                .map(atom -> {
                    if (atom == null) {
                        throw new IllegalArgumentException(
                                "Null atom found in rule body."
                        );
                    }
                    return atomToString(atom);
                })
                .collect(Collectors.joining(", "));

        return headString + " :- " + bodyString + ".";
    }

    private static String atomToString(Atom atom) {

        validatePredicate(atom.getPredicate());

        return atom.getPredicate()
                + "("
                + atom.getTerms().stream()
                .map(DatalogSerializerSouffle::termToSouffle)
                .collect(Collectors.joining(", "))
                + ")";
    }

    private static String termToSouffle(String term) {

        if (term == null) {
            throw new IllegalArgumentException("Null Datalog term.");
        }

        if (isVariable(term)) {
            return term;
        }

        return "\"" + escapeSymbol(term) + "\"";
    }

    private static boolean isVariable(String term) {
        return term != null && term.matches("[A-Z][A-Za-z0-9_]*");
    }

    private static String escapeSymbol(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static String escapeIncludePath(String path) {

        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("Base Souffle program path is empty.");
        }

        // Forward slashes work well with the C preprocessor used by Souffle.
        return path.replace("\\", "/").replace("\"", "\\\"");
    }

    private static int getQueryResultArity(Program queryProgram) {

        Integer arity = null;

        for (Rule rule : queryProgram.getRules()) {

            Atom head = rule.getHead();

            if (head == null || !"query_result".equals(head.getPredicate())) {
                throw new IllegalArgumentException(
                        "The Souffle query program must contain only rules "
                                + "with head query_result."
                );
            }

            int currentArity = head.getTerms().size();

            if (arity == null) {
                arity = currentArity;
            } else if (arity != currentArity) {
                throw new IllegalArgumentException(
                        "query_result is used with different arities."
                );
            }
        }

        if (arity == null) {
            throw new IllegalArgumentException(
                    "No query_result rule found in the query program."
            );
        }

        return arity;
    }

    private static void validateQueryProgram(Program queryProgram) {

        if (queryProgram == null) {
            throw new IllegalArgumentException("Query program cannot be null.");
        }

        if (!queryProgram.getFacts().isEmpty()) {
            throw new IllegalArgumentException(
                    "The query program should not contain facts; only query_result rules are expected."
            );
        }

        if (queryProgram.getRules().isEmpty()) {
            throw new IllegalArgumentException("Query program contains no rules.");
        }
    }

    private static void validateProgram(Program program) {

        if (program == null) {
            throw new IllegalArgumentException("Program cannot be null.");
        }

        for (Rule rule : program.getRules()) {
            if (rule == null) {
                throw new IllegalArgumentException("Program contains a null rule.");
            }
            if (rule.getBody() == null || rule.getBody().isEmpty()) {
                throw new IllegalArgumentException("Program contains a rule with an empty body.");
            }
        }
    }

    private static void validatePredicate(String predicate) {

        if (predicate == null || !predicate.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException(
                    "Invalid Souffle relation name: " + predicate
            );
        }
    }
}
