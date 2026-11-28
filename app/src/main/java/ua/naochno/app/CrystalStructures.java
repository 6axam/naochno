package ua.naochno.app;

import org.json.JSONArray;
import org.json.JSONObject;
import android.util.Log;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Crystal unit cells, distinct from the formula units used by reaction accounting. */
final class CrystalStructures {
    static final class Site {
        final String element; final float x,y,z;
        Site(String element,float x,float y,float z){this.element=element;this.x=x;this.y=y;this.z=z;}
    }
    static final class Cell {
        final String url,note; final List<Site> sites;
        Cell(String url,String note,List<Site> sites){this.url=url;this.note=note;this.sites=Collections.unmodifiableList(sites);}
    }
    private static final class Holder {static final Map<String,Cell> DATA=load();}
    static Cell get(String id){return Holder.DATA.get(id);}
    static Map<String,Cell> all(){return Holder.DATA;}
    private static Map<String,Cell> load(){
        Map<String,Cell> cells=new HashMap<>();
        try(InputStream input=CrystalStructures.class.getResourceAsStream("crystal_structures.json")){
            if(input==null)throw new IllegalStateException("Missing crystal structures");
            StringBuilder text=new StringBuilder();try(InputStreamReader reader=new InputStreamReader(input,StandardCharsets.UTF_8)){char[] buf=new char[4096];int n;while((n=reader.read(buf))!=-1)text.append(buf,0,n);}
            JSONObject objects=new JSONObject(text.toString()).getJSONObject("structures");java.util.Iterator<String> ids=objects.keys();
            while(ids.hasNext()){
                String id=ids.next();ChemistryDatabase.Substance substance=ChemistryDatabase.get().substance(id);if(substance==null)throw new IllegalArgumentException("Unknown substance "+id);
                JSONObject entry=objects.getJSONObject(id);JSONArray rows=entry.getJSONArray("atoms");if(rows.length()==0||rows.length()>80)throw new IllegalArgumentException("Invalid cell size");
                List<Site> sites=new ArrayList<>();Map<String,Integer> counts=new HashMap<>();
                for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);String symbol=row.getString("element");float x=(float)row.getDouble("x"),y=(float)row.getDouble("y"),z=(float)row.getDouble("z");if(Float.isNaN(x)||Float.isInfinite(x)||Float.isNaN(y)||Float.isInfinite(y)||Float.isNaN(z)||Float.isInfinite(z))throw new IllegalArgumentException("Invalid coordinates");sites.add(new Site(symbol,x,y,z));counts.put(symbol,counts.containsKey(symbol)?counts.get(symbol)+1:1);}
                int factor=0;for(Map.Entry<String,Integer> e:substance.atoms.entrySet()){int n=counts.containsKey(e.getKey())?counts.get(e.getKey()):0;if(n%e.getValue()!=0||n==0)throw new IllegalArgumentException("Invalid composition "+id);int f=n/e.getValue();if(factor!=0&&factor!=f)throw new IllegalArgumentException("Invalid composition "+id);factor=f;}
                if(counts.size()!=substance.atoms.size())throw new IllegalArgumentException("Extra elements "+id);
                String url=entry.getString("url");if(!url.startsWith("https://www.crystallography.net/cod/"))throw new IllegalArgumentException("Invalid source");cells.put(id,new Cell(url,entry.optString("note",""),sites));
            }
        }catch(Exception e){Log.e("NaochnoCrystals","Could not read crystal cells",e);return Collections.emptyMap();}
        return Collections.unmodifiableMap(cells);
    }
}
