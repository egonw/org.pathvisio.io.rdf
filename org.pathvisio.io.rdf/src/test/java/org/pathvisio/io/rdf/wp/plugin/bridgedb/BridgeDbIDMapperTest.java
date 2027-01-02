package org.pathvisio.io.rdf.wp.plugin.bridgedb;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bridgedb.bio.Organism;
import org.junit.jupiter.api.Test;

public class BridgeDbIDMapperTest {

	private static final String HUMAN = "Hs_Derby_Ensembl_115.bridge";
	private static final String MOUSE = "Mm_Derby_Ensembl_115.bridge";

	@Test
	public void onlyTheFileOfTheSpecies() {
		assertTrue(BridgeDbIDMapper.isNeededFor(HUMAN, Organism.HomoSapiens));
		assertFalse(BridgeDbIDMapper.isNeededFor(MOUSE, Organism.HomoSapiens));
		assertTrue(BridgeDbIDMapper.isNeededFor("Cod_Derby_Ensembl_115.bridge", Organism.fromLatinName("Gadus morhua")));
	}

	@Test
	public void filesThatAreNotForOneSpecies() {
		assertTrue(BridgeDbIDMapper.isNeededFor("metabolites_20260208.bridge", Organism.HomoSapiens));
		assertTrue(BridgeDbIDMapper.isNeededFor("humancorona-2021-11-27.bridge", Organism.MusMusculus));
		assertTrue(BridgeDbIDMapper.isNeededFor("interactions20210109.bridge", Organism.MusMusculus));
	}

	@Test
	public void riceHasFilesForTheSubspecies() {
		assertTrue(BridgeDbIDMapper.isNeededFor("Oi_Derby_Ensembl_Plant_62.bridge", Organism.OryzaSativa));
		assertTrue(BridgeDbIDMapper.isNeededFor("Oj_Derby_Ensembl_Plant_62.bridge", Organism.OryzaSativa));
		assertFalse(BridgeDbIDMapper.isNeededFor("Oi_Derby_Ensembl_Plant_62.bridge", Organism.OryzaJaponica));
		assertFalse(BridgeDbIDMapper.isNeededFor(HUMAN, Organism.OryzaSativa));
	}

	@Test
	public void allFilesWithoutKnownSpecies() {
		assertTrue(BridgeDbIDMapper.isNeededFor(HUMAN, null));
		assertTrue(BridgeDbIDMapper.isNeededFor(MOUSE, null));
	}

}
