package ua.naochno.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Offline educational equations shipped with the app. */
final class ReactionCatalog {
    static final class Rule {
        final String a, b, condition;
        final int countA, countB;
        final String[] products, names;
        final int[] counts;
        final boolean atomicModel;
        final String[] sources;

        private Rule(JSONObject rule, JSONObject sourceUrls) throws JSONException {
            JSONArray reactants = rule.getJSONArray("reactants");
            if (reactants.length() != 2) {
                throw new JSONException("A reaction must have two reactant entries");
            }
            JSONObject first = reactants.getJSONObject(0);
            JSONObject second = reactants.getJSONObject(1);
            a = readText(first, "formula");
            b = readText(second, "formula");
            countA = readCount(first);
            countB = readCount(second);
            condition = readText(rule, "condition");

            JSONArray output = rule.getJSONArray("products");
            if (output.length() == 0) {
                throw new JSONException("A reaction must have at least one product");
            }
            products = new String[output.length()];
            counts = new int[output.length()];
            names = new String[output.length()];
            for (int i = 0; i < output.length(); i++) {
                JSONObject product = output.getJSONObject(i);
                products[i] = readText(product, "formula");
                counts[i] = readCount(product);
                names[i] = readText(product, "name");
            }

            String kind = readText(rule, "kind");
            atomicModel = kind.equals("atomic_model");
            if (!atomicModel && !kind.equals("reaction")) {
                throw new JSONException("Unknown reaction kind " + kind);
            }
            JSONArray sourceIds = rule.has("sources") ? rule.getJSONArray("sources") : new JSONArray();
            if (!atomicModel && sourceIds.length() == 0) {
                throw new JSONException("A reaction must cite its sources");
            }
            sources = new String[sourceIds.length()];
            for (int i = 0; i < sourceIds.length(); i++) {
                sources[i] = readText(sourceUrls, sourceIds.getString(i));
                if (!sources[i].startsWith("https://")) {
                    throw new JSONException("Expected an HTTPS source URL");
                }
            }
        }
    }

    static final Rule[] RULES = loadRules();

    static Rule find(String a, String b) {
        String first = formulaKey(a);
        String second = formulaKey(b);
        for (Rule rule : RULES) {
            if ((rule.a.equals(first) && rule.b.equals(second))
                    || (rule.a.equals(second) && rule.b.equals(first))) {
                return rule;
            }
        }
        return null;
    }

    static String formulaKey(String formula) {
        if (formula != null && (formula.endsWith("↑") || formula.endsWith("↓"))) {
            return formula.substring(0, formula.length() - 1);
        }
        return formula;
    }

    private static Rule[] loadRules() {
        try (InputStream stream = ReactionCatalog.class.getResourceAsStream("reactions.json")) {
            if (stream == null) {
                throw new IOException("Missing reactions.json");
            }
            StringBuilder contents = new StringBuilder();
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                char[] buffer = new char[4096];
                int read;
                while ((read = reader.read(buffer)) != -1) {
                    contents.append(buffer, 0, read);
                }
            }
            JSONObject catalog = new JSONObject(contents.toString());
            if (catalog.getInt("version") != 1) {
                throw new JSONException("Unsupported reaction catalog version");
            }
            JSONObject sources = catalog.getJSONObject("sources");
            JSONArray entries = catalog.getJSONArray("reactions");
            if (entries.length() == 0) {
                throw new JSONException("Empty reaction catalog");
            }
            Rule[] rules = new Rule[entries.length()];
            for (int i = 0; i < rules.length; i++) {
                try {
                    rules[i] = new Rule(entries.getJSONObject(i), sources);
                } catch (JSONException error) {
                    throw new JSONException("Reaction " + (i + 1) + " in reactions.json: " + error.getMessage());
                }
            }
            return rules;
        } catch (IOException | JSONException error) {
            throw new IllegalStateException("Unable to read the offline reaction catalog", error);
        }
    }

    private static String readText(JSONObject entry, String key) throws JSONException {
        Object raw = entry.get(key);
        if (!(raw instanceof String) || ((String) raw).trim().isEmpty()) {
            throw new JSONException("Expected a nonempty string for " + key);
        }
        return (String) raw;
    }

    private static int readCount(JSONObject entry) throws JSONException {
        Object raw = entry.get("coefficient");
        if (!(raw instanceof Integer) || (Integer) raw <= 0) {
            throw new JSONException("Expected a positive integer coefficient");
        }
        return (Integer) raw;
    }
}
