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

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.RDF;
import org.pathvisio.io.rdf.ontologies.Gpml;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.libgpml.model.GraphicalLine;
import org.pathvisio.libgpml.model.LineElement.Anchor;
import org.pathvisio.libgpml.model.LineElement.LinePoint;
import org.pathvisio.libgpml.model.PathwayElement.Comment;
import org.pathvisio.libgpml.model.type.LineStyleType;

/**
 * 
 * @author mkutmon
 * @author ryanmiller
 *
 */
public class GraphicalLineConvertor {

	Convertor convertor;
	CommentConvertor commentConvertor;
	PublicationXrefConvertor publicationXrefConvertor;
	PointConvertor pointConvertor;
	AnchorConvertor anchorConvertor;

	protected GraphicalLineConvertor(Convertor convertor) {
		this.commentConvertor = new CommentConvertor(convertor);
		this.publicationXrefConvertor = new PublicationXrefConvertor(convertor);
		this.pointConvertor = new PointConvertor(convertor);
		this.anchorConvertor = new AnchorConvertor(convertor);
		this.convertor = convertor;
	}

	/**
	 * conversion only GPML vocabulary
	 */
	public void convertGraphicalLine(GraphicalLine line, Model model, String wpId, String revision) {
		Resource lineRes = model.createResource(convertor.pwyRes.getURI() + "/GraphicalLine/" + line.getElementId());

		lineRes.addProperty(RDF.type, Gpml.GRAPHICAL_LINE);
		convertor.pwyRes.addProperty(Gpml.HAS_GRAPHICAL_LINE, lineRes);
		lineRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);

		lineRes.addLiteral(Gpml.LINE_THICKNESS, line.getLineWidth());
		lineRes.addLiteral(Gpml.GRAPH_ID, line.getElementId());
		lineRes.addLiteral(Gpml.COLOR, Utils.colorToHex(line.getLineColor()));
		lineRes.addLiteral(Gpml.LINE_STYLE, line.getLineStyle() != LineStyleType.DASHED ? "Solid" : "Broken");
		lineRes.addLiteral(Gpml.ZORDER, line.getZOrder());
		lineRes.addLiteral(Gpml.CONNECTOR_TYPE, line.getConnectorType().getName());

		if(line.getGroupRef() != null) lineRes.addLiteral(Gpml.GROUP_REF, line.getGroupRef().getElementId());

		for(Anchor a : line.getAnchors()) {
			anchorConvertor.convertAnchor(a, model, lineRes, wpId, revision);
		}

		for(LinePoint p : line.getLinePoints()) {
			if(p.equals(line.getStartLinePoint())) {
				pointConvertor.convertPoint(p, model, lineRes, wpId, revision, line.getStartArrowHeadType().getName());
			} else if (p.equals(line.getEndLinePoint())) {
				pointConvertor.convertPoint(p, model, lineRes, wpId, revision, line.getEndArrowHeadType().getName());
			} else {
				pointConvertor.convertPoint(p, model, lineRes, wpId, revision, null);
			}
		}

		for(Comment c : line.getComments()) {
			commentConvertor.parseCommentGpml(c, model, lineRes);
		}

		publicationXrefConvertor.convertPublicationXrefs(line, model, lineRes);
		convertor.elements.put(line, lineRes);
	}

}
