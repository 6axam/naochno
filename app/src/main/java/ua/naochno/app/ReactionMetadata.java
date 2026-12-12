package ua.naochno.app;
import java.util.HashMap;
import java.util.Map;
/** Phase marks and conditions from matching curated equations. */
final class ReactionMetadata {
    private static String formula(String text){StringBuilder out=new StringBuilder();for(char c:text.toCharArray())out.append(c>='₀'&&c<='₉'?(char)('0'+c-'₀'):c);return out.toString().replace("↓","").replace("↑","");}
    private static ReactionCatalog.Rule match(ChemistryDatabase.Reaction equation){
        if(equation.reactants.size()!=2)return null;
        ChemistryDatabase.Term a=equation.reactants.get(0),b=equation.reactants.get(1);
        // Formula-only legacy metadata must not choose between isomers.
        if(ChemistryDatabase.get().findByFormula(a.substance.formula).size()!=1||ChemistryDatabase.get().findByFormula(b.substance.formula).size()!=1)return null;
        for(ReactionCatalog.Rule rule:ReactionCatalog.RULES){
            boolean order=formula(rule.a).equals(a.substance.formula)&&rule.countA==a.coefficient&&formula(rule.b).equals(b.substance.formula)&&rule.countB==b.coefficient;
            boolean reverse=formula(rule.a).equals(b.substance.formula)&&rule.countA==b.coefficient&&formula(rule.b).equals(a.substance.formula)&&rule.countB==a.coefficient;
            if((!order&&!reverse)||rule.products.length!=equation.products.size()||rule.atomicModel)continue;
            boolean equal=true;for(int i=0;i<rule.products.length;i++){ChemistryDatabase.Term found=null;for(ChemistryDatabase.Term term:equation.products)if(term.substance.formula.equals(formula(rule.products[i]))&&term.coefficient==rule.counts[i]){found=term;break;}if(found==null||ChemistryDatabase.get().findByFormula(found.substance.formula).size()!=1){equal=false;break;}}
            if(equal)return rule;
        }return null;
    }
    static String conditions(ChemistryDatabase.Reaction equation){if(!equation.conditions.isEmpty())return equation.conditions;ReactionCatalog.Rule rule=match(equation);return rule==null?"":rule.condition;}
    static Map<String,String> marks(ChemistryDatabase.Reaction equation){
        Map<String,String> marks=new HashMap<>();ReactionCatalog.Rule rule=match(equation);
        if(rule!=null)for(int i=0;i<rule.products.length;i++)for(ChemistryDatabase.Term term:equation.products)if(term.substance.formula.equals(formula(rule.products[i]))&&term.coefficient==rule.counts[i]){if(rule.products[i].endsWith("↓"))marks.put(term.substanceId,"↓");else if(rule.products[i].endsWith("↑"))marks.put(term.substanceId,"↑");}
        for(ChemistryDatabase.Term term:equation.products){if(term.phase.equals("gas"))marks.put(term.substanceId,"↑");else if(term.phase.equals("precipitate"))marks.put(term.substanceId,"↓");}
        return marks;
    }
}
