package ua.naochno.app;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class ReactionCatalogTest {
    private static Map<String,Integer> composition(String value){
        String f=value.replace('₂','2').replace('₃','3').replace('₄','4').replace("↓","").replace("↑","");
        Deque<Map<String,Integer>> stack=new ArrayDeque<>();stack.push(new HashMap<>());
        for(int i=0;i<f.length();){char c=f.charAt(i);
            if(c=='('){stack.push(new HashMap<>());i++;continue;}
            if(c==')'){Map<String,Integer> group=stack.pop();i++;int n=0;while(i<f.length()&&Character.isDigit(f.charAt(i)))n=n*10+f.charAt(i++)-'0';int multiplier=n==0?1:n;for(Map.Entry<String,Integer> e:group.entrySet())stack.peek().merge(e.getKey(),e.getValue()*multiplier,Integer::sum);continue;}
            if(Character.isUpperCase(c)){String symbol=""+c;i++;if(i<f.length()&&Character.isLowerCase(f.charAt(i)))symbol+=f.charAt(i++);int n=0;while(i<f.length()&&Character.isDigit(f.charAt(i)))n=n*10+f.charAt(i++)-'0';stack.peek().merge(symbol,n==0?1:n,Integer::sum);continue;}
            throw new IllegalArgumentException(f);
        }return stack.pop();
    }
    private static void add(Map<String,Integer> dest,String formula,int count){for(Map.Entry<String,Integer> e:composition(formula).entrySet())dest.merge(e.getKey(),e.getValue()*count,Integer::sum);}
    @Test public void everyEquationConservesAtoms(){for(ReactionCatalog.Rule r:ReactionCatalog.RULES){Map<String,Integer> in=new TreeMap<>(),out=new TreeMap<>();add(in,r.a,r.countA);add(in,r.b,r.countB);for(int i=0;i<r.products.length;i++)add(out,r.products[i],r.counts[i]);assertEquals(r.a+" + "+r.b,in,out);}}
    @Test public void pairsWorkInEitherOrder(){assertEquals("H₂",ReactionCatalog.find("H","H").products[0]);assertEquals("H₂O",ReactionCatalog.find("O","H₂").products[0]);assertEquals(ReactionCatalog.find("Zn","CuSO₄"),ReactionCatalog.find("CuSO₄","Zn"));assertNull(ReactionCatalog.find("Cu","HCl"));}
}
