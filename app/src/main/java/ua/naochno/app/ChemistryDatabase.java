package ua.naochno.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Immutable offline source for virtual assemblies and curated equations. */
final class ChemistryDatabase {
    private static final String RESOURCE = "naochno_chemistry.json";

    static final class Element {
        final String symbol;
        final double atomicMass;

        private Element(JSONObject entry) throws JSONException {
            symbol = readText(entry, "symbol");
            if (!symbol.matches("[A-Z][a-z]?")) {
                throw new JSONException("Invalid element symbol " + symbol);
            }
            atomicMass = readPositiveNumber(entry, "atomic_mass");
        }
    }

    static final class Rules {
        final boolean assemblyIsNotSynthesis, matchReturnsAllIsomers;
        final String reactionMatching, equationConditions, missingReaction, formulaUnitNote;

        private Rules(JSONObject entry) throws JSONException {
            assemblyIsNotSynthesis = readBoolean(entry, "assembly_is_not_synthesis");
            matchReturnsAllIsomers = readBoolean(entry, "match_returns_all_isomers");
            reactionMatching = readText(entry, "reaction_matching");
            equationConditions = readText(entry, "equation_conditions");
            missingReaction = readText(entry, "missing_reaction");
            formulaUnitNote = readText(entry, "formula_unit_note");
        }
    }

    static final class AssemblyInput {
        final String element;
        final int count;

        private AssemblyInput(JSONObject entry) throws JSONException {
            element = readText(entry, "element");
            count = readPositiveInt(entry, "count");
        }
    }

    static final class Assembly {
        final String mode;
        final List<AssemblyInput> inputs;

        private Assembly(JSONObject entry, Map<String, Integer> expectedAtoms) throws JSONException {
            mode = readText(entry, "mode");
            if (!mode.equals("virtual_only")) {
                throw new JSONException("Unknown assembly mode " + mode);
            }
            List<AssemblyInput> entries = new ArrayList<>();
            Map<String, Integer> atoms = new LinkedHashMap<>();
            JSONArray values = entry.getJSONArray("inputs");
            for (int i = 0; i < values.length(); i++) {
                AssemblyInput input = new AssemblyInput(values.getJSONObject(i));
                putUnique(atoms, input.element, input.count);
                entries.add(input);
            }
            if (!atoms.equals(expectedAtoms)) {
                throw new JSONException("Assembly inputs and substance composition differ");
            }
            inputs = Collections.unmodifiableList(entries);
        }
    }

    static final class Substance {
        final String id, formula, nameUk, category, formationStatus, compositionKey;
        final Map<String, Integer> atoms;
        final int atomCount;
        final double molarMass;
        final Assembly assembly;
        final List<String> formationReactionIds;
        private final List<String> atomSymbols;

        private Substance(JSONObject entry, Map<String, Element> elements) throws JSONException {
            id = readText(entry, "id");
            formula = readText(entry, "formula");
            nameUk = readText(entry, "name_uk");
            category = readText(entry, "category");
            atomCount = readPositiveInt(entry, "atom_count");
            molarMass = readPositiveNumber(entry, "molar_mass_g_mol");
            compositionKey = readText(entry, "composition_key");
            atoms = readAtoms(entry.getJSONObject("atoms"), elements);
            atomSymbols = readFormulaAtoms(formula);
            if (atomSymbols.size() != atomCount || !atomCounts(atomSymbols).equals(atoms)) {
                throw new JSONException("Display formula, composition and atom count differ");
            }
            if (!compositionKey.equals(compositionKey(atoms))) {
                throw new JSONException("Composition key differs from atom counts");
            }
            double calculatedMass = 0;
            for (Map.Entry<String, Integer> atom : atoms.entrySet()) {
                calculatedMass += elements.get(atom.getKey()).atomicMass * atom.getValue();
            }
            // Substance masses in the source are rounded to three decimal places.
            if (Math.abs(calculatedMass - molarMass) > 0.00050001) {
                throw new JSONException("Molar mass differs from calculated mass");
            }
            assembly = new Assembly(entry.getJSONObject("assembly"), atoms);
            List<String> formation = new ArrayList<>();
            JSONArray ids = entry.getJSONArray("formation_reaction_ids");
            for (int i = 0; i < ids.length(); i++) {
                formation.add(asText(ids.get(i), "formation_reaction_ids"));
            }
            formationReactionIds = Collections.unmodifiableList(formation);
            formationStatus = readText(entry, "formation_status");
            String expectedStatus = formation.isEmpty() ? "virtual_assembly_only" : "equation_available";
            if (!formationStatus.equals(expectedStatus)) {
                throw new JSONException("Formation status differs from listed equations");
            }
        }

        List<String> atomSymbols() {
            return atomSymbols;
        }
    }

    static final class Term {
        final Substance substance;
        final String substanceId, phase;
        final int coefficient;

        private Term(JSONObject entry, Map<String, Substance> substances) throws JSONException {
            substanceId = readText(entry, "substance_id");
            substance = substances.get(substanceId);
            if (substance == null) {
                throw new JSONException("Unknown substance ID " + substanceId);
            }
            coefficient = readPositiveInt(entry, "coefficient");
            phase = entry.optString("phase", "");
            if (!phase.isEmpty() && !phase.equals("gas") && !phase.equals("precipitate")) throw new JSONException("Unsupported phase");
        }
    }

    static final class Reaction {
        final String id, equation, type, noteUk, energy, energySource, conditions;
        final List<Term> reactants, products;
        private final Map<String, Integer> reactantQuantities;

        private Reaction(JSONObject entry, Map<String, Substance> substances) throws JSONException {
            id = readText(entry, "id");
            equation = readText(entry, "equation");
            type = readText(entry, "type");
            noteUk = readText(entry, "note_uk");
            energy = entry.optString("energy", "");
            energySource = entry.optString("energy_source", "");
            conditions = entry.optString("conditions_uk", "");
            if (!energy.isEmpty() && (!energy.matches("release|absorb|light") || !energySource.startsWith("https://")))
                throw new JSONException("Energy requires a supported type and source");
            reactants = readTerms(entry.getJSONArray("reactants"), substances);
            products = readTerms(entry.getJSONArray("products"), substances);
            reactantQuantities = termQuantities(reactants);
            // Validate product identities independently of the reactant index.
            termQuantities(products);
            if (!sideAtoms(reactants).equals(sideAtoms(products))) {
                throw new JSONException("Reaction does not conserve atoms");
            }
            if (!equation.equals(formatSide(reactants) + " -> " + formatSide(products))) {
                throw new JSONException("Display equation differs from reaction terms");
            }
        }
    }

    final String schemaVersion, locale;
    final Rules rules;
    final List<Element> elements;
    final List<Substance> substances;
    final List<Reaction> reactions;
    final List<Reaction> supplementalReactions;
    private final Map<Map<String,Integer>,List<Reaction>> supplementalByReactants = new LinkedHashMap<>();
    private final Map<String, Substance> substancesById;
    private final Map<String, Reaction> reactionsById;
    private final Map<String, List<Substance>> substancesByFormula = new LinkedHashMap<>();
    private final Map<Map<String, Integer>, List<Substance>> substancesByAtoms = new LinkedHashMap<>();
    private final Map<Map<String, Integer>, List<Reaction>> reactionsByReactants = new LinkedHashMap<>();

    private ChemistryDatabase(JSONObject source) throws JSONException {
        schemaVersion = readText(source, "schema_version");
        if (!schemaVersion.equals("1.0")) {
            throw new JSONException("Unsupported chemistry schema " + schemaVersion);
        }
        locale = readText(source, "locale");
        rules = new Rules(source.getJSONObject("rules"));
        Map<String, Element> elementEntries = new LinkedHashMap<>();
        JSONArray elementRows = source.getJSONArray("elements");
        for (int i = 0; i < elementRows.length(); i++) {
            Element element = new Element(elementRows.getJSONObject(i));
            putUnique(elementEntries, element.symbol, element);
        }
        elements = Collections.unmodifiableList(new ArrayList<>(elementEntries.values()));

        Map<String, Substance> substanceEntries = new LinkedHashMap<>();
        JSONArray substanceRows = source.getJSONArray("substances");
        for (int i = 0; i < substanceRows.length(); i++) {
            JSONObject row = substanceRows.getJSONObject(i);
            try {
                Substance substance = new Substance(row, elementEntries);
                putUnique(substanceEntries, substance.id, substance);
                addToIndex(substancesByFormula, substance.formula, substance);
                addToIndex(substancesByAtoms, substance.atoms, substance);
            } catch (JSONException error) {
                throw invalidRow("Substance", row, i, error);
            }
        }
        substancesById = Collections.unmodifiableMap(substanceEntries);
        substances = Collections.unmodifiableList(new ArrayList<>(substanceEntries.values()));

        Map<String, Reaction> reactionEntries = new LinkedHashMap<>();
        Map<String, List<Reaction>> reactionsByProduct = new LinkedHashMap<>();
        JSONArray reactionRows = source.getJSONArray("reactions");
        for (int i = 0; i < reactionRows.length(); i++) {
            JSONObject row = reactionRows.getJSONObject(i);
            try {
                Reaction reaction = new Reaction(row, substancesById);
                putUnique(reactionEntries, reaction.id, reaction);
                addToIndex(reactionsByReactants, reaction.reactantQuantities, reaction);
                for (Term product : reaction.products) {
                    addToIndex(reactionsByProduct, product.substanceId, reaction);
                }
            } catch (JSONException error) {
                throw invalidRow("Reaction", row, i, error);
            }
        }
        reactionsById = Collections.unmodifiableMap(reactionEntries);
        reactions = Collections.unmodifiableList(new ArrayList<>(reactionEntries.values()));
        validateFormationLinks(reactionsByProduct);
        supplementalReactions = loadSupplemental(substancesById);
        for (Reaction reaction : supplementalReactions) addToIndex(supplementalByReactants, reaction.reactantQuantities, reaction);
    }

    /** Previously supported, sourced equations absent from the imported source. */
    private static List<Reaction> loadSupplemental(Map<String,Substance> substances) throws JSONException {
        try (InputStream stream=ChemistryDatabase.class.getResourceAsStream("supplemental_reactions.json")) {
            if(stream==null)throw new IOException("Missing supplemental reaction catalog");
            StringBuilder content=new StringBuilder();try(InputStreamReader reader=new InputStreamReader(stream,StandardCharsets.UTF_8)){char[] buffer=new char[4096];int count;while((count=reader.read(buffer))!=-1)content.append(buffer,0,count);}
            JSONArray rows=new JSONObject(content.toString()).getJSONArray("reactions");List<Reaction> result=new ArrayList<>();Set<String> ids=new HashSet<>();
            for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);Reaction reaction=new Reaction(row,substances);if(!ids.add(reaction.id))throw new JSONException("Duplicate supplemental reaction");result.add(reaction);}
            return Collections.unmodifiableList(result);
        }catch(IOException error){throw new JSONException("Cannot read supplemental reaction catalog: "+error.getMessage());}
    }

    private static final class Bundled {
        private static final ChemistryDatabase INSTANCE = loadBundled();
    }

    static ChemistryDatabase get() {
        return Bundled.INSTANCE;
    }

    static ChemistryDatabase fromJson(String source) throws JSONException {
        return new ChemistryDatabase(new JSONObject(source));
    }

    Substance substance(String id) {
        return substancesById.get(id);
    }

    Reaction reaction(String id) {
        return reactionsById.get(id);
    }

    List<Substance> findByFormula(String formula) {
        return matches(substancesByFormula, formula);
    }

    List<Substance> matchComposition(Map<String, Integer> atoms) {
        return matches(substancesByAtoms, atoms);
    }

    /** Matches the entire multiset of substance IDs with their exact quantities. */
    List<Reaction> matchReactants(Map<String, Integer> quantities) {
        List<Reaction> primary = matches(reactionsByReactants, quantities);
        return primary.isEmpty() ? matches(supplementalByReactants, quantities) : primary;
    }

    List<Reaction> formationReactions(String substanceId) {
        Substance substance = substance(substanceId);
        if (substance == null) {
            return Collections.emptyList();
        }
        List<Reaction> result = new ArrayList<>();
        for (String id : substance.formationReactionIds) {
            result.add(reaction(id));
        }
        return Collections.unmodifiableList(result);
    }

    private void validateFormationLinks(Map<String, List<Reaction>> reactionsByProduct) throws JSONException {
        for (Substance substance : substances) {
            Set<String> expectedIds = new HashSet<>();
            for (Reaction reaction : matches(reactionsByProduct, substance.id)) {
                expectedIds.add(reaction.id);
            }
            if (substance.formationReactionIds.size() != expectedIds.size()
                    || !expectedIds.equals(new HashSet<>(substance.formationReactionIds))) {
                throw new JSONException("Substance " + substance.id + " has inconsistent formation equations");
            }
        }
    }

    private static Map<String, Integer> readAtoms(JSONObject entry, Map<String, Element> elements)
            throws JSONException {
        Map<String, Integer> result = new LinkedHashMap<>();
        Iterator<String> symbols = entry.keys();
        while (symbols.hasNext()) {
            String symbol = symbols.next();
            if (!elements.containsKey(symbol)) {
                throw new JSONException("Unknown element " + symbol);
            }
            result.put(symbol, readPositiveInt(entry, symbol));
        }
        return Collections.unmodifiableMap(result);
    }

    private static List<String> readFormulaAtoms(String formula) throws JSONException {
        List<String> result = new ArrayList<>();
        try {
            for (String segment : formula.split("·", -1)) {
                int firstSymbol = 0;
                while (firstSymbol < segment.length()
                        && segment.charAt(firstSymbol) >= '0' && segment.charAt(firstSymbol) <= '9') {
                    firstSymbol++;
                }
                int multiplier = firstSymbol == 0 ? 1 : Integer.parseInt(segment.substring(0, firstSymbol));
                List<String> atoms = ChemicalFormula.atoms(segment.substring(firstSymbol));
                if (atoms.isEmpty() || multiplier <= 0 || result.size() + (long) multiplier * atoms.size() > 200) {
                    throw new IllegalArgumentException(formula);
                }
                for (int i = 0; i < multiplier; i++) {
                    result.addAll(atoms);
                }
            }
        } catch (IllegalArgumentException error) {
            throw new JSONException("Invalid formula " + formula);
        }
        return Collections.unmodifiableList(result);
    }

    private static Map<String, Integer> atomCounts(List<String> symbols) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String symbol : symbols) {
            Integer current = counts.get(symbol);
            counts.put(symbol, current == null ? 1 : current + 1);
        }
        return counts;
    }

    private static String compositionKey(Map<String, Integer> atoms) {
        StringBuilder key = new StringBuilder();
        for (Map.Entry<String, Integer> atom : new TreeMap<>(atoms).entrySet()) {
            if (key.length() > 0) {
                key.append(';');
            }
            key.append(atom.getKey()).append(':').append(atom.getValue());
        }
        return key.toString();
    }

    private static List<Term> readTerms(JSONArray entries, Map<String, Substance> substances)
            throws JSONException {
        if (entries.length() == 0) {
            throw new JSONException("Reaction side is empty");
        }
        List<Term> terms = new ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            terms.add(new Term(entries.getJSONObject(i), substances));
        }
        return Collections.unmodifiableList(terms);
    }

    private static Map<String, Integer> termQuantities(List<Term> terms) throws JSONException {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Term term : terms) {
            putUnique(counts, term.substanceId, term.coefficient);
        }
        return Collections.unmodifiableMap(counts);
    }

    private static Map<String, Long> sideAtoms(List<Term> terms) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Term term : terms) {
            for (Map.Entry<String, Integer> atom : term.substance.atoms.entrySet()) {
                Long current = counts.get(atom.getKey());
                long added = (long) term.coefficient * atom.getValue();
                counts.put(atom.getKey(), current == null ? added : current + added);
            }
        }
        return counts;
    }

    private static String formatSide(List<Term> terms) {
        StringBuilder side = new StringBuilder();
        for (Term term : terms) {
            if (side.length() > 0) {
                side.append(" + ");
            }
            if (term.coefficient > 1) {
                side.append(term.coefficient).append(' ');
            }
            side.append(term.substance.formula);
        }
        return side.toString();
    }

    private static <K, V> void putUnique(Map<K, V> target, K key, V value) throws JSONException {
        if (target.put(key, value) != null) {
            throw new JSONException("Duplicate identifier " + key);
        }
    }

    private static <K, V> void addToIndex(Map<K, List<V>> index, K key, V value) {
        List<V> entries = index.get(key);
        if (entries == null) {
            entries = new ArrayList<>();
            index.put(key, entries);
        }
        entries.add(value);
    }

    private static <K, V> List<V> matches(Map<K, List<V>> index, K key) {
        List<V> entries = index.get(key);
        return entries == null ? Collections.emptyList() : Collections.unmodifiableList(entries);
    }

    private static String readText(JSONObject entry, String key) throws JSONException {
        return asText(entry.get(key), key);
    }

    private static String asText(Object value, String field) throws JSONException {
        if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
            throw new JSONException("Expected a nonempty string for " + field);
        }
        return (String) value;
    }

    private static boolean readBoolean(JSONObject entry, String key) throws JSONException {
        Object value = entry.get(key);
        if (!(value instanceof Boolean)) {
            throw new JSONException("Expected a boolean for " + key);
        }
        return (Boolean) value;
    }

    private static int readPositiveInt(JSONObject entry, String key) throws JSONException {
        Object value = entry.get(key);
        if (!(value instanceof Integer) || (Integer) value <= 0) {
            throw new JSONException("Expected a positive integer for " + key);
        }
        return (Integer) value;
    }

    private static double readPositiveNumber(JSONObject entry, String key) throws JSONException {
        Object value = entry.get(key);
        if (!(value instanceof Number)) {
            throw new JSONException("Expected a positive number for " + key);
        }
        double number = ((Number) value).doubleValue();
        if (!(number > 0) || Double.isInfinite(number)) {
            throw new JSONException("Expected a finite positive number for " + key);
        }
        return number;
    }

    private static JSONException invalidRow(String kind, JSONObject row, int index, JSONException error) {
        return new JSONException(kind + " " + row.optString("id", "#" + (index + 1))
                + ": " + error.getMessage());
    }

    private static ChemistryDatabase loadBundled() {
        try (InputStream stream = ChemistryDatabase.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new IOException("Missing " + RESOURCE);
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                StringBuilder contents = new StringBuilder();
                char[] buffer = new char[4096];
                int count;
                while ((count = reader.read(buffer)) != -1) {
                    contents.append(buffer, 0, count);
                }
                return fromJson(contents.toString());
            }
        } catch (IOException | JSONException error) {
            throw new IllegalStateException("Unable to read the offline chemistry database", error);
        }
    }
}
