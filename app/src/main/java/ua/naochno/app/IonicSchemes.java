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

/** Explicit ion-component drawings. These are not crystalline cells or reactions. */
final class IonicSchemes {
    static final class Atom {final String element;final float x,y;Atom(String e,float x,float y){element=e;this.x=x;this.y=y;}}
    static final class Bond {final int a,b,order;Bond(int a,int b,int order){this.a=a;this.b=b;this.order=order;}}
    static final class Component {final List<Atom> atoms;final List<Bond> bonds;final int charge;Component(List<Atom>a,List<Bond>b,int c){atoms=Collections.unmodifiableList(a);bonds=Collections.unmodifiableList(b);charge=c;}}
    static final class Scheme {final List<Component> components;final String label;Scheme(List<Component> c,String label){components=Collections.unmodifiableList(c);this.label=label;}}
    private static final class Holder {static final Map<String,Scheme> DATA=load();}
    static Scheme get(String id){return Holder.DATA.get(id);}
    static Map<String,Scheme> all(){return Holder.DATA;}
    private static Map<String,Scheme> load(){
        Map<String,Scheme> result=new HashMap<>();
        try(InputStream input=IonicSchemes.class.getResourceAsStream("ionic_schemes.json")){
            if(input==null)throw new IllegalStateException("Missing ion schemes");StringBuilder str=new StringBuilder();try(InputStreamReader reader=new InputStreamReader(input,StandardCharsets.UTF_8)){char[] b=new char[4096];int n;while((n=reader.read(b))!=-1)str.append(b,0,n);}
            JSONObject structures=new JSONObject(str.toString()).getJSONObject("structures");java.util.Iterator<String> ids=structures.keys();
            while(ids.hasNext()){
                String id=ids.next();ChemistryDatabase.Substance substance=ChemistryDatabase.get().substance(id);if(substance==null)throw new IllegalArgumentException("Unknown substance: "+id);
                JSONArray inputComponents=structures.getJSONObject(id).getJSONArray("components");List<Component> components=new ArrayList<>();Map<String,Integer> counts=new HashMap<>();int totalCharge=0;
                for(int k=0;k<inputComponents.length();k++){
                    JSONObject comp=inputComponents.getJSONObject(k);int charge=comp.getInt("charge");totalCharge+=charge;JSONArray aa=comp.getJSONArray("atoms"),bb=comp.getJSONArray("bonds");if(aa.length()==0||aa.length()>30)throw new IllegalArgumentException("Invalid component");
                    List<Atom> atoms=new ArrayList<>();float minX=Float.POSITIVE_INFINITY,maxX=Float.NEGATIVE_INFINITY,minY=Float.POSITIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;
                    for(int i=0;i<aa.length();i++){JSONObject row=aa.getJSONObject(i);String e=row.getString("element");float x=(float)row.getDouble("x"),y=(float)row.getDouble("y");if(Float.isNaN(x)||Float.isInfinite(x)||Float.isNaN(y)||Float.isInfinite(y))throw new IllegalArgumentException("Invalid coordinate");counts.put(e,counts.containsKey(e)?counts.get(e)+1:1);atoms.add(new Atom(e,x,y));minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);}
                    float extent=Math.max(maxX-minX,maxY-minY);if(extent<.001f)extent=1;List<Atom> normalized=new ArrayList<>();for(Atom atom:atoms)normalized.add(new Atom(atom.element,(atom.x-(minX+maxX)/2)/extent,-(atom.y-(minY+maxY)/2)/extent));
                    List<Bond> bonds=new ArrayList<>();for(int i=0;i<bb.length();i++){JSONObject row=bb.getJSONObject(i);int a=row.getInt("a"),b=row.getInt("b"),order=row.getInt("order");if(a<0||b<0||a>=aa.length()||b>=aa.length()||a==b||order<1||order>3)throw new IllegalArgumentException("Invalid bond");bonds.add(new Bond(a,b,order));}
                    components.add(new Component(normalized,bonds,charge));
                }
                if(totalCharge!=0||!counts.equals(substance.atoms))throw new IllegalArgumentException("Ion composition/charge "+id);String label=structures.getJSONObject(id).optString("label","");if(label.isEmpty()||label.equals("Схема іонів"))label="Умовна схема іонів";result.put(id,new Scheme(components,label));
            }
        }catch(Exception e){Log.e("NaochnoIons","Could not read ion schemes",e);return Collections.emptyMap();}
        return Collections.unmodifiableMap(result);
    }
}
