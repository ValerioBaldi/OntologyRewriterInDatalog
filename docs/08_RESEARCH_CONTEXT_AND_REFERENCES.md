# 08 — Research context and references

[Documentation index](INDEX.md)

The research problem is query answering with metamodeling over OWL 2 QL ontologies using Datalog rewriting. Ordinary class and object-property assertions and schema-level information are represented in a common relational encoding. In particular, metaqueries can join information involving the same IRI in different entity roles. This prototype targets MSER; it should not be treated as an implementation of arbitrary OWL Direct Semantics or a generic RDF SPARQL entailment regime.

The Java layer provides the translation and two serializations. External engines support experiments on materialization, direct query evaluation and Magic Sets. Translation time is measured separately from engine execution. The associated scientific work should be consulted for the formal semantics, proof obligations and evaluated benchmark configurations; the present manual describes the implementation, not a new correctness proof.

## Background and upstream resources

- W3C, [OWL 2 Web Ontology Language Profiles (Second Edition)](https://www.w3.org/TR/owl2-profiles/), OWL 2 QL profile.
- W3C, [SPARQL 1.1 Query Language](https://www.w3.org/TR/sparql11-query/).
- W3C, [SPARQL 1.1 Entailment Regimes](https://www.w3.org/TR/sparql11-entailment/). General background; not a specification of this project's MSER rewriting.
- [OWL API](https://github.com/owlcs/owlapi) and [Apache Jena](https://jena.apache.org/).
- [I-DLV documentation](https://i-dlv.readthedocs.io/en/latest/) and [Soufflé documentation](https://www.souffle-lang.com/).
- [Apache Maven](https://maven.apache.org/).

## Citation and distribution

Use the verified bibliographic details of the associated thesis or paper when citing the rewriting, and cite the exact repository revision used in experiments. No publication DOI, author list, repository URL, release identifier or license is asserted in this manual because the source snapshot does not establish those details. A public repository alone does not grant an open-source license. Consult the repository owner's explicit licensing terms and the respective upstream dependency licenses.
