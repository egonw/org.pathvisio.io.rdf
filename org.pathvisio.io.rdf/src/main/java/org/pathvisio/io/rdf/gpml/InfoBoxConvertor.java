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
import org.pathvisio.libgpml.model.GPML2013aFormatAbstract;
import org.pathvisio.libgpml.model.Pathway;

/**
 * 
 * @author mkutmon
 * @author ryanmiller
 *
 */
public class InfoBoxConvertor {

	Convertor convertor;

	protected InfoBoxConvertor(Convertor convertor) {
		this.convertor = convertor;
	}

	/**
	 * conversion only GPML vocabulary
	 */
	public void convertInfoBox(Pathway pathway, Model model) {
		// libGPML has the info box of GPML2013a as dynamic properties of the pathway
		String centerX = pathway.getDynamicProperty(GPML2013aFormatAbstract.INFOBOX_CENTER_X);
		String centerY = pathway.getDynamicProperty(GPML2013aFormatAbstract.INFOBOX_CENTER_Y);
		if (centerX == null || centerY == null) return;

		// a pathway has only one info box, without a GraphId
		Resource infoboxRes = model.createResource(convertor.pwyRes.getURI() + "/InfoBox/infobox");

		infoboxRes.addProperty(RDF.type, Gpml.INFO_BOX);
		infoboxRes.addProperty(DCTerms.isPartOf, convertor.pwyRes);
		convertor.pwyRes.addProperty(Gpml.HAS_INFO_BOX, infoboxRes);

		infoboxRes.addLiteral(Gpml.CENTER_X, Double.parseDouble(centerX));
		infoboxRes.addLiteral(Gpml.CENTER_Y, Double.parseDouble(centerY));
	}

}
