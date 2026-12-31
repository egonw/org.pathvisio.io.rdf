/* Copyright 2015-2026 BiGCaT Bioinformatics
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.pathvisio.io.rdf.wp.plugin.bridgedb;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.bridgedb.IDMapperStack;
import org.bridgedb.Xref;
import org.pathvisio.io.rdf.utils.Utils;
import org.pathvisio.libgpml.model.Interaction;

public class InteractionConvertor {

	IDMapperStack mapper;
	boolean isEnabled;

	public InteractionConvertor(IDMapperStack mapper) {
		this.mapper = mapper;
		this.isEnabled = Utils.isPluginEnabled("bridgedb");
	}

	public boolean isEnabled() {
		return this.isEnabled;
	}

	public void convertInteraction(Interaction interaction, Model model, Resource intRes) {
		if (!this.isEnabled) return;

		// add normalized identifiers (Reaction + Rhea)
		Xref xref = interaction.getXref();
		try { BridgeDbIDMapper.getUnifiedIdentifiers(model, mapper, xref, intRes);
		} catch(Exception exception) {} // ignore
	}

}
