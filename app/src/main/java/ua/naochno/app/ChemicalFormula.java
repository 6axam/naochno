package ua.naochno.app;

import java.util.ArrayList;
import java.util.List;

/** Expands the element counts of a display formula; it is not a structure predictor. */
final class ChemicalFormula {
    private final String formula; private int index;
    private ChemicalFormula(String text){
        StringBuilder normalized=new StringBuilder();
        for(char c:text.toCharArray()){
            if(c>='₀'&&c<='₉')normalized.append((char)('0'+c-'₀'));
            else if(c!='↓'&&c!='↑')normalized.append(c);
        }
        formula=normalized.toString();
    }
    static List<String> atoms(String formula){ChemicalFormula p=new ChemicalFormula(formula);List<String> result=p.read(false);if(p.index!=p.formula.length()||result.size()>200)throw new IllegalArgumentException(formula);return result;}
    private int count(){int n=0;while(index<formula.length()&&Character.isDigit(formula.charAt(index))){n=n*10+formula.charAt(index++)-'0';if(n>100)throw new IllegalArgumentException(formula);}return n==0?1:n;}
    private List<String> read(boolean nested){
        List<String> result=new ArrayList<>();
        while(index<formula.length()){
            char c=formula.charAt(index);
            if(c==')'){if(!nested)throw new IllegalArgumentException(formula);index++;return result;}
            List<String> group=new ArrayList<>();
            if(c=='('){index++;group=read(true);}
            else if(c>='A'&&c<='Z'){String symbol=String.valueOf(c);index++;if(index<formula.length()&&Character.isLowerCase(formula.charAt(index)))symbol+=formula.charAt(index++);group.add(symbol);}
            else throw new IllegalArgumentException(formula);
            int n=count();for(int i=0;i<n;i++)result.addAll(group);if(result.size()>200)throw new IllegalArgumentException(formula);
        }
        if(nested)throw new IllegalArgumentException(formula);return result;
    }
}
