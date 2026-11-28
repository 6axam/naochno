package ua.naochno.app;

import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Verified offline 2D structures, indexed by exact substance ID, not formula. */
final class MolecularStructures {
    static final class Atom {final String element;final float x,y;final int charge;Atom(String e,float x,float y,int charge){element=e;this.x=x;this.y=y;this.charge=charge;}}
    static final class Bond {final int a,b,order;final String stereo;Bond(int a,int b,int order,String stereo){this.a=a;this.b=b;this.order=order;this.stereo=stereo;}}
    static final class Structure {
        final String id,source,form;final List<Atom> atoms;final List<Bond> bonds;final int[] atomToFormula,formulaToAtom;
        Structure(String id,String source,String form,List<Atom> atoms,List<Bond> bonds,int[] map){this.id=id;this.source=source;this.form=form;this.atoms=Collections.unmodifiableList(atoms);this.bonds=Collections.unmodifiableList(bonds);atomToFormula=map;formulaToAtom=new int[map.length];for(int i=0;i<map.length;i++)formulaToAtom[map[i]]=i;}
    }
    private static final class Holder {static final Map<String,Structure> DATA=load();}
    static Structure get(String id){return id==null?null:Holder.DATA.get(id);}
    static Map<String,Structure> all(){return Holder.DATA;}
    private static Map<String,Structure> load(){
        Map<String,Structure> result=new HashMap<>();
        try(InputStream input=MolecularStructures.class.getResourceAsStream("molecular_structures.json")){
            if(input==null)throw new IllegalStateException("Missing molecular_structures.json");StringBuilder text=new StringBuilder();
            try(InputStreamReader reader=new InputStreamReader(input,StandardCharsets.UTF_8)){char[] buffer=new char[4096];int n;while((n=reader.read(buffer))!=-1)text.append(buffer,0,n);}
            JSONObject root=new JSONObject(text.toString());if(root.getInt("schema_version")!=1)throw new IllegalArgumentException("Unsupported structure schema");
            JSONObject structures=root.getJSONObject("structures");java.util.Iterator<String> ids=structures.keys();
            while(ids.hasNext()){
                String id=ids.next();JSONObject entry=structures.getJSONObject(id);ChemistryDatabase.Substance substance=ChemistryDatabase.get().substance(id);if(substance==null)throw new IllegalArgumentException("Unknown structure "+id);
                JSONObject sourceInfo=entry.getJSONObject("source");String source=sourceInfo.getString("url"),form=sourceInfo.optString("form","");if(!source.startsWith("https://"))throw new IllegalArgumentException("Invalid source "+id);
                JSONArray rows=entry.getJSONArray("atoms");if(rows.length()!=substance.atomCount)throw new IllegalArgumentException("Atom count "+id);
                float[] xs=new float[rows.length()],ys=new float[rows.length()];String[] elements=new String[rows.length()];int[] charges=new int[rows.length()];float minX=Float.POSITIVE_INFINITY,maxX=Float.NEGATIVE_INFINITY,minY=Float.POSITIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;
                Map<String,ArrayDeque<Integer>> positions=new HashMap<>();List<String> expected=substance.atomSymbols();for(int i=0;i<expected.size();i++){ArrayDeque<Integer> q=positions.get(expected.get(i));if(q==null){q=new ArrayDeque<>();positions.put(expected.get(i),q);}q.add(i);}
                int[] mapping=new int[rows.length()];
                for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);String element=row.getString("element");ArrayDeque<Integer> q=positions.get(element);if(q==null||q.isEmpty())throw new IllegalArgumentException("Atom identity "+id);mapping[i]=q.removeFirst();elements[i]=element;charges[i]=row.optInt("charge",0);if(Math.abs(charges[i])>6)throw new IllegalArgumentException("Charge "+id);xs[i]=(float)row.getDouble("x");ys[i]=(float)row.getDouble("y");if(Float.isNaN(xs[i])||Float.isInfinite(xs[i])||Float.isNaN(ys[i])||Float.isInfinite(ys[i]))throw new IllegalArgumentException("Coordinates "+id);minX=Math.min(minX,xs[i]);maxX=Math.max(maxX,xs[i]);minY=Math.min(minY,ys[i]);maxY=Math.max(maxY,ys[i]);}
                for(ArrayDeque<Integer> q:positions.values())if(!q.isEmpty())throw new IllegalArgumentException("Missing atoms "+id);
                float extent=Math.max(maxX-minX,maxY-minY);if(extent==0)extent=1;List<Atom> atoms=new ArrayList<>();for(int i=0;i<rows.length();i++)atoms.add(new Atom(elements[i],(xs[i]-(minX+maxX)/2)/extent,-(ys[i]-(minY+maxY)/2)/extent,charges[i]));
                JSONArray edges=entry.getJSONArray("bonds");List<Bond> bonds=new ArrayList<>();Set<String> seen=new HashSet<>();
                for(int i=0;i<edges.length();i++){JSONObject edge=edges.getJSONObject(i);int a=edge.getInt("a"),b=edge.getInt("b"),order=edge.getInt("order");if(a<0||b<0||a>=atoms.size()||b>=atoms.size()||a==b||order<1||order>4||!seen.add(Math.min(a,b)+":"+Math.max(a,b)))throw new IllegalArgumentException("Bond "+id);String stereo=edge.optString("stereo","");if(!stereo.isEmpty()&&!stereo.equals("wavy")&&!stereo.equals("wedge-up")&&!stereo.equals("wedge-down"))throw new IllegalArgumentException("Stereo "+id);bonds.add(new Bond(a,b,order,stereo));}
                result.put(id,new Structure(id,source,form,atoms,bonds,mapping));
            }
        }catch(Exception e){Log.e("NaochnoStructures","Could not read verified structures",e);return Collections.emptyMap();}
        return Collections.unmodifiableMap(result);
    }
}
