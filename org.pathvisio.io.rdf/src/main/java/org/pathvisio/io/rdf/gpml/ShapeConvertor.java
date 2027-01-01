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
import org.pathvisio.libgpml.model.GPML2013aFormatAbstract;
import org.pathvisio.libgpml.model.PathwayElement.Comment;
import org.pathvisio.libgpml.model.Shape;
import org.pathvisio.libgpml.model.shape.IShape;
import org.pathvisio.libgpml.model.type.LineStyleType;
import org.pathvisio.libgpml.util.ColorUtils;

/**
 * 
 * @author mkutmon
 * @author ryanmiller
 *
 */
public class ShapeConvertor {

	Convertor convertor;
	CommentConvertor commentConvertor;
	PublicationXrefConvertor publicationXrefConvertor;

	protected ShapeConvertor(Convertor convertor) {
		this.commentConvertor = new CommentConvertor(convertor);
		this.publicationXrefConvertor = new PublicationXrefConvertor(convertor);
		this.convertor = convertor;
	}

	/**
	 * conversion only GPML vocabulary
	 */
	public void convertShape(Shape elem, Model model, String wpId, String revision) {
		Resource shapeRes = model.createResource(convertor.pwyRes.getURI() + "/Shape/" + elem.getElementId());

		shapeRes.addProperty(RDF.type, Gpml.SHAPE);
		convertor.pwyRes.addProperty(Gpml.HAS_SHAPE, shapeRes);
		shapeRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);

		shapeRes.addLiteral(Gpml.FONT_STYLE, elem.getFontStyle() ? "Italic" : "Normal");
		shapeRes.addLiteral(Gpml.LINE_THICKNESS, elem.getBorderWidth());
		shapeRes.addLiteral(Gpml.FONT_SIZE, elem.getFontSize());
		shapeRes.addLiteral(Gpml.FONT_NAME, elem.getFontName());
		shapeRes.addLiteral(Gpml.ALIGN, elem.getHAlign().getName());
		shapeRes.addLiteral(Gpml.GRAPH_ID, elem.getElementId());
		if(elem.getGroupRef() != null) shapeRes.addLiteral(Gpml.GROUP_REF, elem.getGroupRef().getElementId());
		shapeRes.addLiteral(Gpml.COLOR, Utils.colorToHex(elem.getBorderColor()));
		shapeRes.addLiteral(Gpml.CENTER_Y, elem.getCenterY());
		shapeRes.addLiteral(Gpml.VALIGN, elem.getVAlign().getName());
		shapeRes.addLiteral(Gpml.FONT_WEIGHT, elem.getFontWeight() ? "Bold" : "Normal");
		shapeRes.addLiteral(Gpml.FONT_DECORATION, elem.getFontDecoration() ? "Underline" : "Normal");
		shapeRes.addLiteral(Gpml.FONT_STRIKETHRU, elem.getFontStrikethru() ? "Strikethru" : "Normal");
		shapeRes.addLiteral(Gpml.HEIGHT, elem.getHeight());
		shapeRes.addLiteral(Gpml.LINE_STYLE, elem.getBorderStyle() != LineStyleType.DASHED ? "Solid" : "Broken");
		shapeRes.addLiteral(Gpml.CENTER_X, elem.getCenterX());
		shapeRes.addLiteral(Gpml.TEXTLABEL, elem.getTextLabel() != null ? elem.getTextLabel() : "");
		shapeRes.addLiteral(Gpml.WIDTH, elem.getWidth());
		if(elem.getFillColor() != null && !ColorUtils.isTransparent(elem.getFillColor())) shapeRes.addLiteral(Gpml.FILL_COLOR, Utils.colorToHex(elem.getFillColor()));
		shapeRes.addLiteral(Gpml.ZORDER, elem.getZOrder());
		if (elem.getShapeType() != null) shapeRes.addLiteral(Gpml.SHAPE_TYPE, getShapeTypeName(elem.getShapeType()));
		shapeRes.addLiteral(Gpml.SHAPE, elem.getRotation());

		for(Comment c : elem.getComments()) {
			commentConvertor.parseCommentGpml(c, model, shapeRes);
		}

		publicationXrefConvertor.convertPublicationXrefs(elem, model, shapeRes);
		convertor.elements.put(elem, shapeRes);
	}

	/**
	 * The name of the shape type as in GPML2013a, from GPML2013aWriter.writeShapeStyleProperty() in libGPML.
	 */
	private static String getShapeTypeName(IShape shapeType) {
		if (GPML2013aFormatAbstract.DEPRECATED_MAP.containsValue(shapeType)) {
			return GPML2013aFormatAbstract.DEPRECATED_MAP.getKey(shapeType);
		}
		String name = shapeType.getName();
		if (GPML2013aFormatAbstract.CELL_CMPNT_MAP.containsKey(shapeType)) {
			name = GPML2013aFormatAbstract.CELL_CMPNT_MAP.get(shapeType).getName();
		}
		String originalName = GPML2013aFormatAbstract.SHAPETYPE_TO_CAMELCASE.getKey(name);
		return originalName != null ? originalName : name;
	}

}
