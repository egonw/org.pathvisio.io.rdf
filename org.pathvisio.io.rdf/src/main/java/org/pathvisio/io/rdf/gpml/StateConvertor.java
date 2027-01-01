/* Copyright 2015 Martina Kutmon
 *                Ryan Miller
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.pathvisio.io.rdf.gpml;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.RDF;
import org.bridgedb.Xref;
import org.pathvisio.io.rdf.ontologies.Gpml;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.libgpml.model.DataNode.State;
import org.pathvisio.libgpml.model.GPML2013aFormatAbstract;
import org.pathvisio.libgpml.model.PathwayElement.AnnotationRef;
import org.pathvisio.libgpml.model.PathwayElement.Comment;
import org.pathvisio.libgpml.model.type.LineStyleType;
import org.pathvisio.libgpml.model.type.StateType;
import org.pathvisio.libgpml.util.XrefUtils;

/**
 * 
 * @author mkutmon
 * @author ryanmiller
 *
 */
public class StateConvertor {

	Convertor convertor;
	CommentConvertor commentConvertor;
	PublicationXrefConvertor publicationXrefConvertor;

	protected StateConvertor(Convertor convertor) {
		this.commentConvertor = new CommentConvertor(convertor);
		this.publicationXrefConvertor = new PublicationXrefConvertor(convertor);
		this.convertor = convertor;
	}

	/**
	 * conversion only GPML vocabulary
	 */
	public void convertState(State elem, Model model, String wpId, String revision) {
		Resource stateRes = model.createResource(convertor.pwyRes.getURI() + "/State/" + elem.getElementId());

		stateRes.addProperty(RDF.type, Gpml.STATE);

		convertor.pwyRes.addProperty(Gpml.HAS_STATE, stateRes);
		stateRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);

		stateRes.addLiteral(Gpml.LINE_THICKNESS, elem.getBorderWidth());
		stateRes.addLiteral(Gpml.GRAPH_ID, elem.getElementId());
		stateRes.addLiteral(Gpml.COLOR, Utils.colorToHex(elem.getBorderColor()));
		stateRes.addLiteral(Gpml.HEIGHT, elem.getHeight());
		stateRes.addLiteral(Gpml.LINE_STYLE, elem.getBorderStyle() != LineStyleType.DASHED ? "Solid" : "Broken");
		String dataNodeId = elem.getDataNode().getElementId();
		stateRes.addLiteral(Gpml.GRAPH_REF, dataNodeId);
		stateRes.addProperty(Gpml.STATE_OF, model.createResource(convertor.pwyRes.getURI() + "/DataNode/" + dataNodeId));
		stateRes.addLiteral(Gpml.TEXTLABEL, elem.getTextLabel() != null ? elem.getTextLabel() : "");
		stateRes.addLiteral(Gpml.REL_X, elem.getRelX());
		stateRes.addLiteral(Gpml.REL_Y, elem.getRelY());
		stateRes.addLiteral(Gpml.WIDTH, elem.getWidth());
		stateRes.addLiteral(Gpml.FILL_COLOR, Utils.fillColorToHex(elem.getFillColor()));
		stateRes.addLiteral(Gpml.ZORDER, elem.getZOrder());
		if (elem.getShapeType() != null)
			stateRes.addLiteral(Gpml.SHAPE_TYPE, elem.getShapeType().getName());
		// the type "Unknown" of GPML2013a is called "Undefined" in libGPML
		stateRes.addLiteral(Gpml.STATE_TYPE, elem.getType() == StateType.UNDEFINED ? "Unknown" : elem.getType().getName());

		Xref xref = elem.getXref();
		// the PhosphoSitePlus identifier comes from the comment: see getAnnotationComments()
		if (xref != null && xref.getId() != null && xref.getDataSource() != null && !isSiteGroup(xref)) {
			stateRes.addLiteral(Gpml.XREF_ID, xref.getId());
			stateRes.addLiteral(Gpml.XREF_DATASOURCE, xref.getDataSource().getFullName());
		}

		for (Comment c : elem.getComments()) {
			commentConvertor.parseCommentGpml(c, model, stateRes);
		}
		for (String annotationComment : getAnnotationComments(elem)) {
			commentConvertor.parseCommentGpml(elem.new Comment(annotationComment, null), model, stateRes);
		}

		publicationXrefConvertor.convertPublicationXrefs(elem, model, stateRes);
	}

	private static boolean isSiteGroup(Xref xref) {
		return GPML2013aFormatAbstract.SITEGRPID_DB.equalsIgnoreCase(XrefUtils.getXrefDataSourceStr(xref.getDataSource()));
	}

	/**
	 * libGPML replaces comments like "parentid=P19419; position=ser389; ptm=p; direction=u" by annotations. This
	 * returns the comments again, like GPML2013aWriter.convertStateRefToComments() in libGPML does. But unlike that
	 * method, this starts a new comment when a type is repeated, because a state can have more than one.
	 */
	private static List<String> getAnnotationComments(State state) {
		List<Map<String, String>> comments = new ArrayList<Map<String, String>>();
		for (AnnotationRef annotationRef : state.getAnnotationRefs()) {
			String value = annotationRef.getAnnotation().getValue();
			String type = annotationRef.getAnnotation().getType().getName();
			for (Map.Entry<String, List<String>> ptm : GPML2013aFormatAbstract.STATE_PTM_MAP.entrySet()) {
				if (ptm.getValue().get(0).equals(annotationRef.getAnnotation().getValue())) {
					value = ptm.getKey();
					type = GPML2013aFormatAbstract.PTM;
				}
			}
			for (Map.Entry<String, List<String>> direction : GPML2013aFormatAbstract.STATE_DIRECTION_MAP.entrySet()) {
				if (direction.getValue().get(0).equals(annotationRef.getAnnotation().getValue())) {
					value = direction.getKey();
					type = GPML2013aFormatAbstract.DIRECTION;
				}
			}
			if (comments.isEmpty() || comments.get(comments.size() - 1).containsKey(type)) {
				comments.add(new LinkedHashMap<String, String>());
			}
			comments.get(comments.size() - 1).put(type, value);
		}

		// libGPML only keeps the PhosphoSitePlus identifier of the last comment, as the xref of the state
		String siteGroup = null;
		if (state.getXref() != null && state.getXref().getDataSource() != null && isSiteGroup(state.getXref())) {
			siteGroup = GPML2013aFormatAbstract.SITEGRPID + "=" + state.getXref().getId();
			if (comments.isEmpty()) comments.add(new LinkedHashMap<String, String>());
		}

		List<String> texts = new ArrayList<String>();
		for (int i = 0; i < comments.size(); i++) {
			List<String> parts = new ArrayList<String>();
			boolean addSiteGroup = siteGroup != null && i == comments.size() - 1;
			for (Map.Entry<String, String> part : comments.get(i).entrySet()) {
				if (addSiteGroup && (GPML2013aFormatAbstract.PTM.equals(part.getKey())
						|| GPML2013aFormatAbstract.DIRECTION.equals(part.getKey()))) {
					parts.add(siteGroup); // as in the GPML: before the ptm and direction
					addSiteGroup = false;
				}
				parts.add(part.getKey() + "=" + part.getValue());
			}
			if (addSiteGroup) parts.add(siteGroup);
			texts.add(String.join("; ", parts));
		}
		return texts;
	}

}
