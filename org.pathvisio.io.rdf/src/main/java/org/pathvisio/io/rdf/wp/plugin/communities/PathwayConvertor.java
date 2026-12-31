// Copyright 2026 Egon Willighagen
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
package org.pathvisio.io.rdf.wp.plugin.communities;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.Resource;
import org.pathvisio.io.rdf.ontologies.Wp;
import org.pathvisio.io.rdf.utils.Utils;

/**
 * Adds the <code>Curation:</code> tags of the WikiPathways communities. The folder with the community
 * files is given by the <code>rdf.communities</code> Java property. Each <code>.txt</code> file in that
 * folder is a community, with one WikiPathways identifier on each line.
 */
public class PathwayConvertor {

	boolean isEnabled;
	Map<String,List<String>> annotations;

	public PathwayConvertor() throws Exception {
		this.isEnabled = Utils.isPluginEnabled("communities");
		if (this.isEnabled) this.annotations = readOntologyAnnotation(System.getProperty("rdf.communities"));
	}

	public boolean isEnabled() {
		return this.isEnabled;
	}

	public void convertPathway(String wpId, Model model, Resource pwyRes) {
		if (!this.isEnabled) return;

		pwyRes.addProperty(Wp.ontologyTag, model.createResource("http://vocabularies.wikipathways.org/wp#Curation:AnalysisCollection"));
		if (annotations.containsKey(wpId)) {
			for (String community : annotations.get(wpId)) {
				pwyRes.addProperty(Wp.ontologyTag,
					model.createResource("http://vocabularies.wikipathways.org/wp#Curation:" + community.replace(".txt","")));
			}
		}
	}

	private static Map<String,List<String>> readOntologyAnnotation(String dir) throws Exception {
		if (dir == null) throw new Exception("The communities plugin needs the folder with the community files");
		if (!new File(dir).isDirectory()) throw new Exception("Communities folder does not exist: " + dir);
		Map<String,List<String>> annotations = new HashMap<String,List<String>>();
		Set<String> communityFiles = Stream.of(new File(dir).listFiles())
			.filter(file -> file.getName().endsWith(".txt"))
			.map(File::getName)
			.collect(Collectors.toSet());
		if (communityFiles.isEmpty()) throw new Exception("No community files in " + dir);
		for (String commFile : communityFiles) {
			try (BufferedReader br = new BufferedReader(new InputStreamReader(
					new FileInputStream(dir + "/" + commFile)))) {
				String line;
				while ((line = br.readLine()) != null) {
					// each line is one WP identifiers
					String wpId = line.trim();
					if (annotations.containsKey(wpId)) {
						annotations.get(wpId).add(commFile);
					} else {
						List<String> comms = new ArrayList<String>();
						comms.add(commFile);
						annotations.put(wpId, comms);
					}
				}
			}
		}
		return annotations;
	}

}
