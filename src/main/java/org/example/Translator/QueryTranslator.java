package org.example.Translator;

import org.example.model.Atom;
import org.example.model.Program;
import org.example.model.Rule;

import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.apache.jena.query.Query;
import org.apache.jena.query.QueryFactory;
import org.apache.jena.sparql.core.TriplePath;
import org.apache.jena.sparql.function.library.pi;
import org.apache.jena.sparql.syntax.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Translates the supported SPARQL fragment into Datalog query rules.
 *
 * Supported logical atoms:
 *   - class assertions                 -> classInstF(E,C)
 *   - object-property assertions       -> roleInstF(E1,E2,R)
 *   - rdfs:subClassOf                  -> subClassF(C,D)
 *   - rdfs:subPropertyOf               -> subRoleF(R,S)
 *   - rdfs:domain                      -> domain(C,R)
 *   - rdfs:range                       -> rangeP(C,R)
 *   - owl:inverseOf                    -> inverse(R,S)
 *   - owl:disjointWith                 -> disjC(C,D)
 *   - owl:propertyDisjointWith         -> disjR(R,S)
 *   - owl:differentFrom                -> distinct(E1,E2)
 *   - rdf:type owl:ReflexiveProperty   -> refl(R)
 *   - rdf:type owl:IrreflexiveProperty -> irrefl(R)
 *
 * SELECT, SELECT *, conjunctions and UNION are supported.
 * The translator intentionally rejects SPARQL constructs whose semantics are
 * not represented by the Datalog rewriting used in this project.
 */
public class QueryTranslator {

    /* ----------------------------- Namespaces ----------------------------- */

    private static final String RDF_NS =
            "http://www.w3.org/1999/02/22-rdf-syntax-ns#";

    private static final String RDFS_NS =
            "http://www.w3.org/2000/01/rdf-schema#";

    private static final String OWL_NS =
            "http://www.w3.org/2002/07/owl#";

    private static final String EX_NS =
        "http://example.org/taxonomy/";

    private static final String RDF_TYPE = RDF_NS + "type";
    private static final String RDF_PROPERTY = RDF_NS + "Property";

    private static final String RDFS_CLASS = RDFS_NS + "Class";
    private static final String RDFS_SUBCLASS_OF = RDFS_NS + "subClassOf";
    private static final String RDFS_SUBPROPERTY_OF = RDFS_NS + "subPropertyOf";
    private static final String RDFS_DOMAIN = RDFS_NS + "domain";
    private static final String RDFS_RANGE = RDFS_NS + "range";

    private static final String OWL_CLASS = OWL_NS + "Class";
    private static final String OWL_OBJECT_PROPERTY = OWL_NS + "ObjectProperty";
    private static final String OWL_NAMED_INDIVIDUAL = OWL_NS + "NamedIndividual";
    private static final String OWL_REFLEXIVE_PROPERTY = OWL_NS + "ReflexiveProperty";
    private static final String OWL_IRREFLEXIVE_PROPERTY = OWL_NS + "IrreflexiveProperty";

    private static final String OWL_INVERSE_OF = OWL_NS + "inverseOf";
    private static final String OWL_DISJOINT_WITH = OWL_NS + "disjointWith";
    private static final String OWL_PROPERTY_DISJOINT_WITH = OWL_NS + "propertyDisjointWith";
    private static final String OWL_DIFFERENT_FROM = OWL_NS + "differentFrom";

    private static final String OWL_THING = OWL_NS + "Thing";
    private static final String OWL_NOTHING = OWL_NS + "Nothing";
    private static final String OWL_TOP_OBJECT_PROPERTY = OWL_NS + "topObjectProperty";
    private static final String OWL_BOTTOM_OBJECT_PROPERTY = OWL_NS + "bottomObjectProperty";

    /* -------------------------- Translator state -------------------------- */

    private final IriMapper iriMapper;

    public QueryTranslator(IriMapper iriMapper) {
        this.iriMapper = iriMapper;
    }

    /**
     * SPARQL variable name -> safe Datalog variable name.
     * LinkedHashMap keeps the mapping deterministic.
     */
    private final Map<String, String> variableMap = new LinkedHashMap<>();
    private final Set<String> usedDatalogVariables = new LinkedHashSet<>();


    /**
     * Translates a SPARQL SELECT query and adds one query_result rule for each
     * UNION alternative to the supplied Datalog program.
     */
    public void translate(String sparqlQuery, Program program) {

        if (sparqlQuery == null || sparqlQuery.isBlank()) {
            throw new IllegalArgumentException("La query SPARQL è vuota.");
        }

        if (program == null) {
            throw new IllegalArgumentException("Il programma Datalog non può essere null.");
        }

        variableMap.clear();
        usedDatalogVariables.clear();

        String queryWithPrefixes = addDefaultPrefixes(sparqlQuery);
        Query query = QueryFactory.create(queryWithPrefixes);

        validateQueryForm(query);

        List<String> projectedVars;

        if (query.isQueryResultStar()) {
            projectedVars = new ArrayList<>(collectVariables(query.getQueryPattern()));
        } else {
            projectedVars = new ArrayList<>(query.getResultVars());
        }

        if (projectedVars.isEmpty()) {
            throw new UnsupportedOperationException(
                    "La query non proietta variabili. In questo progetto sono supportate query SELECT con almeno una variabile."
            );
        }

        List<String> headTerms = projectedVars.stream()
                .map(this::toDatalogVar)
                .toList();

        Atom head = new Atom("query_result", headTerms);

        List<List<Atom>> alternatives = translateElement(query.getQueryPattern());

        if (alternatives.isEmpty()) {
            throw new IllegalArgumentException("La query non contiene alcun pattern traducibile.");
        }

        Set<String> seenBodies = new LinkedHashSet<>();

        for (List<Atom> rawBody : alternatives) {

            List<Atom> body = deduplicateAtoms(rawBody);

            if (body.isEmpty()) {
                throw new UnsupportedOperationException(
                        "Un ramo della query produce un corpo Datalog vuoto."
                );
            }

            validateRuleSafety(headTerms, body);

            String bodyKey = bodyKey(body);
            if (seenBodies.add(bodyKey)) {
                program.addRule(new Rule(head, body));
            }
        }
    }

    /* -------------------------- Query validation -------------------------- */

    private void validateQueryForm(Query query) {

        if (!query.isSelectType()) {
            throw new UnsupportedOperationException(
                    "Sono supportate solo query SPARQL SELECT."
            );
        }

        if (query.getQueryPattern() == null) {
            throw new UnsupportedOperationException(
                    "La query SELECT non contiene una clausola WHERE traducibile."
            );
        }

        if (query.hasAggregators() || query.hasGroupBy() || query.hasHaving()) {
            throw new UnsupportedOperationException(
                    "Aggregazioni, GROUP BY e HAVING non sono supportati."
            );
        }

        if (query.hasLimit() || query.hasOffset()) {
            throw new UnsupportedOperationException(
                    "LIMIT e OFFSET non sono supportati perché non hanno un equivalente nel programma Datalog generato."
            );
        }

        if (query.hasOrderBy()) {
            throw new UnsupportedOperationException(
                    "ORDER BY non è supportato: Datalog calcola un insieme di risposte senza ordinamento."
            );
        }

        if (query.hasDatasetDescription()) {
            throw new UnsupportedOperationException(
                    "FROM e FROM NAMED non sono supportati."
            );
        }

        if (query.hasValues()) {
            throw new UnsupportedOperationException(
                    "VALUES non è supportato."
            );
        }
    }

    /* ----------------------- SPARQL element translation ------------------- */

    private List<List<Atom>> translateElement(Element element) {

        if (element instanceof ElementGroup group) {

            List<List<Atom>> result = new ArrayList<>();
            result.add(new ArrayList<>());

            for (Element child : group.getElements()) {
                List<List<Atom>> childAlternatives = translateElement(child);
                result = combine(result, childAlternatives);
            }

            return result;
        }

        if (element instanceof ElementPathBlock pathBlock) {

            List<Atom> atoms = new ArrayList<>();

            for (TriplePath tp : pathBlock.getPattern().getList()) {
                atoms.addAll(translateTriplePath(tp));
            }

            return List.of(atoms);
        }

        if (element instanceof ElementTriplesBlock triplesBlock) {

            List<Atom> atoms = new ArrayList<>();

            for (Triple triple : triplesBlock.getPattern().getList()) {
                atoms.addAll(translateTriple(triple));
            }

            return List.of(atoms);
        }

        if (element instanceof ElementUnion union) {

            List<List<Atom>> result = new ArrayList<>();

            for (Element branch : union.getElements()) {
                result.addAll(translateElement(branch));
            }

            return result;
        }

        if (element instanceof ElementFilter) {
            throw new UnsupportedOperationException(
                    "FILTER non supportato: " + element
            );
        }

        if (element instanceof ElementOptional) {
            throw new UnsupportedOperationException(
                    "OPTIONAL non supportato: " + element
            );
        }

        if (element instanceof ElementBind) {
            throw new UnsupportedOperationException(
                    "BIND non supportato: " + element
            );
        }

        if (element instanceof ElementMinus) {
            throw new UnsupportedOperationException(
                    "MINUS non supportato: " + element
            );
        }

        if (element instanceof ElementSubQuery) {
            throw new UnsupportedOperationException(
                    "Subquery SPARQL non supportata: " + element
            );
        }

        if (element instanceof ElementNamedGraph) {
            throw new UnsupportedOperationException(
                    "GRAPH non supportato: " + element
            );
        }

        if (element instanceof ElementService) {
            throw new UnsupportedOperationException(
                    "SERVICE non supportato: " + element
            );
        }

        throw new UnsupportedOperationException(
                "Elemento SPARQL non supportato: "
                        + element.getClass().getSimpleName()
                        + " -> " + element
        );
    }

    private List<List<Atom>> combine(
            List<List<Atom>> left,
            List<List<Atom>> right
    ) {

        List<List<Atom>> result = new ArrayList<>();

        for (List<Atom> l : left) {
            for (List<Atom> r : right) {

                List<Atom> merged = new ArrayList<>(l.size() + r.size());
                merged.addAll(l);
                merged.addAll(r);

                result.add(merged);
            }
        }

        return result;
    }

    /* --------------------------- Triple translation ----------------------- */

    private List<Atom> translateTriplePath(TriplePath tp) {

        if (!tp.isTriple()) {
            throw new UnsupportedOperationException(
                    "Property path SPARQL non supportato: " + tp
                            + ". Usa un triple pattern semplice; la chiusura di subClass/subRole è già calcolata dal programma Datalog."
            );
        }

        return translateTriple(tp.asTriple());
    }

    private List<Atom> translateTriple(Triple triple) {

        Node subjectNode = triple.getSubject();
        Node predicateNode = triple.getPredicate();
        Node objectNode = triple.getObject();

        String subject = nodeToTerm(subjectNode);
        String object = nodeToTerm(objectNode);

        /*
         * A variable in predicate position denotes an ontology object property.
         * Example: ?x ?r ?y  -> roleInstF(X,Y,R)
         */
        if (predicateNode.isVariable()) {
            String roleVariable = toDatalogVar(predicateNode.getName());
            return List.of(
                    new Atom("roleInstF", List.of(subject, object, roleVariable))
            );
        }

        if (!predicateNode.isURI()) {
            throw new UnsupportedOperationException(
                    "Il predicato deve essere un IRI oppure una variabile: " + predicateNode
            );
        }

        String predicate = predicateNode.getURI();

        switch (predicate) {

            case RDF_TYPE:
                return translateRdfType(subject, objectNode);

            case RDFS_SUBCLASS_OF:
                return List.of(
                        new Atom("subClassF", List.of(subject, object))
                );

            case RDFS_SUBPROPERTY_OF:
                return List.of(
                        new Atom("subRoleF", List.of(subject, object))
                );

            /* RDF syntax: R rdfs:domain C
             * Internal Datalog syntax: domain(C,R)
             */
            case RDFS_DOMAIN:
                return List.of(
                        new Atom("domain", List.of(object, subject)),
                        new Atom("inSignatureC", List.of(object)),
                        new Atom("inSignatureR", List.of(subject))
                );

            /* RDF syntax: R rdfs:range C
             * Internal Datalog syntax: rangeP(C,R)
             */
            case RDFS_RANGE:
                return List.of(
                        new Atom("rangeP", List.of(object, subject)),
                        new Atom("inSignatureC", List.of(object)),
                        new Atom("inSignatureR", List.of(subject))
                );

            case OWL_INVERSE_OF:
                return List.of(
                        new Atom("inverse", List.of(subject, object)),
                        new Atom("inSignatureR", List.of(subject)),
                        new Atom("inSignatureR", List.of(object))
                );

            case OWL_DISJOINT_WITH:
                return List.of(
                        new Atom("disjC", List.of(subject, object)),
                        new Atom("inSignatureC", List.of(subject)),
                        new Atom("inSignatureC", List.of(object))
                );

            case OWL_PROPERTY_DISJOINT_WITH:
                return List.of(
                        new Atom("disjR", List.of(subject, object)),
                        new Atom("inSignatureR", List.of(subject)),
                        new Atom("inSignatureR", List.of(object))
                );

            case OWL_DIFFERENT_FROM:
                return List.of(
                        new Atom("distinct", List.of(subject, object)),
                        new Atom("inSignature", List.of(subject)),
                        new Atom("inSignature", List.of(object))
                );

            /*
             * Rule 17 was intentionally removed from the ontology rewriting to
             * avoid the O(n^2) materialisation of topR. Querying topObjectProperty
             * is therefore rewritten directly into membership in the individual
             * signature, which has exactly the intended semantics.
             */
            case OWL_TOP_OBJECT_PROPERTY:
                return List.of(
                        new Atom("inSignatureI", List.of(subject)),
                        new Atom("inSignatureI", List.of(object))
                );

            case OWL_BOTTOM_OBJECT_PROPERTY:
                return List.of(
                        new Atom("roleInstF", List.of(subject, object, "bottomR"))
                );

            default:
                /*
                 * Unknown RDF/RDFS/OWL vocabulary predicates are structural
                 * constructs, not ordinary ontology roles. Treating them as
                 * roleInstF would silently change their semantics, so reject them.
                 */
                if (isReservedVocabularyIri(predicate)) {
                    throw new UnsupportedOperationException(
                            "Predicato RDF/RDFS/OWL non supportato dal rewriting corrente: <"
                                    + predicate + ">"
                    );
                }

                String roleName = iriMapper.getSymbol(predicate);
                return List.of(
                        new Atom("roleInstF", List.of(subject, object, roleName))
                );
        }
    }

    private List<Atom> translateRdfType(String subject, Node objectNode) {

        if (objectNode.isVariable()) {
            String classVariable = toDatalogVar(objectNode.getName());
            return List.of(
                    new Atom("classInstF", List.of(subject, classVariable))
            );
        }

        if (!objectNode.isURI()) {
            throw new UnsupportedOperationException(
                    "L'oggetto di rdf:type deve essere un IRI oppure una variabile: "
                            + objectNode
            );
        }

        String objectUri = objectNode.getURI();

        switch (objectUri) {

            /* Entity-kind queries */
            case OWL_CLASS:
            case RDFS_CLASS:
                return List.of(
                        new Atom("inSignatureC", List.of(subject))
                );

            case OWL_OBJECT_PROPERTY:
            case RDF_PROPERTY:
                return List.of(
                        new Atom("inSignatureR", List.of(subject))
                );

            case OWL_NAMED_INDIVIDUAL:
                return List.of(
                        new Atom("inSignatureI", List.of(subject))
                );

            /* Supported role characteristics */
            case OWL_REFLEXIVE_PROPERTY:
                return List.of(
                        new Atom("reflexive", List.of(subject)),
                        new Atom("inSignatureR", List.of(subject))
                );

            case OWL_IRREFLEXIVE_PROPERTY:
                return List.of(
                        new Atom("irreflexive", List.of(subject)),
                        new Atom("inSignatureR", List.of(subject))
                );

            /* Built-in concepts */
            case OWL_THING:
                return List.of(
                        new Atom("classInstF", List.of(subject, "topC"))
                );

            case OWL_NOTHING:
                return List.of(
                        new Atom("classInstF", List.of(subject, "bottomC"))
                );

            default:
                if (isReservedVocabularyIri(objectUri)) {
                    throw new UnsupportedOperationException(
                            "Tipo RDF/RDFS/OWL non supportato dal rewriting corrente: <"
                                    + objectUri + ">"
                    );
                }

                String className = iriMapper.getSymbol(objectUri);
                return List.of(
                        new Atom("classInstF", List.of(subject, className))
                );
        }
    }

    /* -------------------------- Variable handling ------------------------- */

    private Set<String> collectVariables(Element element) {

        Set<String> vars = new LinkedHashSet<>();

        ElementWalker.walk(
                element,
                new ElementVisitorBase() {
                    @Override
                    public void visit(ElementPathBlock el) {
                        for (TriplePath tp : el.getPattern().getList()) {

                            if (!tp.isTriple()) {
                                continue;
                            }

                            Triple triple = tp.asTriple();
                            collectVariableFromNode(triple.getSubject(), vars);
                            collectVariableFromNode(triple.getPredicate(), vars);
                            collectVariableFromNode(triple.getObject(), vars);
                        }
                    }

                    @Override
                    public void visit(ElementTriplesBlock el) {
                        for (Triple triple : el.getPattern().getList()) {
                            collectVariableFromNode(triple.getSubject(), vars);
                            collectVariableFromNode(triple.getPredicate(), vars);
                            collectVariableFromNode(triple.getObject(), vars);
                        }
                    }
                }
        );

        return vars;
    }

    private void collectVariableFromNode(Node node, Set<String> vars) {
        if (node != null && node.isVariable()) {
            vars.add(node.getName());
        }
    }

    private String toDatalogVar(String varName) {

        if (varName == null || varName.isBlank()) {
            throw new IllegalArgumentException("Nome di variabile SPARQL non valido.");
        }

        String existing = variableMap.get(varName);
        if (existing != null) {
            return existing;
        }

        String sanitized = varName.replaceAll("[^A-Za-z0-9_]", "_");

        if (sanitized.isBlank()) {
            sanitized = "V";
        }

        if (!Character.isLetter(sanitized.charAt(0))) {
            sanitized = "V_" + sanitized;
        }

        sanitized = Character.toUpperCase(sanitized.charAt(0))
                + sanitized.substring(1);

        String candidate = sanitized;
        int suffix = 2;

        while (usedDatalogVariables.contains(candidate)) {
            candidate = sanitized + "_" + suffix++;
        }

        variableMap.put(varName, candidate);
        usedDatalogVariables.add(candidate);

        return candidate;
    }

    private void validateRuleSafety(List<String> headTerms, List<Atom> body) {

        Set<String> bodyVariables = new LinkedHashSet<>();

        for (Atom atom : body) {
            for (String term : atom.getTerms()) {
                if (isDatalogVariable(term)) {
                    bodyVariables.add(term);
                }
            }
        }

        for (String headTerm : headTerms) {
            if (!bodyVariables.contains(headTerm)) {
                throw new UnsupportedOperationException(
                        "Query non traducibile in Datalog safe: la variabile proiettata "
                                + headTerm
                                + " non è legata in almeno un ramo della query. "
                                + "Questo accade spesso con UNION che usano variabili diverse nei vari rami "
                                + "o con espressioni nella SELECT."
                );
            }
        }
    }

    private boolean isDatalogVariable(String term) {
        return term != null && term.matches("[A-Z][A-Za-z0-9_]*");
    }

    /* ----------------------------- Terms ---------------------------------- */

    private String nodeToTerm(Node node) {

        if (node == null) {
            throw new IllegalArgumentException("Nodo SPARQL null.");
        }

        if (node.isVariable()) {
            return toDatalogVar(node.getName());
        }

        if (node.isURI()) {
            return iriToDatalogTerm(node.getURI());
        }

        if (node.isLiteral()) {
            throw new UnsupportedOperationException(
                    "Literal SPARQL non supportato. Il rewriting corrente gestisce classi, individui e object properties, non data properties: "
                            + node
            );
        }

        if (node.isBlank()) {
            throw new UnsupportedOperationException(
                    "Blank node SPARQL non supportato: " + node
            );
        }

        throw new UnsupportedOperationException(
                "Tipo di nodo SPARQL non supportato: " + node
        );
    }

    private String iriToDatalogTerm(String iri) {

        return switch (iri) {
            case OWL_THING -> "topC";
            case OWL_NOTHING -> "bottomC";
            case OWL_TOP_OBJECT_PROPERTY -> "topR";
            case OWL_BOTTOM_OBJECT_PROPERTY -> "bottomR";
            default -> iriMapper.getSymbol(iri);
        };
    }

    private boolean isReservedVocabularyIri(String iri) {
        return iri.startsWith(RDF_NS)
                || iri.startsWith(RDFS_NS)
                || iri.startsWith(OWL_NS);
    }

    /* ----------------------------- Cleanup -------------------------------- */

    private List<Atom> deduplicateAtoms(List<Atom> atoms) {

        List<Atom> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        for (Atom atom : atoms) {
            String key = atomKey(atom);
            if (seen.add(key)) {
                result.add(atom);
            }
        }

        return result;
    }

    private String bodyKey(List<Atom> body) {
        return body.stream()
                .map(this::atomKey)
                .reduce((a, b) -> a + " && " + b)
                .orElse("");
    }

    private String atomKey(Atom atom) {
        return atom.getPredicate() + "(" + String.join(",", atom.getTerms()) + ")";
    }

    /* -------------------------- Default prefixes -------------------------- */

    private String addDefaultPrefixes(String sparqlQuery) {

        StringBuilder prefixes = new StringBuilder();

        appendPrefixIfMissing(prefixes, sparqlQuery, "rdf", RDF_NS);
        appendPrefixIfMissing(prefixes, sparqlQuery, "rdfs", RDFS_NS);
        appendPrefixIfMissing(prefixes, sparqlQuery, "owl", OWL_NS);

        // Convenience prefixes used by the current Wikidata-based benchmark.
        appendPrefixIfMissing(
                prefixes,
                sparqlQuery,
                "wd",
                "http://www.wikidata.org/entity/"
        );

        appendPrefixIfMissing(
                prefixes,
                sparqlQuery,
                "wdt",
                "http://www.wikidata.org/prop/direct/"
        );

        appendPrefixIfMissing(
                prefixes,
                sparqlQuery,
                "ex",
                EX_NS
        );

        return prefixes + sparqlQuery;
    }

    private void appendPrefixIfMissing(
            StringBuilder target,
            String query,
            String prefix,
            String namespace
    ) {

        Pattern declaration = Pattern.compile(
                "(?im)^\\s*PREFIX\\s+" + Pattern.quote(prefix) + "\\s*:"
        );

        if (!declaration.matcher(query).find()) {
            target.append("PREFIX ")
                    .append(prefix)
                    .append(": <")
                    .append(namespace)
                    .append(">\n");
        }
    }
}
