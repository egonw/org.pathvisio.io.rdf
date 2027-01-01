// Copyright (c) 2015 BiGCaT Bioinformatics
//               2022-2025 Egon Willighagen <egon.willighagen@gmail.com>
// 
// Conversion from GPML pathways to RDF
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
package org.pathvisio.io.rdf.wp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.sparql.vocabulary.FOAF;
import org.apache.jena.vocabulary.DC;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.DC_11;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.SKOS;
import org.bridgedb.IDMapperStack;
import org.bridgedb.Xref;
import org.bridgedb.bio.Organism;
import org.pathvisio.io.rdf.ontologies.CITO;
import org.pathvisio.io.rdf.ontologies.Pav;
import org.pathvisio.io.rdf.ontologies.Wp;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.libgpml.model.Annotation;
import org.pathvisio.libgpml.model.DataNode;
import org.pathvisio.libgpml.model.Group;
import org.pathvisio.libgpml.model.Interaction;
import org.pathvisio.libgpml.model.Pathway;
import org.pathvisio.libgpml.model.PathwayElement.AnnotationRef;
import org.pathvisio.libgpml.model.PathwayElement.CitationRef;
import org.pathvisio.libgpml.model.PathwayElement.Comment;
import org.pathvisio.libgpml.model.PathwayModel;

/**
 * Tool to convert a {@link Pathway} model into a Jena RDF model.
 */
public class Convertor {

	PathwayModel pathway;
	DataNodeConvertor dataNodeConvertor;
	InteractionConvertor interactionConvertor;
	GroupConvertor groupConvertor;
	org.pathvisio.io.rdf.wp.plugin.bridgedb.PublicationXrefConvertor bridgedbPublicationXrefConvertor;
	org.pathvisio.io.rdf.wp.plugin.communities.PathwayConvertor communitiesPathwayConvertor;

	// cached things
	String domainName;
	Resource pwyRes;
	Map<String, Resource> datanodes;
	Map<String, Resource> complexes; // groups, by their elementId

	public Convertor(PathwayModel pathway) throws Exception {
		this(pathway, Utils.WP_RDF_URL, null);
	}
	public Convertor(PathwayModel pathway, String domainName, IDMapperStack mapper) throws Exception {
		this.pathway = pathway;
		this.domainName = domainName;
		this.datanodes = new HashMap<>();
		this.complexes = new HashMap<>();
		dataNodeConvertor = new DataNodeConvertor(this, domainName, mapper);
		interactionConvertor = new InteractionConvertor(this, domainName, mapper);
		groupConvertor = new GroupConvertor(this, domainName, mapper);
		bridgedbPublicationXrefConvertor = new org.pathvisio.io.rdf.wp.plugin.bridgedb.PublicationXrefConvertor(mapper);
		communitiesPathwayConvertor = new org.pathvisio.io.rdf.wp.plugin.communities.PathwayConvertor();
	}

	public Model asRDF() {
		Model model = ModelFactory.createDefaultModel();

		// pathway
		pwyRes = generatePathwayResource(model);
		generateDataNodeResources(pathway.getDataNodes(), model);
		// groups first, because a complex can be a regulator
		generateGroupResources(pathway.getGroups(), model);
		generateInteractionResources(pathway.getInteractions(), model);
		
		return model;
	}

	private void generateGroupResources(List<Group> groups, Model model) {
		String wpId = this.pathway.getPathway().getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getPathway().getVersion());

		for (Group group : groups) {
			groupConvertor.convertGroup(group, model, wpId, revision);
		}
	}

	private void generateInteractionResources(List<Interaction> interactions, Model model) {
		String wpId = this.pathway.getPathway().getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getPathway().getVersion());

		for (Interaction interaction : interactions) {
			interactionConvertor.convertInteraction(interaction, model, wpId, revision);
		}
	}

	private void generateDataNodeResources(List<DataNode> dataNodes, Model model) {
		String wpId = this.pathway.getPathway().getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getPathway().getVersion());

		for (DataNode node : dataNodes) {
			dataNodeConvertor.convertDataNode(node, model, wpId, revision);
		}
	}

	private Resource generatePathwayResource(Model model) {
		Pathway pathway = this.pathway.getPathway();
		String wpId = pathway.getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getVersion());

		pwyRes = model.createResource(
			Utils.WP_RDF_URL.equals(this.domainName) ? Utils.IDENTIFIERS_ORG_URL + "/wikipathways/" + wpId + "_r" + revision
				: this.domainName + "/pathways/" + wpId + "_r" + revision
		);
		Resource pwyConceptRes = model.createResource(
			Utils.WP_RDF_URL.equals(this.domainName) ? Utils.IDENTIFIERS_ORG_URL + "/wikipathways/" + wpId
				: this.domainName + "/pathways/" + wpId
		);
		pwyConceptRes.addProperty(Pav.hasVersion, pwyRes);
		pwyRes.addProperty(RDF.type, Wp.Pathway);
		pwyRes.addProperty(RDF.type, SKOS.Collection);
		pwyRes.addProperty(DC_11.identifier, pwyConceptRes);
		pwyRes.addLiteral(DC_11.source, "WikiPathways");
		pwyRes.addLiteral(DCTerms.identifier, wpId);
		pwyRes.addLiteral(DC_11.title, model.createLiteral(pathway.getTitle(), "en"));
		if (pathway.getDescription() != null)
			pwyRes.addLiteral(DCTerms.description, pathway.getDescription());
		pwyRes.addProperty(Wp.isAbout, model.createResource(this.domainName + "/Pathway/" + wpId + "_r" + revision));
		if (Utils.WP_RDF_URL.equals(this.domainName)) {
			pwyRes.addProperty(FOAF.page, model.createResource("http://www.wikipathways.org/instance/" + wpId + "_r" + revision));
		}

		Map<String,String> others = new HashMap<>();

		// organism info
		String organism = pathway.getOrganism();
		if (organism.contains(",")) {
			String[] organismStrings = organism.split(",");
			for (String singleOrganism : organismStrings) {
				singleOrganism = singleOrganism.trim();
				String taxonID = Organism.fromLatinName(singleOrganism) != null ?
						Organism.fromLatinName(singleOrganism).taxonomyID().getId() :
							others.get(singleOrganism);
				if (taxonID == null) {
					System.out.println("Unknown taxon: " + singleOrganism);
					taxonID = "131567"; // cellular organisms
				}
				pwyRes.addLiteral(Wp.organismName, singleOrganism);
				Resource organismRes = model.createResource("http://purl.obolibrary.org/obo/NCBITaxon_" + taxonID);
				pwyRes.addProperty(Wp.organism, organismRes);
				organismRes.addProperty(model.createProperty("http://purl.obolibrary.org/obo/NCIT_C179773"), taxonID);
			}
		} else {
			String taxonID = Organism.fromLatinName(organism) != null ?
					Organism.fromLatinName(organism).taxonomyID().getId() :
						others.get(organism);
			if (taxonID == null) taxonID = "131567"; // cellular organisms
			pwyRes.addLiteral(Wp.organismName, pathway.getOrganism());
			Resource organismRes = model.createResource("http://purl.obolibrary.org/obo/NCBITaxon_" + taxonID);
			pwyRes.addProperty(Wp.organism, organismRes);
			organismRes.addProperty(model.createProperty("http://purl.obolibrary.org/obo/NCIT_C179773"), taxonID);
		}

		// ontology tags
		for (AnnotationRef annotRef : pathway.getAnnotationRefs()) {
			Annotation annot = annotRef.getAnnotation();
			if (annot.getXref() != null) {
				String ontoTag = annot.getXref().getDataSource().getSystemCode() + "_" + annot.getXref().getId();
				ontoTag = ontoTag.replace("Do_", "DOID_");
				ontoTag = ontoTag.replace("cl_", "CL_");
				pwyRes.addProperty(Wp.ontologyTag, model.createResource(Utils.PURL_OBO_LIB + ontoTag));
				if (ontoTag.contains("PW_")) {
					pwyRes.addProperty(Wp.pathwayOntologyTag, model.createResource(Utils.PURL_OBO_LIB + ontoTag));
				} else if (ontoTag.contains("DOID_")) {
					pwyRes.addProperty(Wp.diseaseOntologyTag, model.createResource(Utils.PURL_OBO_LIB + ontoTag));
				} else if (ontoTag.contains("CL_")) {
					pwyRes.addProperty(Wp.cellTypeOntologyTag, model.createResource(Utils.PURL_OBO_LIB + ontoTag));
				}
			}
		}

		// homology converted pathways
		for (Comment comment : pathway.getComments()) {
			if ("HomologyConvert".equals(comment.getSource()) || "HomologyMapper".equals(comment.getSource())) {
				pwyRes.addProperty(
					Wp.ontologyTag,
					model.createResource("http://vocabularies.wikipathways.org/wp#Curation:Homology_Converted")
				);
			}
		}

		// community tags
		if (this.communitiesPathwayConvertor.isEnabled()) {
			this.communitiesPathwayConvertor.convertPathway(wpId, model, pwyRes);
		}

		// references
		for (CitationRef ref : pathway.getCitationRefs()) {
			Xref citationXref = ref.getCitation().getXref();
			String fullName = citationXref.getDataSource().getFullName();
			if ("PubMed".equals(fullName) || "DOI".equals(fullName) || "ISBN".equals(fullName) || "URL".equals(fullName)) {
				addCitation(model, pwyRes, citationXref);
			}
		}

		// image
		if (Utils.WP_RDF_URL.equals(this.domainName)) {
			String imageURL = "https://www.wikipathways.org/wikipathways-assets/pathways/" + wpId + "/" + wpId;
			Resource pngRes = model.createResource(imageURL + ".png");
			pwyRes.addProperty(FOAF.img, pngRes);
			pngRes.addProperty(RDF.type, FOAF.Image);
			pngRes.addLiteral(DCTerms.format, "image/png");
			Resource svgRes = model.createResource(imageURL + ".svg");
			pwyRes.addProperty(FOAF.img, svgRes);
			svgRes.addProperty(RDF.type, FOAF.Image);
			svgRes.addLiteral(DCTerms.format, "image/svg+xml");
		}
 
		return pwyRes;
	}

	protected void addCitation(Model model, Resource resource, Xref citationXref) {
		String fullName = citationXref.getDataSource().getFullName();
		if ("PubMed".equals(fullName)) {
			String pmid = citationXref.getId().trim();
			try {
				Integer.parseInt(pmid);
				Resource pmResource = model.createResource(Utils.IDENTIFIERS_ORG_URL + "/pubmed/" + pmid);
				pmResource.addProperty(RDF.type, Wp.PublicationReference);
				pmResource.addProperty(DC.source, fullName);
				pmResource.addLiteral(DCTerms.identifier, pmid);
				pmResource.addProperty(FOAF.page, model.createResource("http://www.ncbi.nlm.nih.gov/pubmed/" + pmid));
				pmResource.addProperty(DCTerms.isPartOf, resource);
				resource.addProperty(DCTerms.references, pmResource);
				resource.addProperty(CITO.cites, pmResource);
				this.pwyRes.addProperty(CITO.cites, pmResource);
				if (this.bridgedbPublicationXrefConvertor.isEnabled()) {
					this.bridgedbPublicationXrefConvertor.convertPublicationXref(pmid, model, pmResource);
				}
			} catch (Exception e) {} // not an integer
		} else if ("DOI".equals(fullName)) {
			Resource doiResource = model.createResource("https://doi.org/" + citationXref.getId().trim());
			doiResource.addProperty(RDF.type, Wp.PublicationReference);
			doiResource.addProperty(DC.source, fullName);
			doiResource.addProperty(FOAF.page, doiResource);
			doiResource.addProperty(DCTerms.isPartOf, resource);
			resource.addProperty(DCTerms.references, doiResource);
			resource.addProperty(CITO.cites, doiResource);
			this.pwyRes.addProperty(CITO.cites, doiResource);
		} else if ("ISBN".equals(fullName)) {
			String isbn = citationXref.getId().replaceAll("[- ]", "");
			Resource isbnResource = model.createResource(Utils.IDENTIFIERS_ORG_URL + "/isbn/" + isbn);
			isbnResource.addProperty(RDF.type, Wp.PublicationReference);
			isbnResource.addProperty(DC.source, fullName);
			isbnResource.addLiteral(DCTerms.identifier, isbn);
			isbnResource.addProperty(FOAF.page, isbnResource);
			isbnResource.addProperty(DCTerms.isPartOf, resource);
			resource.addProperty(DCTerms.references, isbnResource);
			resource.addProperty(CITO.cites, isbnResource);
			this.pwyRes.addProperty(CITO.cites, isbnResource);
		} else if ("URL".equals(fullName)) {
			String url = citationXref.getId().trim();
			if (url.startsWith("http")) {
				Resource urlResource = model.createResource(url);
				urlResource.addProperty(RDF.type, Wp.PublicationReference);
				urlResource.addProperty(DC.source, fullName);
				urlResource.addProperty(FOAF.page, urlResource);
				urlResource.addProperty(DCTerms.isPartOf, resource);
				resource.addProperty(DCTerms.references, urlResource);
				resource.addProperty(CITO.cites, urlResource);
				this.pwyRes.addProperty(CITO.cites, urlResource);
			}
		}
	}

}
