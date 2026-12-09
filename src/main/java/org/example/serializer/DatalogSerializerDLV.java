// Datalog serializer for DLV-2 syntax

package org.example.serializer;

import java.io.FileWriter;
import java.io.IOException;

import org.example.model.*;

public class DatalogSerializerDLV {

    public static void printProgram(Program program) {

        System.out.println("=== FACTS ===");

        for (Atom atom : program.getFacts()) {
            System.out.println(atomToString(atom) + ".");
        }

        System.out.println("\n=== RULES ===");

        for (Rule rule : program.getRules()) {
            System.out.println(ruleToString(rule));
        }
    }

    public static void writeProgramToFile(
            Program program,
            String fileName) throws IOException {

        try (FileWriter writer = new FileWriter(fileName)) {

            for (Atom atom : program.getFacts()) {
                writer.write(atomToString(atom) + ".\n");
            }

            writer.write("\n");

            for (Rule rule : program.getRules()) {
                writer.write(ruleToString(rule) + "\n");
            }
        }
    }

    public static void writeProgramWithoutConstraints(
            Program program,
            String fileName) throws IOException {

        try (FileWriter writer = new FileWriter(fileName)) {

            for (Atom atom : program.getFacts()) {
                writer.write(atomToString(atom) + ".\n");
            }

            writer.write("\n");

            for (Rule rule : program.getRules()) {

                // Skip Integrity constraints
                if (rule.getHead() == null) {
                    continue;
                }

                writer.write(ruleToString(rule) + "\n");
            }
        }
    }

    public static void writeQueryProgramToFile(
            Program program,
            String fileName) throws IOException {

        try (FileWriter writer = new FileWriter(fileName)) {

            for (Atom atom : program.getFacts()) {
                writer.write(atomToString(atom) + ".\n");
            }

            writer.write("\n");

            Atom queryHead = null;

            for (Rule rule : program.getRules()) {

                writer.write(ruleToString(rule) + "\n");

                if (rule.getHead() != null
                        && "query_result".equals(rule.getHead().getPredicate())) {

                    queryHead = rule.getHead();
                }
            }

            if (queryHead == null) {
                throw new IllegalArgumentException(
                        "Nessuna regola query_result trovata nel programma della query."
                );
            }

            writer.write("\n");
            writer.write(atomToString(queryHead) + "?\n");
        }
    }

    private static String atomToString(Atom atom) {

        return atom.getPredicate()
                + "("
                + String.join(", ", atom.getTerms())
                + ")";
    }

    private static String ruleToString(Rule rule) {

        if (rule == null) {
            throw new IllegalArgumentException("Cannot serialize a null rule");
        }

        StringBuilder sb = new StringBuilder();

        // A null head represents an integrity constraint.
        if (rule.getHead() != null) {
            sb.append(atomToString(rule.getHead()));
            sb.append(" :- ");
        } else {
            sb.append(":- ");
        }

        if (rule.getBody() == null || rule.getBody().isEmpty()) {
            throw new IllegalArgumentException(
                    "Rule has an empty or null body: " + rule
            );
        }

        for (int i = 0; i < rule.getBody().size(); i++) {

            Atom bodyAtom = rule.getBody().get(i);

            if (bodyAtom == null) {
                throw new IllegalArgumentException(
                        "Null atom found in rule body at position " + i
                );
            }

            sb.append(atomToString(bodyAtom));

            if (i < rule.getBody().size() - 1) {
                sb.append(", ");
            }
        }

        sb.append(".");

        return sb.toString();
    }

    public String normalize(String name) {

        return name
                .replace("-", "_")
                .replace(" ", "_")
                .toLowerCase();
    }
}