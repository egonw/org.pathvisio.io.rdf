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
package org.pathvisio.io.rdf.gpml;

import java.util.List;
import java.util.Map;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.RDFS;
import org.bridgedb.IDMapperStack;
import org.pathvisio.io.rdf.ontologies.Gpml;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.libgpml.model.DataNode;
import org.pathvisio.libgpml.model.GraphicalLine;
import org.pathvisio.libgpml.model.Group;
import org.pathvisio.libgpml.model.Interaction;
import org.pathvisio.libgpml.model.Label;
import org.pathvisio.libgpml.model.LineElement.Anchor;
import org.pathvisio.libgpml.model.Pathway;
import org.pathvisio.libgpml.model.PathwayModel;
import org.pathvisio.libgpml.model.Shape;

/**
 * Tool to convert a {@link Pathway} model into a Jena RDF model.
 */
public class Convertor {

	PathwayModel pathway;
	DataNodeConvertor dataNodeConvertor;
	LabelConvertor labelConvertor;
	ShapeConvertor shapeConvertor;
	InteractionConvertor interactionConvertor;
	GraphicalLineConvertor graphicalLineConvertor;
	GroupConvertor groupConvertor;

	// cached things
	String domainName;
	Resource pwyRes;
	Map<String, Resource> datanodes;

	public Convertor(PathwayModel pathway) {
		this(pathway, Utils.WP_RDF_URL);
	}

	public Convertor(PathwayModel pathway, String domainName) {
		this.pathway = pathway;
		this.domainName = domainName;
		dataNodeConvertor = new DataNodeConvertor(this, domainName);
		labelConvertor = new LabelConvertor(this);
		shapeConvertor = new ShapeConvertor(this);
		interactionConvertor = new InteractionConvertor(this);
		graphicalLineConvertor = new GraphicalLineConvertor(this);
		groupConvertor = new GroupConvertor(this);
	}

	public Convertor(PathwayModel pathway, String domainName, IDMapperStack mapper) {
		this(pathway, domainName);
	}
	
	public Model asRDF() {
		Model model = ModelFactory.createDefaultModel();

		// pathway
		pwyRes = generatePathwayResource(pathway.getPathway(), model);
		generateDataNodeResources(pathway.getDataNodes(), model);
		generateLabelResources(pathway.getLabels(), model);
		generateShapeResources(pathway.getShapes(), model);
		generateInteractionResources(pathway.getInteractions(), model);
		generateGraphicalLineResources(pathway.getGraphicalLines(), model);
		generateGroupResources(pathway.getGroups(), model);
		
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

	private void generateGraphicalLineResources(List<GraphicalLine> graphicalLines, Model model) {
		String wpId = this.pathway.getPathway().getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getPathway().getVersion());

		for (GraphicalLine graphicalLine : graphicalLines) {
			graphicalLineConvertor.convertGraphicalLine(graphicalLine, model, wpId, revision);
		}
	}

	private void generateLabelResources(List<Label> labels, Model model) {
		String wpId = this.pathway.getPathway().getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getPathway().getVersion());

		for (Label label : labels) {
			labelConvertor.convertLabel(label, model, wpId, revision);
		}
	}

	private void generateShapeResources(List<Shape> shapes, Model model) {
		String wpId = this.pathway.getPathway().getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getPathway().getVersion());

		for (Shape shape : shapes) {
			shapeConvertor.convertShape(shape, model, wpId, revision);
		}
	}

	private void generateDataNodeResources(List<DataNode> dataNodes, Model model) {
		String wpId = this.pathway.getPathway().getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getPathway().getVersion());

		for (DataNode node : dataNodes) {
			dataNodeConvertor.convertDataNode(node, model, wpId, revision);
		}
	}

	private Resource generatePathwayResource(Pathway pathway, Model model) {
		String wpId = pathway.getXref().getId();
		String revision = Utils.getRevisionFromVersion(wpId, pathway.getVersion());

		Resource pwyRes = model.createResource(this.domainName + "/Pathway/" + wpId + "_r" + revision);
		pwyRes.addProperty(RDFS.seeAlso, model.createResource("https://www.wikipathways.org/instance/" + wpId + "_r" + revision));

		// FIXME: 
		//if (tags.contains("Curation:AnalysisCollection")) {
		//	pwyRes.addProperty(RDFS.seeAlso, model.createResource("https://scholia.toolforge.org/wikipathways/" + wpId));
		//}

		// Required Attributes
		pwyRes.addLiteral(Gpml.ORGANISM, pathway.getOrganism());
		pwyRes.addLiteral(Gpml.BOARD_HEIGHT, pathway.getBoardHeight());
		pwyRes.addLiteral(Gpml.BOARD_WIDTH, pathway.getBoardWidth());
		pwyRes.addLiteral(Gpml.NAME, pathway.getTitle());
		
		// Optional Attributes
		if(pathway.getVersion() != null) pwyRes.addLiteral(Gpml.VERSION, pathway.getVersion());
		// FIXME: if(p.getCopyright() != null) pwyRes.addLiteral(Gpml.LICENSE, p.getCopyright());
		// FIXME: if(p.getAuthor() != null) pwyRes.addLiteral(Gpml.AUTHOR, p.getAuthor());
		// FIXME: if(p.getEmail() != null) pwyRes.addLiteral(Gpml.EMAIL, p.getEmail());
		// FIXME: if(p.getMaintainer() != null) pwyRes.addLiteral(Gpml.MAINTAINER, p.getMaintainer());
		// FIXME: if(p.getLastModified() != null) pwyRes.addLiteral(Gpml.LAST_MODIFIED, p.getLastModified());
		// FIXME: if(p.getMapInfoDataSource() != null) pwyRes.addLiteral(Gpml.DATA_SOURCE, p.getMapInfoDataSource());
		
		// FIXME:
		//for(String s : p.getBiopaxRefs()) {
		//	pwyRes.addLiteral(Gpml.BIOPAX_REF, s);
		//}
		return pwyRes;
	}

}
