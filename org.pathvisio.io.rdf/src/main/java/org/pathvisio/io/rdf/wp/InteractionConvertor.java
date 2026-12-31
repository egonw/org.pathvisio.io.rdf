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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.DC;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.RDF;
import org.bridgedb.IDMapperStack;
import org.bridgedb.Xref;
import org.pathvisio.io.rdf.ontologies.Wp;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.libgpml.model.DataNode;
import org.pathvisio.libgpml.model.GraphLink.LinkableTo;
import org.pathvisio.libgpml.model.Group;
import org.pathvisio.libgpml.model.Interaction;
import org.pathvisio.libgpml.model.LineElement.Anchor;
import org.pathvisio.libgpml.model.PathwayElement.CitationRef;
import org.pathvisio.libgpml.model.PathwayObject;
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

	enum types {
		SOURCE,
		TARGET,
		OTHER
	}
	
	/**
	 * conversion only WP vocabulary
	 * semantic information about interactions
	 */
	public void convertInteraction(Interaction interaction, Model model, String wpId, String revision) {
		// System.out.println("Interaction: " + interaction.getElementId());
		if(pointingTowardsLine(interaction)) {
			System.out.println("pointing towards line. ignoring this interaction");
		} else if (regulatesReversibleInteraction(interaction)) {
			// converted together with the reversible interaction
		} else {
			List<Interaction> participatingLines = new ArrayList<Interaction>();
			participatingLines.add(interaction);
			// TODO: also use the other lines found by findConnectedLines()

			ArrowHeadType lt = getInteractionType(participatingLines);
			// System.out.println("  line type: " + lt);
			if (lt == null) {
				System.out.println("WARNING - different line types in one interaction");
			} else if (isReversibleInteraction(interaction)) {
				// special case - reversible interaction
				createReversibleInteraction(interaction, model, wpId, revision);
			} else {
				Resource intRes = createResource(model, wpId, revision, interaction);
				String gpmlURL = this.domainName + "/Pathway/" + wpId + "_r" + revision
						+ "/Interaction/" + interaction.getElementId();
				Resource gpmlRes = model.createResource(gpmlURL);
				Map<types, List<PathwayObject>> participants = getParticipants(intRes, participatingLines, lt);
				int datanodeCount = getDataNodeCount(participants, ObjectType.DATANODE);
				// System.out.println("  node count: " + datanodeCount);
				int groupCount = getDataNodeCount(participants, ObjectType.GROUP);
				// System.out.println("  group count: " + groupCount);
				boolean addReferences = false;
				if (groupCount > 0) {
					// totally unsupported at this moment
				} else if (lt.equals(ArrowHeadType.CATALYSIS)) {
					if (datanodeCount > 0) {
						intRes.addProperty(RDF.type, Wp.DirectedInteraction);
						intRes.addProperty(RDF.type, Wp.Catalysis);
						intRes.addProperty(RDF.type, Wp.Interaction);
						intRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);
						intRes.addProperty(Wp.isAbout, gpmlRes);
						for (PathwayObject node : participants.get(types.SOURCE)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							if (nodeRes != null) {
								intRes.addProperty(Wp.source, nodeRes);
								intRes.addProperty(Wp.participants, nodeRes);
								nodeRes.addProperty(DCTerms.isPartOf, intRes);
								addReferences = true;
							}
						}
						for (PathwayObject node : participants.get(types.TARGET)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							if (nodeRes != null) {
								intRes.addProperty(Wp.target, nodeRes);
								intRes.addProperty(Wp.participants, nodeRes);
								nodeRes.addProperty(DCTerms.isPartOf, intRes);
								addReferences = true;
							}
						}
						for (PathwayObject node : participants.get(types.OTHER)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							if (nodeRes != null) {
								intRes.addProperty(Wp.participants, nodeRes);
								nodeRes.addProperty(DCTerms.isPartOf, intRes);
								addReferences = true;
							}
						}
					}
				} else if (lt.equals(ArrowHeadType.BINDING) ||
						   lt.equals(ArrowHeadType.CONVERSION) ||
						   lt.equals(ArrowHeadType.DIRECTED) ||
						   lt.equals(ArrowHeadType.INHIBITION) ||
						   lt.equals(ArrowHeadType.STIMULATION) ||
						   lt.equals(ArrowHeadType.TRANSLOCATION) ||
						   lt.equals(ArrowHeadType.TRANSCRIPTION_TRANSLATION)) {
					if (datanodeCount > 0) {
						intRes.addProperty(RDF.type, Wp.Interaction);
						intRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);
						intRes.addProperty(RDF.type, Wp.DirectedInteraction);
						intRes.addProperty(Wp.isAbout, gpmlRes);
						if (lt.equals(ArrowHeadType.BINDING)) intRes.addProperty(RDF.type, Wp.Binding);
						if (lt.equals(ArrowHeadType.CONVERSION)) intRes.addProperty(RDF.type, Wp.Conversion);
						if (lt.equals(ArrowHeadType.INHIBITION)) intRes.addProperty(RDF.type, Wp.Inhibition);
						if (lt.equals(ArrowHeadType.STIMULATION)) intRes.addProperty(RDF.type, Wp.Stimulation);
						if (lt.equals(ArrowHeadType.TRANSLOCATION)) intRes.addProperty(RDF.type, Wp.Translocation);
						if (lt.equals(ArrowHeadType.TRANSCRIPTION_TRANSLATION)) intRes.addProperty(RDF.type, Wp.TranscriptionTranslation);
						for (PathwayObject node : participants.get(types.SOURCE)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							if (nodeRes != null) {
								intRes.addProperty(Wp.source, nodeRes);
								intRes.addProperty(Wp.participants, nodeRes);
								nodeRes.addProperty(DCTerms.isPartOf, intRes);
								addReferences = true;
							}
						}
						for (PathwayObject node : participants.get(types.TARGET)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							if (nodeRes != null) {
								intRes.addProperty(Wp.target, nodeRes);
								intRes.addProperty(Wp.participants, nodeRes);
								nodeRes.addProperty(DCTerms.isPartOf, intRes);
								addReferences = true;
							}
						}
						for (PathwayObject node : participants.get(types.OTHER)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							if (nodeRes != null) {
								intRes.addProperty(Wp.participants, nodeRes);
								nodeRes.addProperty(DCTerms.isPartOf, intRes);
								addReferences = true;
							}
						}
					}
				} else if (lt.equals(ArrowHeadType.UNDIRECTED)) {
					if (datanodeCount > 0) {
						intRes.addProperty(RDF.type, Wp.Interaction);
						intRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);
						intRes.addProperty(Wp.isAbout, gpmlRes);
						for (PathwayObject node : participants.get(types.SOURCE)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							intRes.addProperty(Wp.participants, nodeRes);
							nodeRes.addProperty(DCTerms.isPartOf, intRes);
							addReferences = true;
						}
						for (PathwayObject node : participants.get(types.TARGET)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							intRes.addProperty(Wp.participants, nodeRes);
							nodeRes.addProperty(DCTerms.isPartOf, intRes);
							addReferences = true;
						}
						for (PathwayObject node : participants.get(types.OTHER)) {
							Resource nodeRes = getResourceForID(model, wpId, revision, node.getElementId());
							if (nodeRes != null) {
								intRes.addProperty(Wp.participants, nodeRes);
								nodeRes.addProperty(DCTerms.isPartOf, intRes);
								addReferences = true;
							}
						}
					}
				}

				if (addReferences) {
					addIdentifier(interaction, model, intRes);
					addReferences(interaction, model, intRes);
				}
			}
		}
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
			String fullName = citationXref.getDataSource().getFullName();
			if ("PubMed".equals(fullName) || "DOI".equals(fullName)) {
				this.convertor.addCitation(model, intRes, citationXref);
			}
		}
	}

	private void createReversibleInteraction(Interaction l, Model model, String wpId, String revision) {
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

		List<Interaction> regLines = new ArrayList<Interaction>();
		findConnectedLines(l, new ArrayList<Interaction>(), regLines);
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
		if(l.getStartElementRef() != null && l.getEndElementRef() != null) {
			// one end is the anchor, the other end is the regulator
			LinkableTo regulatorRef = l.getStartElementRef() instanceof Anchor ? l.getEndElementRef() : l.getStartElementRef();
			Resource regulator = this.convertor.datanodes.get(regulatorRef.getElementId());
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
	private boolean isReversibleInteraction(Interaction interaction) {
		List<Interaction> participatingLines = new ArrayList<Interaction>();
		participatingLines.add(interaction);
		findConnectedLines(interaction, participatingLines, new ArrayList<Interaction>());
		return participatingLines.size() == 1 && isReversible(interaction) &&
			getInteractionType(participatingLines) != null &&
			interaction.getStartElementRef() != null && interaction.getEndElementRef() != null &&
			this.convertor.datanodes.get(interaction.getStartElementRef().getElementId()) != null &&
			this.convertor.datanodes.get(interaction.getEndElementRef().getElementId()) != null;
	}

	// checks if the line is connected to an anchor of a reversible interaction
	private boolean regulatesReversibleInteraction(Interaction line) {
		for (LinkableTo ref : new LinkableTo[] { line.getStartElementRef(), line.getEndElementRef() }) {
			if (ref instanceof Anchor) {
				Interaction interaction = getInteractionWithAnchor((Anchor)ref);
				if (interaction != null && isReversibleInteraction(interaction)) return true;
			}
		}
		return false;
	}

	private int getDataNodeCount(Map<types, List<PathwayObject>> participants, ObjectType objectType) {
		int count = 0;
		for (PathwayObject node : participants.get(types.SOURCE))
			if (node.getObjectType() == objectType) count++; 
		for (PathwayObject node : participants.get(types.TARGET))
			if (node.getObjectType() == objectType) count++;
		for (PathwayObject node : participants.get(types.OTHER))
			if (node.getObjectType() == objectType) count++;
		return count;
	}

	private Resource createResource(Model model, String wpId, String revision, Interaction interaction) {
		String url = this.domainName + "/Pathway/" + wpId + "_r" + revision
				+ "/WP/Interaction/" + interaction.getElementId();
		return model.createResource(url);
	}

	private Resource getResourceForID(Model model, String wpId, String revision, String elementId) {
		Resource res = this.convertor.datanodes.get(elementId);
		if (res != null) return res;
		// maybe an interaction?
		for (Interaction interaction : convertor.pathway.getInteractions()) {
			if (interaction.getElementId().equals(elementId)) {
				return createResource(model, wpId, revision, interaction);
			}
		}
		return null;
	}

	private Map<types, List<PathwayObject>> getParticipants(Resource intRes, List<Interaction> participatingLines, ArrowHeadType overallType) {
		List<PathwayObject> sources = new ArrayList<>();
		List<PathwayObject> targets = new ArrayList<>();
		List<PathwayObject> others = new ArrayList<>();
		// System.out.println("  overall type: " + overallType);
		for(Interaction interaction : participatingLines) {
			// System.out.println("  line: " + interaction.getElementId());
			LinkableTo start = interaction.getStartElementRef();
			if (start != null) {
				// System.out.println("    start: " + start.getElementId());
				PathwayObject pwObj = convertor.pathway.getPathwayObject(start.getElementId());
				// System.out.println("      type: " + pwObj.getObjectType());
				if (pwObj instanceof Group || pwObj instanceof DataNode || pwObj instanceof Interaction) {
					// System.out.println("      node: " + pwObj);
					if (overallType == ArrowHeadType.UNDIRECTED) {
						// System.out.println("      other: " + start.getElementId());
						// everything is just other
						others.add(pwObj);
					} else {
						if (interaction.getStartArrowHeadType() == ArrowHeadType.UNDIRECTED) {
							// System.out.println("      source: " + start.getElementId());
							// the node is source
							sources.add(pwObj);
						} else {
							// System.out.println("      target: " + start.getElementId());
							// the node is target
							targets.add(pwObj);
						}
					}
				}
			}
			LinkableTo end = interaction.getEndElementRef();
			if (end != null) {
				// System.out.println("    end: " + end.getElementId());
				PathwayObject pwObj = convertor.pathway.getPathwayObject(end.getElementId());
				// System.out.println("      type: " + pwObj.getObjectType());
				if (pwObj instanceof Anchor) {
					Interaction targetInternation = getInteractionWithAnchor((Anchor)pwObj);
					if (targetInternation != null) {
						// System.out.println("      node: " + targetInternation);
						if (overallType == ArrowHeadType.UNDIRECTED) {
							// System.out.println("      other: " + end.getElementId());
							// everything is just other
							others.add(targetInternation);
						} else {
							if (interaction.getStartArrowHeadType() == ArrowHeadType.UNDIRECTED) {
								// System.out.println("      target: " + end.getElementId());
								// the node is target
								targets.add(targetInternation);
							} else {
								// System.out.println("      source: " + end.getElementId());
								// the node is source
								sources.add(targetInternation);
							}
						}
					}
				} else if (pwObj instanceof Group || pwObj instanceof DataNode || pwObj instanceof Interaction) {
					// System.out.println("      node: " + pwObj);
					if (overallType == ArrowHeadType.UNDIRECTED) {
						// System.out.println("      other: " + end.getElementId());
						// everything is just other
						others.add(pwObj);
					} else {
						if (interaction.getStartArrowHeadType() == ArrowHeadType.UNDIRECTED) {
							// System.out.println("      target: " + end.getElementId());
							// the node is target
							targets.add(pwObj);
						} else {
							// System.out.println("      source: " + end.getElementId());
							// the node is source
							sources.add(pwObj);
						}
					}
				}
			}
		}
		Map<types, List<PathwayObject>> participants = new HashMap<>();
		participants.put(types.SOURCE, sources);
		participants.put(types.TARGET, targets);
		participants.put(types.OTHER, others);
		return participants;
	}

	// Returns the Interaction of which the given anchor is part.
	private Interaction getInteractionWithAnchor(Anchor anchor) {
		for (Interaction interaction : convertor.pathway.getInteractions()) {
			if (interaction.hasAnchor(anchor)) return interaction;
		}
		return null;
	}
	
	// check if line is pointing towards another line - will be handled with baseline
	private boolean pointingTowardsLine(Interaction interaction) {
		boolean ignore = false;
		if(interaction.getStartElementRef() != null) {
			PathwayObject elem = this.convertor.pathway.getPathwayObject(interaction.getStartElementRef().getElementId());
			if(elem == null) {
				// TODO: it is an anchor / hopefully? bug?
				// ignore line
				ignore = true;
			}
		}	
		if(interaction.getEndElementRef() != null) {
			PathwayObject elem = this.convertor.pathway.getPathwayObject(interaction.getEndElementRef().getElementId());
			if(elem == null) {
				// TODO: it is an anchor / hopefully? bug?
				// ignore line
				ignore = true;
			}
		}
		return ignore;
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
