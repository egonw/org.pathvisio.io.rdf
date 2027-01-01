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
import org.bridgedb.Xref;
import org.pathvisio.io.rdf.ontologies.Gpml;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.libgpml.model.Citation;
import org.pathvisio.libgpml.model.PathwayElement;
import org.pathvisio.libgpml.model.PathwayElement.CitationRef;

/**
 * 
 * @author mkutmon
 * @author ryanmiller
 *
 */
public class PublicationXrefConvertor {

	Convertor convertor;

	protected PublicationXrefConvertor(Convertor convertor) {
		this.convertor = convertor;
	}

	/**
	 * Converts all references of the given element.
	 */
	public void convertPublicationXrefs(PathwayElement elem, Model model, Resource parent) {
		for (CitationRef ref : elem.getCitationRefs()) {
			parent.addLiteral(Gpml.BIOPAX_REF, ref.getCitation().getElementId());
			parsePublicationXrefGpml(ref.getCitation(), parent, model);
		}
	}

	/**
	 * conversion only GPML vocabulary
	 */
	private void parsePublicationXrefGpml(Citation citation, Resource parent, Model model) {
		Xref xref = citation.getXref();
		String id = xref == null || xref.getId() == null ? "" : xref.getId();
		if ("NA".equals(id)) id = ""; // libGPML replaces an empty identifier by NA
		boolean isPubMed = xref != null && xref.getDataSource() != null && "PubMed".equals(xref.getDataSource().getFullName());

		Resource pubXrefRes = null;
		if (isPubMed && isInteger(id.trim())) {
			pubXrefRes = model.createResource(Utils.IDENTIFIERS_ORG_URL + "/pubmed/" + id.trim());
			pubXrefRes.addLiteral(Gpml.DATABASE, "Pubmed");
		} else {
			pubXrefRes = model.createResource(convertor.pwyRes.getURI() + "/pub/" + citation.getElementId().trim());
		}
		pubXrefRes.addProperty(RDF.type, Gpml.PUBLICATION_XREF);
		pubXrefRes.addLiteral(Gpml.ID, id);

		pubXrefRes.addProperty(DCTerms.isPartOf, parent);
		parent.addProperty(Gpml.HAS_PUBLICATION_XREF, pubXrefRes);
	}

	private static boolean isInteger(String id) {
		try {
			Integer.parseInt(id);
			return true;
		} catch (NumberFormatException exception) {
			return false; // invalid Pubmed ID
		}
	}

}
