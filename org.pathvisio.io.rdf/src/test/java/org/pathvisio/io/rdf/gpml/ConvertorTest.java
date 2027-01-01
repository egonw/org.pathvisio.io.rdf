package org.pathvisio.io.rdf.gpml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.TreeMap;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Statement;
import org.bridgedb.DataSource;
import org.bridgedb.Xref;
import org.junit.jupiter.api.Test;
import org.pathvisio.io.rdf.ontologies.Gpml;
import org.pathvisio.libgpml.model.PathwayModel;

public class ConvertorTest {

	@Test
	public void convertGpml() throws Exception {
		// read the pathway
		PathwayModel pathway = new PathwayModel();
		InputStream gpmlStream = getClass().getResourceAsStream("/WP4846.gpml"); 
		pathway.readFromXml(gpmlStream, true);

		// convert the content
		DataSource wpSource = DataSource.register("Wp", "WikiPathways").asDataSource();
		pathway.getPathway().setXref(new Xref("WP4846", wpSource));
		Model model = new Convertor(pathway).asRDF();

		// serialize RDF
		model.setNsPrefix("gpml", "http://vocabularies.wikipathways.org/gpml#");
		model.setNsPrefix("rdfs", "http://www.w3.org/2000/01/rdf-schema#");
		model.setNsPrefix("xsd", "http://www.w3.org/2001/XMLSchema#");
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		model.write(output, "TURTLE");
		// System.out.println(new String(output.toByteArray()));
	}

	/**
	 * The mim types without a GPML2021 name keep their own name.
	 */
	@Test
	public void convertArrowHeads() throws Exception {
		PathwayModel pathway = new PathwayModel();
		pathway.readFromXml(getClass().getResourceAsStream("/arrow-heads-v2013a.gpml"), true);
		DataSource wpSource = DataSource.register("Wp", "WikiPathways").asDataSource();
		pathway.getPathway().setXref(new Xref("WP1", wpSource));
		Model model = new Convertor(pathway).asRDF();

		// the arrow head at the end of each interaction
		Map<String, String> arrowHeads = new TreeMap<>();
		for (Statement s : model.listStatements(null, Gpml.ARROW_HEAD, (String) null).toList()) {
			if (s.getString().equals("Undirected")) continue;
			String point = s.getSubject().getURI();
			arrowHeads.put(point.replaceAll(".*/Interaction/([^/]*)/Point/.*", "$1"), s.getString());
		}
		assertEquals("{a1=Directed, a2=Conversion, a3=mim-modification, a4=mim-cleavage, a5=mim-gap, "
			+ "a6=mim-branching-left, a7=mim-branching-right}", arrowHeads.toString());
	}

}
