package ua.naochno.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class MolecularStructuresTest {
    @Test public void structuresAreLinkedToExactSubstanceIdentities(){
        assertEquals(101,MolecularStructures.all().size());
        for(MolecularStructures.Structure s:MolecularStructures.all().values()){
            ChemistryDatabase.Substance substance=ChemistryDatabase.get().substance(s.id);assertNotNull(substance);assertEquals(substance.atomCount,s.atoms.size());assertTrue(s.source.startsWith("https://"));
            for(MolecularStructures.Bond b:s.bonds){assertTrue(b.a>=0&&b.a<s.atoms.size());assertTrue(b.b>=0&&b.b<s.atoms.size());assertTrue(b.order>=1&&b.order<=4);}
        }
    }
    @Test public void waterUsesMeasuredApproximateAngle(){
        MolecularStructures.Structure water=MolecularStructures.get("H2O");MolecularStructures.Atom h1=null,h2=null,o=null;
        for(MolecularStructures.Atom atom:water.atoms){if(atom.element.equals("O"))o=atom;else if(h1==null)h1=atom;else h2=atom;}
        double ax=h1.x-o.x,ay=h1.y-o.y,bx=h2.x-o.x,by=h2.y-o.y;double angle=Math.toDegrees(Math.acos((ax*bx+ay*by)/(Math.hypot(ax,ay)*Math.hypot(bx,by))));assertEquals(104.5,angle,0.1);
    }
    @Test public void knownBondsAndDifferentIsomers(){
        MolecularStructures.Structure water=MolecularStructures.get("H2O");assertNotNull(water);assertEquals(3,water.atoms.size());assertEquals(2,water.bonds.size());
        assertEquals(2,MolecularStructures.get("O2").bonds.get(0).order);assertEquals(3,MolecularStructures.get("N2").bonds.get(0).order);
        assertNotEquals(MolecularStructures.get("C6H12O6").source,MolecularStructures.get("C6H12O6_239").source);assertNull(MolecularStructures.get("NaCl"));
    }
}
