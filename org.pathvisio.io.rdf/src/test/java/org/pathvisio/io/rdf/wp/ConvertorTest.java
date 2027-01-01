package org.pathvisio.io.rdf.wp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.RDF;
import org.bridgedb.DataSource;
import org.bridgedb.Xref;
import org.junit.jupiter.api.Test;
import org.pathvisio.io.rdf.ontologies.Wp;
import org.pathvisio.libgpml.model.PathwayModel;

public class ConvertorTest {

	@Test
	public void convertGpml() throws Exception {
		// read the pathway
		PathwayModel pathway = new PathwayModel();
		InputStream gpmlStream = getClass().getResourceAsStream("/WP4846.gpml"); 
		pathway.readFromXml(gpmlStream, true);
		DataSource wpSource = DataSource.register("Wp", "WikiPathways").asDataSource();
		pathway.getPathway().setXref(new Xref("WP4846", wpSource));

		// convert the content
		Model model = new Convertor(pathway).asRDF();

		// serialize RDF
		model.setNsPrefix("dc", "http://purl.org/dc/elements/1.1/");
		model.setNsPrefix("dcterms", "http://purl.org/dc/terms/");
		model.setNsPrefix("foaf", "http://xmlns.com/foaf/0.1/");
		model.setNsPrefix("rdf", "http://www.w3.org/1999/02/22-rdf-syntax-ns#");
		model.setNsPrefix("rdfs", "http://www.w3.org/2000/01/rdf-schema#");
		model.setNsPrefix("skos", "http://www.w3.org/2004/02/skos/core#");
		model.setNsPrefix("wp", "http://vocabularies.wikipathways.org/wp#");
		model.setNsPrefix("xsd", "http://www.w3.org/2001/XMLSchema#");
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		model.write(output, "TURTLE");
		// System.out.println(new String(output.toByteArray()));
	}

	/**
	 * All interactions are directed, but only mim-conversion is a wp:Conversion. The other
	 * mim types, like mim-modification, do not have a specific type.
	 */
	@Test
	public void convertArrowHeads() throws Exception {
		PathwayModel pathway = new PathwayModel();
		pathway.readFromXml(getClass().getResourceAsStream("/arrow-heads-v2013a.gpml"), true);
		DataSource wpSource = DataSource.register("Wp", "WikiPathways").asDataSource();
		pathway.getPathway().setXref(new Xref("WP1", wpSource));
		Model model = new Convertor(pathway).asRDF();

		assertEquals(7, model.listSubjectsWithProperty(RDF.type, Wp.DirectedInteraction).toList().size());
		List<Resource> conversions = model.listSubjectsWithProperty(RDF.type, Wp.Conversion).toList();
		assertEquals(1, conversions.size());
		assertTrue(conversions.get(0).getURI().endsWith("/WP/Interaction/a2"));
	}

	/**
	 * Without participants, only undirected interactions with a reference are converted.
	 */
	@Test
	public void convertEmptyInteractions() throws Exception {
		PathwayModel pathway = new PathwayModel();
		pathway.readFromXml(getClass().getResourceAsStream("/empty-interactions-v2013a.gpml"), true);
		DataSource wpSource = DataSource.register("Wp", "WikiPathways").asDataSource();
		pathway.getPathway().setXref(new Xref("WP1", wpSource));
		Model model = new Convertor(pathway).asRDF();

		List<Resource> interactions = model.listSubjectsWithProperty(RDF.type, Wp.Interaction).toList();
		assertEquals(1, interactions.size());
		assertTrue(interactions.get(0).getURI().endsWith("/WP/Interaction/a2"));
		assertTrue(interactions.get(0).hasProperty(DCTerms.references));
	}

}
