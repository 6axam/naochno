package ua.naochno.app;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
/** Optional phase annotations from previously curated and sourced equations. */
final class ReactionMetadata {
    private static String formula(String text){StringBuilder out=new StringBuilder();for(char c:text.toCharArray())out.append(c>='₀'&&c<='₉'?(char)('0'+c-'₀'):c);return out.toString().replace("↓","").replace("↑","");}
    static Map<String,String> marks(ChemistryDatabase.Reaction equation){
        if(equation.reactants.size()!=2)return Collections.emptyMap();
        ChemistryDatabase.Term a=equation.reactants.get(0),b=equation.reactants.get(1);
        for(ReactionCatalog.Rule rule:ReactionCatalog.RULES){
            boolean order=formula(rule.a).equals(a.substance.formula)&&rule.countA==a.coefficient&&formula(rule.b).equals(b.substance.formula)&&rule.countB==b.coefficient;
            boolean reverse=formula(rule.a).equals(b.substance.formula)&&rule.countA==b.coefficient&&formula(rule.b).equals(a.substance.formula)&&rule.countB==a.coefficient;
            if((!order&&!reverse)||rule.products.length!=equation.products.size())continue;
            Map<String,String> marks=new HashMap<>();boolean equal=true;
            for(int i=0;i<rule.products.length;i++){
                ChemistryDatabase.Term match=null;
                for(ChemistryDatabase.Term term:equation.products)if(term.substance.formula.equals(formula(rule.products[i]))&&term.coefficient==rule.counts[i]){match=term;break;}
                if(match==null||ChemistryDatabase.get().findByFormula(match.substance.formula).size()!=1){equal=false;break;}
                if(rule.products[i].endsWith("↓"))marks.put(match.substanceId,"↓");else if(rule.products[i].endsWith("↑"))marks.put(match.substanceId,"↑");
            }
            if(equal)return marks;
        }
        return Collections.emptyMap();
    }
}
