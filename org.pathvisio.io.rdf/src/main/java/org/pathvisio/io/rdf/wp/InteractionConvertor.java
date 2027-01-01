// Copyright 2015 BiGCaT Bioinformatics
//           2025 Egon Willighagen <egon.willighagen@gmail.com>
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

import java.util.ArrayList;
import java.util.List;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.DC;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.RDF;
import org.bridgedb.IDMapperStack;
import org.bridgedb.Xref;
import org.pathvisio.io.rdf.ontologies.Wp;
import org.pathvisio.libgpml.model.GraphLink.LinkableTo;
import org.pathvisio.libgpml.model.Group;
import org.pathvisio.libgpml.model.Interaction;
import org.pathvisio.libgpml.model.LineElement.Anchor;
import org.pathvisio.libgpml.model.PathwayElement.CitationRef;
import org.pathvisio.libgpml.model.type.ArrowHeadType;
import org.pathvisio.libgpml.model.type.ObjectType;

/**
 * 
 * @author mkutmon
 * @author ryanmiller
 * @author egonw
 *
 */
public class InteractionConvertor {

	String domainName;
	IDMapperStack mapper;
	Convertor convertor;
	org.pathvisio.io.rdf.wp.plugin.bridgedb.InteractionConvertor bridgedbInteractionConvertor;
	
	protected InteractionConvertor(Convertor convertor, String domainName) {
		this(convertor, domainName, null);
	}
	
	protected InteractionConvertor(Convertor convertor, String domainName, IDMapperStack mapper) {
		this.convertor = convertor;
		this.domainName = domainName;
		this.mapper = mapper;
		this.bridgedbInteractionConvertor = new org.pathvisio.io.rdf.wp.plugin.bridgedb.InteractionConvertor(mapper);
	}

	/**
	 * conversion only WP vocabulary
	 * semantic information about interactions
	 */
	public void convertInteraction(Interaction interaction, Model model, String wpId, String revision) {
		// System.out.println("Interaction: " + interaction.getElementId());
		if(pointingTowardsLine(interaction)) {
			// converted together with the line it is connected to
			return;
		}

		List<Interaction> participatingLines = new ArrayList<Interaction>();
		participatingLines.add(interaction);
		List<Interaction> regLines = new ArrayList<Interaction>();
		findConnectedLines(interaction, participatingLines, regLines);

		ArrowHeadType lt = getInteractionType(participatingLines);
		if (lt == null) {
			System.out.println("WARNING - different line types in one interaction");
			return;
		}
		if (isReversibleInteraction(interaction, participatingLines)) {
			// special case - reversible interaction
			createReversibleInteraction(interaction, model, wpId, revision, regLines);
			return;
		}
		if (participatingLines.size() > 1) {
			for (Interaction l : participatingLines) {
				if (isReversible(l)) {
					System.out.println("WARNING - at least one of the participating lines is reversible, so we cannot resolve the interaction: " + interaction.getElementId());
					return;
				}
			}
		}

		List<Resource> source = new ArrayList<Resource>();
		List<Resource> target = new ArrayList<Resource>();
		for (Interaction l : participatingLines) {
			addParticipant(l.getStartElementRef(), l.getStartArrowHeadType(), source, target);
			addParticipant(l.getEndElementRef(), l.getEndArrowHeadType(), source, target);
		}

		boolean directed = !lt.equals(ArrowHeadType.UNDIRECTED);
		if (directed) {
			// a directed interaction needs both a source and a target. Groups are not supported as participant
			// at this moment
			if (source.size() == 0 || target.size() == 0) return;
		} else if (source.size() == 0 && !isRegulated(regLines) && !hasReferences(participatingLines)) {
			// without participants, only keep an undirected interaction if it is regulated or has a reference
			return;
		}

		String url = this.domainName + "/Pathway/" + wpId + "_r" + revision + "/WP/Interaction/" + interaction.getElementId();
		Resource intRes = model.createResource(url);
		intRes.addProperty(RDF.type, Wp.Interaction);
		if (directed) {
			intRes.addProperty(RDF.type, Wp.DirectedInteraction);
			Resource resLt = getLineTypeResource(lt);
			if (resLt != null) intRes.addProperty(RDF.type, resLt);
		}
		intRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);

		for (Interaction l : participatingLines) {
			intRes.addProperty(Wp.isAbout, model.createResource(this.domainName + "/Pathway/" + wpId + "_r" + revision + "/Interaction/" + l.getElementId()));
			addReferences(l, model, intRes);
		}
		addIdentifier(interaction, model, intRes);

		for (Resource r : source) {
			intRes.addProperty(Wp.participants, r);
			if (directed) intRes.addProperty(Wp.source, r);
			r.addProperty(DCTerms.isPartOf, intRes);
		}
		for (Resource r : target) {
			intRes.addProperty(Wp.participants, r);
			intRes.addProperty(Wp.target, r);
			r.addProperty(DCTerms.isPartOf, intRes);
		}

		for (Interaction l : regLines) {
			if (!isReversible(l)) {
				String regUrl = this.domainName + "/Pathway/" + wpId + "_r" + revision + "/WP/Interaction/" + l.getElementId();
				createRegInt(l, model, wpId, revision, intRes, regUrl);
			} else {
				System.out.println("regulating line is reversible - not allowed " + l.getElementId());
			}
		}
	}

	// adds the data node at one end of a line to the sources or targets, depending on the arrow head
	private void addParticipant(LinkableTo ref, ArrowHeadType arrowHead, List<Resource> source, List<Resource> target) {
		if (ref == null) return;
		Resource res = this.convertor.datanodes.get(ref.getElementId());
		if (res == null) return;
		if (arrowHead.equals(ArrowHeadType.UNDIRECTED)) {
			source.add(res);
		} else {
			target.add(res);
		}
	}

	// checks if at least one of the regulating lines will be converted
	private boolean isRegulated(List<Interaction> regLines) {
		for (Interaction l : regLines) {
			if (!isReversible(l) && getRegulator(l) != null) return true;
		}
		return false;
	}

	// returns the regulator: one end of the line is the anchor, the other end is the regulator
	private Resource getRegulator(Interaction l) {
		if (l.getStartElementRef() == null || l.getEndElementRef() == null) return null;
		LinkableTo regulatorRef = l.getStartElementRef() instanceof Anchor ? l.getEndElementRef() : l.getStartElementRef();
		if (regulatorRef instanceof Group) return this.convertor.complexes.get(regulatorRef.getElementId());
		return this.convertor.datanodes.get(regulatorRef.getElementId());
	}

	// finds the lines that are connected to the anchors of the given interaction
	private void findConnectedLines(Interaction interaction, List<Interaction> participatingLines, List<Interaction> regLines) {
		for (Anchor a : interaction.getAnchors()) {
			// System.out.println("  anchor: " + a.getElementId());
			for (Interaction currLine : this.convertor.pathway.getInteractions()) {
				if (currLine.getObjectType().equals(ObjectType.INTERACTION)) {
					if (currLine.getStartElementRef() != null) {
						if(currLine.getStartElementRef().getElementId().equals(a.getElementId())) {
							if(currLine.getStartArrowHeadType().equals(ArrowHeadType.UNDIRECTED)) {
								if(!participatingLines.contains(currLine)) participatingLines.add(currLine);
							} else {
								if(!regLines.contains(currLine)) regLines.add(currLine);
							}
						} 
					}
					if(currLine.getEndElementRef() != null) {
						if(currLine.getEndElementRef().getElementId().equals(a.getElementId())) {
							if(currLine.getEndArrowHeadType().equals(ArrowHeadType.UNDIRECTED)) {
								if(!participatingLines.contains(currLine)) participatingLines.add(currLine);
							} else {
								if(!regLines.contains(currLine)) regLines.add(currLine);
							}
						}
					}
				}
			}
		}
	}

	private void addIdentifier(Interaction interaction, Model model, Resource intRes) {
		Xref xref = interaction.getXref();
		if (xref != null && xref.getId() != null && xref.getDataSource() != null) {
			if (xref.getId().trim().length() > 0) {
				// add the Dublin Code info
				String xrefid = xref.getId().replace(" ", "_");
				String dataSource = xref.getDataSource().getFullName();
				intRes.addLiteral(DC.source, dataSource);
				intRes.addLiteral(DCTerms.identifier, xrefid);

				if (this.bridgedbInteractionConvertor.isEnabled()) {
					this.bridgedbInteractionConvertor.convertInteraction(interaction, model, intRes);
				}
			}
		}
	}

	private void addReferences(Interaction interaction, Model model, Resource intRes) {
		for (CitationRef ref : interaction.getCitationRefs()) {
			Xref citationXref = ref.getCitation().getXref();
			if (isSupportedReference(citationXref)) this.convertor.addCitation(model, intRes, citationXref);
		}
	}

	// checks if at least one of the lines has a reference that will be converted
	private static boolean hasReferences(List<Interaction> lines) {
		for (Interaction l : lines) {
			for (CitationRef ref : l.getCitationRefs()) {
				if (isSupportedReference(ref.getCitation().getXref())) return true;
			}
		}
		return false;
	}

	private static boolean isSupportedReference(Xref xref) {
		if (xref == null || xref.getDataSource() == null) return false;
		String fullName = xref.getDataSource().getFullName();
		return "PubMed".equals(fullName) || "DOI".equals(fullName) || "ISBN".equals(fullName) || "URL".equals(fullName);
	}

	private void createReversibleInteraction(Interaction l, Model model, String wpId, String revision, List<Interaction> regLines) {
		Resource resStart1 = this.convertor.datanodes.get(l.getStartElementRef().getElementId());
		Resource resEnd1 = this.convertor.datanodes.get(l.getEndElementRef().getElementId());
		Resource gpmlRes = model.createResource(this.domainName + "/Pathway/" + wpId + "_r" + revision + "/Interaction/" + l.getElementId());

		String url = this.domainName + "/Pathway/" + wpId + "_r" + revision + "/WP/Interaction/" + l.getElementId() + "_1";
		Resource intRes = model.createResource(url);
		intRes.addProperty(RDF.type, Wp.Interaction);
		intRes.addProperty(RDF.type, Wp.DirectedInteraction);
		Resource lineType = getLineTypeResource(l.getEndArrowHeadType());
		if(lineType != null) intRes.addProperty(RDF.type, lineType);
		intRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);
		intRes.addProperty(Wp.isAbout, gpmlRes);
		intRes.addProperty(Wp.participants, resStart1);
		intRes.addProperty(Wp.source, resStart1);
		resStart1.addProperty(DCTerms.isPartOf, intRes);
		intRes.addProperty(Wp.participants, resEnd1);
		intRes.addProperty(Wp.target, resEnd1);
		resEnd1.addProperty(DCTerms.isPartOf, intRes);

		String url2 = this.domainName + "/Pathway/" + wpId + "_r" + revision + "/WP/Interaction/" + l.getElementId() + "_2";
		Resource intRes2 = model.createResource(url2);
		intRes2.addProperty(RDF.type, Wp.Interaction);
		intRes2.addProperty(RDF.type, Wp.DirectedInteraction);
		Resource lineType2 = getLineTypeResource(l.getStartArrowHeadType());
		if(lineType2 != null) intRes2.addProperty(RDF.type, lineType2);
		intRes2.addProperty(DCTerms.isPartOf, convertor.pwyRes);
		intRes2.addProperty(Wp.isAbout, gpmlRes);
		intRes2.addProperty(Wp.participants, resStart1);
		intRes2.addProperty(Wp.target, resStart1);
		resStart1.addProperty(DCTerms.isPartOf, intRes2);
		intRes2.addProperty(Wp.participants, resEnd1);
		intRes2.addProperty(Wp.source, resEnd1);
		resEnd1.addProperty(DCTerms.isPartOf, intRes2);

		// the identifier and the references are about both directions
		addIdentifier(l, model, intRes);
		addIdentifier(l, model, intRes2);
		addReferences(l, model, intRes);
		addReferences(l, model, intRes2);

		for(Interaction regLine : regLines) {
			if(!isReversible(regLine)) {
				String regUrl = this.domainName + "/Pathway/" + wpId + "_r" + revision + "/WP/Interaction/" + regLine.getElementId();
				createRegInt(regLine, model, wpId, revision, intRes, regUrl + "_1");
				createRegInt(regLine, model, wpId, revision, intRes2, regUrl + "_2");
			} else {
				System.out.println("regulating line is reversible - not allowed " + regLine.getElementId());
			}
		}
	}

	private void createRegInt(Interaction l, Model model, String wpId, String revision, Resource parentInt, String regUrl) {
		Resource regulator = getRegulator(l);
		if(regulator != null) {
			ArrowHeadType lt = l.getStartArrowHeadType();
			if(lt.equals(ArrowHeadType.UNDIRECTED)) {
				lt = l.getEndArrowHeadType();
			}

			Resource regIntRes = model.createResource(regUrl);
			regIntRes.addProperty(RDF.type, Wp.Interaction);
			regIntRes.addProperty(RDF.type, Wp.DirectedInteraction);
			Resource lineType = getLineTypeResource(lt);
			if(lineType != null) {
				regIntRes.addProperty(RDF.type, lineType);
			}
			regIntRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);
			regIntRes.addProperty(Wp.isAbout, model.createResource(this.domainName + "/Pathway/" + wpId + "_r" + revision + "/Interaction/" + l.getElementId()));
			regIntRes.addProperty(Wp.participants, parentInt);
			regIntRes.addProperty(Wp.participants, regulator);
			regIntRes.addProperty(Wp.source, regulator);
			regIntRes.addProperty(Wp.target, parentInt);
			regulator.addProperty(DCTerms.isPartOf, regIntRes);
			addIdentifier(l, model, regIntRes);
			addReferences(l, model, regIntRes);
		}
	}

	private static Resource getLineTypeResource(ArrowHeadType lt) {
		if (lt.equals(ArrowHeadType.BINDING)) return Wp.Binding;
		if (lt.equals(ArrowHeadType.CATALYSIS)) return Wp.Catalysis;
		if (lt.equals(ArrowHeadType.CONVERSION)) return Wp.Conversion;
		if (lt.equals(ArrowHeadType.INHIBITION)) return Wp.Inhibition;
		if (lt.equals(ArrowHeadType.STIMULATION)) return Wp.Stimulation;
		if (lt.equals(ArrowHeadType.TRANSLOCATION)) return Wp.Translocation;
		if (lt.equals(ArrowHeadType.TRANSCRIPTION_TRANSLATION)) return Wp.TranscriptionTranslation;
		return null;
	}

	// checks if line is reversible
	private static boolean isReversible(Interaction e) {
		return !e.getStartArrowHeadType().equals(ArrowHeadType.UNDIRECTED) &&
			!e.getEndArrowHeadType().equals(ArrowHeadType.UNDIRECTED);
	}

	// checks if this is a single reversible line between two data nodes, which is split into two directions
	private boolean isReversibleInteraction(Interaction interaction, List<Interaction> participatingLines) {
		return participatingLines.size() == 1 && isReversible(interaction) &&
			interaction.getStartElementRef() != null && interaction.getEndElementRef() != null &&
			this.convertor.datanodes.get(interaction.getStartElementRef().getElementId()) != null &&
			this.convertor.datanodes.get(interaction.getEndElementRef().getElementId()) != null;
	}

	// check if line is pointing towards another line - will be handled with baseline
	private boolean pointingTowardsLine(Interaction interaction) {
		return interaction.getStartElementRef() instanceof Anchor || interaction.getEndElementRef() instanceof Anchor;
	}

	private static ArrowHeadType getInteractionType(List<Interaction> participatingLines) {
		List<ArrowHeadType> lineTypes = new ArrayList<ArrowHeadType>();
		for(Interaction l : participatingLines) {
			if(!l.getStartArrowHeadType().equals(ArrowHeadType.UNDIRECTED)) {
				if(!lineTypes.contains(l.getStartArrowHeadType())) lineTypes.add(l.getStartArrowHeadType());
			}
			if(!l.getEndArrowHeadType().equals(ArrowHeadType.UNDIRECTED)) {
				if(!lineTypes.contains(l.getEndArrowHeadType())) lineTypes.add(l.getEndArrowHeadType());
			}
		}
		if(lineTypes.size() > 1) {
			return null;
		} else if (lineTypes.size() == 1) {
			return lineTypes.get(0);
		} else {
			return ArrowHeadType.UNDIRECTED;
		}
	}

}
