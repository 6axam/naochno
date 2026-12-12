package ua.naochno.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Formula-unit geometry. Only bonds present in a curated structure or ion are used. */
final class ReactionGeometry {
    static final class Edge {
        final int a,b,order; final String stereo;
        Edge(int a,int b,int order,String stereo){this.a=a;this.b=b;this.order=order;this.stereo=stereo;}
    }
    static final class Ion {
        final int[] atoms; final int charge;
        Ion(int[] atoms,int charge){this.atoms=atoms;this.charge=charge;}
    }
    final float[] x,y;
    final List<Edge> bonds=new ArrayList<>();
    final List<Ion> ions=new ArrayList<>();
    ReactionGeometry(ChemistryDatabase.Substance s,float density){
        List<String> formula=s.atomSymbols();int count=formula.size();x=new float[count];y=new float[count];
        MolecularStructures.Structure structure=MolecularStructures.get(s.id);
        if(structure!=null){
            float size=density*(count>16?200:count>8?160:count>3?140:90);
            for(int i=0;i<count;i++){MolecularStructures.Atom a=structure.atoms.get(structure.formulaToAtom[i]);x[i]=a.x*size;y[i]=a.y*size;if(a.charge!=0)ions.add(new Ion(new int[]{i},a.charge));}
            for(MolecularStructures.Bond b:structure.bonds)bonds.add(new Edge(structure.atomToFormula[b.a],structure.atomToFormula[b.b],b.order,b.stereo));
            return;
        }
        IonicSchemes.Scheme scheme=IonicSchemes.get(s.id);
        if(scheme!=null){
            Map<String,java.util.ArrayDeque<Integer>> slots=new HashMap<>();for(int i=0;i<count;i++){String element=formula.get(i);java.util.ArrayDeque<Integer> queue=slots.get(element);if(queue==null){queue=new java.util.ArrayDeque<>();slots.put(element,queue);}queue.add(i);}
            int n=scheme.components.size(),columns=Math.min(4,(int)Math.ceil(Math.sqrt(n*1.5))),rows=(n+columns-1)/columns;
            for(int k=0;k<n;k++){
                IonicSchemes.Component component=scheme.components.get(k);int row=k/columns,col=k%columns,inRow=Math.min(columns,n-row*columns);int[] indices=new int[component.atoms.size()];
                for(int i=0;i<indices.length;i++){IonicSchemes.Atom a=component.atoms.get(i);int idx=slots.get(a.element).removeFirst();indices[i]=idx;x[idx]=density*((col-(inRow-1)/2f)*48+a.x*37);y[idx]=density*((row-(rows-1)/2f)*48+a.y*37);}
                for(IonicSchemes.Bond b:component.bonds)bonds.add(new Edge(indices[b.a],indices[b.b],b.order,""));
                if(component.charge!=0)ions.add(new Ion(indices,component.charge));
            }
            return;
        }
        int columns=Math.min(count,Math.max(2,(int)Math.ceil(Math.sqrt(count*1.5)))),rows=(count+columns-1)/columns;
        for(int i=0;i<count;i++){int row=i/columns,col=i%columns,inRow=Math.min(columns,count-row*columns);x[i]=density*(col-(inRow-1)/2f)*22;y[i]=density*(row-(rows-1)/2f)*22;}
    }
}
