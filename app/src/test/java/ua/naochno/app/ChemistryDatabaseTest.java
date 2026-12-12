package ua.naochno.app;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ChemistryDatabaseTest {
    private final ChemistryDatabase database = ChemistryDatabase.get();

    @Test
    public void loadsTheCompleteSourceWithUniqueIdentities() {
        assertEquals("1.0", database.schemaVersion);
        assertEquals("uk-UA", database.locale);
        assertEquals(14, database.elements.size());
        assertEquals(260, database.substances.size());
        assertEquals(116, database.reactions.size());
        assertTrue(database.rules.assemblyIsNotSynthesis);
        assertTrue(database.rules.matchReturnsAllIsomers);
        for (ChemistryDatabase.Substance substance : database.substances) {
            assertSame(substance, database.substance(substance.id));
            assertEquals(substance.atomCount, substance.atomSymbols().size());
            assertEquals(substance.formationReactionIds.size(),
                    database.formationReactions(substance.id).size());
        }
        for (ChemistryDatabase.Reaction reaction : database.reactions) {
            assertSame(reaction, database.reaction(reaction.id));
            assertEquals(reaction.id, atomTotals(reaction.reactants), atomTotals(reaction.products));
            Map<String, Integer> reactants = new LinkedHashMap<>();
            for (ChemistryDatabase.Term term : reaction.reactants) {
                assertSame(database.substance(term.substanceId), term.substance);
                reactants.put(term.substanceId, term.coefficient);
            }
            assertTrue(reaction.id, database.matchReactants(reactants).contains(reaction));
        }
    }

    @Test
    public void energyMetadataIsExplicitAndSourced() {
        ChemistryDatabase.Reaction glucose = database.reaction("R095");
        assertEquals("release", glucose.energy);
        assertTrue(glucose.energySource.startsWith("https://"));
        assertTrue(glucose.conditions.contains("ферментативних"));
        assertEquals("", database.reaction("R001").energy);
    }

    @Test
    public void findsEveryIsomerAndUsesExactSubstanceIdsForReactions() {
        ChemistryDatabase.Substance glucose = database.substance("C6H12O6");
        ChemistryDatabase.Substance fructose = database.substance("C6H12O6_239");
        assertEquals("Глюкоза", glucose.nameUk);
        assertEquals("Фруктоза", fructose.nameUk);
        assertEquals(glucose.formula, fructose.formula);
        assertEquals(database.findByFormula("C6H12O6"), database.matchComposition(glucose.atoms));
        assertEquals(2, database.matchComposition(glucose.atoms).size());
        assertTrue(database.matchComposition(fructose.atoms).contains(fructose));
        assertEquals("R087", database.matchReactants(Collections.singletonMap(glucose.id, 1)).get(0).id);
        assertTrue(database.matchReactants(Collections.singletonMap(fructose.id, 1)).isEmpty());

        Map<String, Integer> composition = new LinkedHashMap<>();
        composition.put("O", 1);
        composition.put("C", 2);
        composition.put("H", 6);
        assertEquals(2, database.matchComposition(composition).size());
        assertTrue(database.matchComposition(composition).contains(database.substance("C2H5OH")));
        assertTrue(database.matchComposition(composition).contains(database.substance("CH3OCH3")));
        assertReaction("R094", Map.of("C2H5OH", 1, "O2", 3), Map.of("CO2", 2, "H2O", 3));
        assertTrue(database.matchReactants(Map.of("CH3OCH3", 1, "O2", 3)).isEmpty());
    }

    @Test
    public void previouslySupportedEquationsRemainAvailable(){
        assertEquals(18,database.supplementalReactions.size());
        assertEquals("L012",database.matchReactants(Map.of("H2",1,"Cl2",1)).get(0).id);
        assertEquals("R001",database.matchReactants(Map.of("H2",2,"O2",1)).get(0).id);
        assertEquals("L025",database.matchReactants(Map.of("Zn",1,"CuSO4",1)).get(0).id);
        for(ChemistryDatabase.Reaction r:database.supplementalReactions)assertEquals(r.id,atomTotals(r.reactants),atomTotals(r.products));
    }

    @Test
    public void matchesSingleReactantWithItsRequiredCoefficient() {
        assertReaction("R017", Map.of("NO2", 2), Map.of("N2O4", 1));
        assertTrue(database.matchReactants(Map.of("NO2", 1)).isEmpty());
        assertTrue(database.matchReactants(Map.of("NO2", 4)).isEmpty());
    }

    @Test
    public void matchesCoefficientsAsLargeAsSixteen() {
        assertReaction("R045", Map.of("Ag", 16, "S8", 1), Map.of("Ag2S", 8));
        assertTrue(database.matchReactants(Map.of("Ag", 15, "S8", 1)).isEmpty());
        assertTrue(database.matchReactants(Map.of("Ag", 32, "S8", 2)).isEmpty());
    }

    @Test
    public void distinguishesEquationsWithTheSameReactantsAndDifferentQuantities() {
        assertReaction("R046", Map.of("NaOH", 2, "H2SO4", 1), Map.of("Na2SO4", 1, "H2O", 2));
        assertReaction("R055", Map.of("NaOH", 1, "H2SO4", 1), Map.of("NaHSO4", 1, "H2O", 1));
        assertTrue(database.matchReactants(Map.of("NaOH", 3, "H2SO4", 1)).isEmpty());
    }

    @Test
    public void matchesThreeReactantsOnlyAsACompleteMultiset() {
        Map<String, Integer> reactants = new LinkedHashMap<>();
        reactants.put("H2O", 1);
        reactants.put("CO2", 1);
        reactants.put("Na2CO3", 1);
        assertReaction("R057", reactants, Map.of("NaHCO3", 2));
        reactants.remove("H2O");
        assertTrue(database.matchReactants(reactants).isEmpty());
        reactants.put("H2O", 1);
        reactants.put("Na2CO3", 2);
        assertTrue(database.matchReactants(reactants).isEmpty());
        reactants.put("Na2CO3", 1);
        reactants.put("O2", 1);
        assertTrue(database.matchReactants(reactants).isEmpty());
    }

    @Test
    public void preservesHydrateFormulaUnits() {
        ChemistryDatabase.Substance hemihydrate = database.substance("2CaSO4·H2O");
        assertEquals("Ca:2;H:2;O:9;S:2", hemihydrate.compositionKey);
        assertEquals(15, hemihydrate.atomCount);
        assertEquals(2, Collections.frequency(hemihydrate.atomSymbols(), "Ca"));
        assertEquals(9, Collections.frequency(hemihydrate.atomSymbols(), "O"));
        assertEquals(2, Collections.frequency(hemihydrate.atomSymbols(), "H"));
        assertEquals("virtual_only", hemihydrate.assembly.mode);
        assertTrue(database.formationReactions(hemihydrate.id).isEmpty());
        assertEquals("CuSO4·5H2O", database.reaction("R106").products.get(0).substanceId);
    }

    @Test
    public void phaseMetadataIsReadFromProducts() throws Exception {
        JSONObject source=loadSource();
        source.getJSONArray("reactions").getJSONObject(0).getJSONArray("products").getJSONObject(0).put("phase", "gas");
        ChemistryDatabase.Reaction reaction=ChemistryDatabase.fromJson(source.toString()).reaction("R001");
        assertEquals("↑",ReactionMetadata.marks(reaction).get(reaction.products.get(0).substanceId));
    }

    @Test
    public void rejectsUnbalancedEquationsAndUnsupportedIdentities() throws Exception {
        JSONObject source = loadSource();
        JSONObject firstReaction = source.getJSONArray("reactions").getJSONObject(0);
        JSONObject product = firstReaction.getJSONArray("products").getJSONObject(0);
        product.put("coefficient", 1);
        JSONException imbalanced = assertThrows(JSONException.class,
                () -> ChemistryDatabase.fromJson(source.toString()));
        assertTrue(imbalanced.getMessage().contains("R001: Reaction does not conserve atoms"));

        product.put("coefficient", 2);
        product.put("substance_id", "H₂O");
        JSONException unknown = assertThrows(JSONException.class,
                () -> ChemistryDatabase.fromJson(source.toString()));
        assertTrue(unknown.getMessage().contains("R001: Unknown substance ID"));
    }

    @Test
    public void rejectsDuplicateSubstancesAndNonIntegerCoefficients() throws Exception {
        JSONObject source = loadSource();
        JSONObject firstReaction = source.getJSONArray("reactions").getJSONObject(0);
        JSONObject product = firstReaction.getJSONArray("products").getJSONObject(0);
        product.put("coefficient", "2");
        JSONException invalid = assertThrows(JSONException.class,
                () -> ChemistryDatabase.fromJson(source.toString()));
        assertTrue(invalid.getMessage().contains("R001: Expected a positive integer"));

        product.put("coefficient", 2);
        source.getJSONArray("substances").getJSONObject(1).put("id", "H2");
        JSONException duplicate = assertThrows(JSONException.class,
                () -> ChemistryDatabase.fromJson(source.toString()));
        assertTrue(duplicate.getMessage().contains("Duplicate identifier H2"));
    }

    private void assertReaction(String id, Map<String, Integer> reactants, Map<String, Integer> products) {
        ChemistryDatabase.Reaction reaction = database.reaction(id);
        assertEquals(Collections.singletonList(reaction), database.matchReactants(reactants));
        Map<String, Integer> actualProducts = new LinkedHashMap<>();
        for (ChemistryDatabase.Term product : reaction.products) {
            actualProducts.put(product.substanceId, product.coefficient);
        }
        assertEquals(products, actualProducts);
    }

    private static Map<String, Integer> atomTotals(Iterable<ChemistryDatabase.Term> terms) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (ChemistryDatabase.Term term : terms) {
            term.substance.atoms.forEach((symbol, count) ->
                    result.merge(symbol, term.coefficient * count, Integer::sum));
        }
        return result;
    }

    private static JSONObject loadSource() throws IOException, JSONException {
        InputStream stream = ChemistryDatabaseTest.class.getResourceAsStream("naochno_chemistry.json");
        if (stream == null) {
            throw new IOException("Missing naochno_chemistry.json");
        }
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            StringBuilder source = new StringBuilder();
            char[] buffer = new char[4096];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                source.append(buffer, 0, count);
            }
            return new JSONObject(source.toString());
        }
    }
}
