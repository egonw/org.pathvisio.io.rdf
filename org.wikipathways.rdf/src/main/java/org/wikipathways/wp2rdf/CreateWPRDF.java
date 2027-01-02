// Copyright 2022 Egon Willighagen
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
//
package org.wikipathways.wp2rdf;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.CommandLineParser;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.HelpFormatter;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;
import org.apache.jena.rdf.model.Model;
import org.bridgedb.DataSource;
import org.bridgedb.IDMapperStack;
import org.bridgedb.Xref;
import org.bridgedb.bio.DataSourceTxt;
import org.bridgedb.bio.Organism;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.io.rdf.wp.Convertor;
import org.pathvisio.io.rdf.wp.plugin.bridgedb.BridgeDbIDMapper;
import org.pathvisio.libgpml.model.PathwayModel;

public class CreateWPRDF {

	public static void main(String[] args) throws Exception {
		final Options options = new Options();
		options.addOption(new Option("h", "help", false, "Display the help information."));
		options.addOption(new Option("r", "revision", true, "Revision of the pathway."));
		options.addOption(new Option("p", "plugins", true, "Comma-separated list of plugins: bridgedb, communities."));
		options.addOption(new Option("c", "communities", true, "Folder with the community files, for the communities plugin."));

		CommandLineParser parser = new DefaultParser();
		CommandLine cmd = parser.parse(options, args);
		
		if (cmd.hasOption("h") || args.length < 2) {
			HelpFormatter formatter = new HelpFormatter();
			formatter.printHelp("CreateWPRDF [GPML] [RDF]", options);
			System.exit(0);
		}

		List<String> activePlugins = Collections.emptyList();
		if (cmd.hasOption("p")) {
			activePlugins = Arrays.asList(cmd.getOptionValue('p').split(","));
			System.setProperty("rdf.plugins", cmd.getOptionValue('p'));
		}

		if (cmd.hasOption("c")) System.setProperty("rdf.communities", cmd.getOptionValue('c'));

		args = cmd.getArgs();
        String gpmlFile = args[0];
        String outFile  = args[1];
        int index = gpmlFile.indexOf("WP");
        String localFile = gpmlFile.substring(index);
        String wpid     = localFile.substring(0,localFile.indexOf("."));

        DataSourceTxt.init();
        DataSource wpSource = DataSource.register("Wp", "WikiPathways").asDataSource();

        PathwayModel pathway = new PathwayModel();
		InputStream gpmlStream = new FileInputStream(new File(gpmlFile)); 
		pathway.readFromXml(gpmlStream, false);
		
		pathway.getPathway().setXref(new Xref(wpid, wpSource));
		if (cmd.hasOption('r')) pathway.getPathway().setVersion(cmd.getOptionValue('r'));

		// create a BridgeDb mapper stack (if)
		IDMapperStack mapper = null;
		if (activePlugins.contains("bridgedb")) {
			mapper = maps(Organism.fromLatinName(pathway.getPathway().getOrganism()));
		}

		// convert the content
		Model model = new Convertor(pathway, Utils.WP_RDF_URL, mapper).asRDF();

		// serialize RDF
		model.setNsPrefix("biopax", "http://www.biopax.org/release/biopax-level3.owl#");
		model.setNsPrefix("cito", "http://purl.org/spar/cito/");
		model.setNsPrefix("dc", "http://purl.org/dc/elements/1.1/");
		model.setNsPrefix("dcterms", "http://purl.org/dc/terms/");
		model.setNsPrefix("foaf", "http://xmlns.com/foaf/0.1/");
		model.setNsPrefix("freq", "http://purl.org/cld/freq/");
		model.setNsPrefix("gpml", "http://vocabularies.wikipathways.org/gpml#");
		model.setNsPrefix("owl", "http://www.w3.org/2002/07/owl#");
		model.setNsPrefix("pav", "http://purl.org/pav/");
		model.setNsPrefix("prov", "http://www.w3.org/ns/prov#");
		model.setNsPrefix("rdf", "http://www.w3.org/1999/02/22-rdf-syntax-ns#");
		model.setNsPrefix("rdfs", "http://www.w3.org/2000/01/rdf-schema#");
		model.setNsPrefix("skos", "http://www.w3.org/2004/02/skos/core#");
		model.setNsPrefix("void", "http://rdfs.org/ns/void#");
		model.setNsPrefix("wp", "http://vocabularies.wikipathways.org/wp#");
		model.setNsPrefix("wprdf", "http://rdf.wikipathways.org/");
		model.setNsPrefix("xsd", "http://www.w3.org/2001/XMLSchema#");
		FileOutputStream output = new FileOutputStream(outFile);
		model.write(output, "TURTLE");
        output.flush();
        output.close();
	}

	// from WPREST2RDF.maps() in GPML2RDF, but this fails when there are no mapping files
	// and only loads the mapping files needed for the species of the pathway
	private static IDMapperStack maps(Organism organism) throws Exception {
		final Properties prop = new Properties();
		String derbyFolder = "/tmp/" + System.getProperty("OPSBRIDGEDB", "OPSBRIDGEDB");
		if (new File(derbyFolder).exists()) {
			prop.load(new FileInputStream(derbyFolder + "/config.properties"));
			IDMapperStack mapper = BridgeDbIDMapper.createBridgeDbMapper(prop, organism);
			if (mapper.getSize() == 0) throw new Exception("No BridgeDb mapping files in " + prop.getProperty("bridgefiles"));
			return mapper;
		}
		throw new Exception("BridgeDb config file folder does not exist: " + derbyFolder);
	}

}
