package ua.naochno.app;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class ReactionCatalogTest {
    @Test
    public void everyEquationConservesAtoms() {
        for (ReactionCatalog.Rule rule : ReactionCatalog.RULES) {
            Map<String, Integer> input = new HashMap<>();
            Map<String, Integer> output = new HashMap<>();
            add(input, composition(rule.a), rule.countA);
            add(input, composition(rule.b), rule.countB);
            for (int i = 0; i < rule.products.length; i++) {
                add(output, composition(rule.products[i]), rule.counts[i]);
            }
            assertEquals(rule.a + " + " + rule.b, input, output);
        }
    }

    @Test
    public void eachPairResolvesToExactlyOneRuleInEitherOrder() {
        for (ReactionCatalog.Rule rule : ReactionCatalog.RULES) {
            assertSame(rule, ReactionCatalog.find(rule.a, rule.b));
            assertSame(rule, ReactionCatalog.find(rule.b, rule.a));
        }
        assertNull(ReactionCatalog.find("Cu", "HCl"));
    }

    @Test
    public void teachingModelsAndDemonstrationsRemainAvailable() {
        ReactionCatalog.Rule atomicWater = ReactionCatalog.find("O", "H₂");
        assertTrue(atomicWater.atomicModel);
        assertArrayEquals(new String[]{"H₂O"}, atomicWater.products);

        ReactionCatalog.Rule combustion = ReactionCatalog.find("O₂", "H₂");
        assertFalse(combustion.atomicModel);
        assertEquals(2, combustion.countA);
        assertArrayEquals(new String[]{"H₂O"}, combustion.products);
        assertArrayEquals(new int[]{2}, combustion.counts);

        ReactionCatalog.Rule precipitation = ReactionCatalog.find("NaCl", "AgNO₃");
        assertArrayEquals(new String[]{"AgCl↓", "NaNO₃"}, precipitation.products);
    }

    @Test
    public void reactionsCanUseCompoundsProducedByEarlierRules() {
        ReactionCatalog.Rule oxidation = ReactionCatalog.find("Cu", "O₂");
        ReactionCatalog.Rule dissolution = ReactionCatalog.find(oxidation.products[0], "H₂SO₄");
        assertArrayEquals(new String[]{"CuSO₄", "H₂O"}, dissolution.products);
        assertTrue(dissolution.sources[0].contains("ucdavis.edu"));
        assertSame(ReactionCatalog.find("HCl", "CaCO₃"), ReactionCatalog.find("CaCO₃↓", "HCl"));
        assertSame(ReactionCatalog.find("CO₂", "NaOH"), ReactionCatalog.find("NaOH", "CO₂↑"));
    }

    private static Map<String, Integer> composition(String formula) {
        String normalized = formula.replace("↓", "").replace("↑", "");
        Deque<Map<String, Integer>> groups = new ArrayDeque<>();
        groups.push(new HashMap<>());
        int index = 0;
        while (index < normalized.length()) {
            char character = normalized.charAt(index++);
            if (character == '(') {
                groups.push(new HashMap<>());
                continue;
            }
            Map<String, Integer> term;
            if (character == ')') {
                assertTrue(formula, groups.size() > 1);
                term = groups.pop();
                assertFalse(formula, term.isEmpty());
            } else {
                assertTrue(formula, Character.isUpperCase(character));
                String element = String.valueOf(character);
                if (index < normalized.length() && Character.isLowerCase(normalized.charAt(index))) {
                    element += normalized.charAt(index++);
                }
                term = new HashMap<>();
                term.put(element, 1);
            }
            int start = index;
            int multiplier = 0;
            while (index < normalized.length()) {
                char digit = normalized.charAt(index);
                int value = digit >= '₀' && digit <= '₉' ? digit - '₀' : Character.digit(digit, 10);
                if (value < 0) break;
                multiplier = multiplier * 10 + value;
                index++;
            }
            assertTrue(formula, index == start || multiplier > 0);
            add(groups.peek(), term, index == start ? 1 : multiplier);
        }
        assertEquals(formula, 1, groups.size());
        assertFalse(formula, groups.peek().isEmpty());
        return groups.pop();
    }

    private static void add(Map<String, Integer> total, Map<String, Integer> term, int coefficient) {
        for (Map.Entry<String, Integer> element : term.entrySet()) {
            total.merge(element.getKey(), coefficient * element.getValue(), Integer::sum);
        }
    }
}
