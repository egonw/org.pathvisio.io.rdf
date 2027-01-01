// Copyright 2015  Martina Kutmon
//                 Ryan Miller
//           2026  Egon Willighagen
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
package org.pathvisio.io.rdf.utils;

import java.awt.Color;
import java.io.File;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.sparql.vocabulary.FOAF;
import org.apache.jena.vocabulary.DC;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.apache.jena.vocabulary.XSD;
import org.bridgedb.BridgeDb;
import org.bridgedb.IDMapper;
import org.bridgedb.IDMapperException;
import org.bridgedb.bio.DataSourceTxt;
import org.pathvisio.io.rdf.ontologies.Biopax_level3;
import org.pathvisio.io.rdf.ontologies.CITO;
import org.pathvisio.io.rdf.ontologies.Freq;
import org.pathvisio.io.rdf.ontologies.Gpml;
import org.pathvisio.io.rdf.ontologies.Pav;
import org.pathvisio.io.rdf.ontologies.Prov;
import org.pathvisio.io.rdf.ontologies.Skos;
import org.pathvisio.io.rdf.ontologies.Void;
import org.pathvisio.io.rdf.ontologies.Wp;
import org.pathvisio.libgpml.util.ColorUtils;

/**
 * Conversion from GPML pathways to RDF.
 * 
 * @author mkutmon
 * @author ryanmiller
 * @author egonw
 */
public class Utils {
	
	public static final String WP_RDF_URL = "http://rdf.wikipathways.org";
	public static final String WP_URL = "http://www.wikipathways.org";
	public static final String IDENTIFIERS_ORG_URL = "https://identifiers.org";
	public static final String PURL_TAX_URL = "http://purl.obolibrary.org/obo/NCBITaxon_";
	public static final String PUBMED_URL = "http://www.ncbi.nlm.nih.gov/pubmed/";
	public static final String PURL_OBO_LIB = "http://purl.obolibrary.org/obo/";
	
	public static void setModelPrefix(Model model){
		model.setNsPrefix("biopax", Biopax_level3.getURI());
		model.setNsPrefix("cito", CITO.URI);
		model.setNsPrefix("gpml", Gpml.getURI());
		model.setNsPrefix("wp", Wp.getURI());
		model.setNsPrefix("xsd", XSD.getURI());
		model.setNsPrefix("rdf", RDF.getURI());
		model.setNsPrefix("rdfs", RDFS.getURI());
		model.setNsPrefix("dcterms", DCTerms.getURI());
		model.setNsPrefix("wprdf", "http://rdf.wikipathways.org/");
		model.setNsPrefix("foaf", FOAF.getURI());
		model.setNsPrefix("dc", DC.getURI());
		model.setNsPrefix("skos", Skos.getURI());
		model.setNsPrefix("void", Void.getURI());
		model.setNsPrefix("wprdf", "http://rdf.wikipathways.org/");
		model.setNsPrefix("pav", Pav.getURI());
		model.setNsPrefix("prov", Prov.getURI());
		model.setNsPrefix("dcterms", DCTerms.getURI());
		model.setNsPrefix("freq", Freq.getURI());
		model.setNsPrefix("owl", OWL.getURI());
	}

	public static String md5sum(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            digest.update(input.getBytes());
            return new BigInteger(1, digest.digest()).toString(16);
        } catch (NoSuchAlgorithmException ex) {
            return "";
        }
    }

	public static String colorToHex(Color color) {
		String red = padding(Integer.toBinaryString(color.getRed()), 8, '0');
		String green = padding(Integer.toBinaryString(color.getGreen()), 8, '0');
		String blue = padding(Integer.toBinaryString(color.getBlue()), 8, '0');
		String hexBinary = Integer.toHexString(Integer.valueOf(red + green + blue, 2));
		return hexBinary;
	}
	
	/**
	 * The fill colour as in GPML2RDF, where transparent is white.
	 */
	public static String fillColorToHex(Color color) {
		return ColorUtils.isTransparent(color) ? "ffffff" : colorToHex(color);
	}

	private static String padding(String s, int n, char c) {
    	while(s.length() < n) {
    		s = c + s;
    	}
    	return s;
    }
	
	public static IDMapper setUpIDMapper(File file) throws IDMapperException, ClassNotFoundException {
		Class.forName("org.bridgedb.rdb.IDMapperRdb");  
		DataSourceTxt.init();
		IDMapper mapper = BridgeDb.connect("idmapper-pgdb:" + file.getAbsolutePath());
		return mapper;
	}

	public static String getRevisionFromVersion(String wpId, String version) {
		String revision = "0";
		if (version == null) {
			// just use revision 0
		} else if (version.startsWith(wpId + "_r")) {
			// pattern: "WP1028_r125625"
			revision = version.split("_")[1].substring(1);
		} else {
			// example pattern: "20231011"
			revision = version.trim().replaceAll(" ", "_");
		}
		return revision;
	}

    public static boolean isPluginEnabled(String plugin) {
    	String enabledPlugins = System.getProperty("rdf.plugins", "");
    	for (String enabledPlugin : enabledPlugins.split(",")) {
    		if (enabledPlugin.equalsIgnoreCase(plugin)) return true;
    	}
    	return false;
    }

}
