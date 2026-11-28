package ua.naochno.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class StructureCoverageTest {
    @Test public void everyCatalogEntryHasAnIdentifiedModel(){
        for(ChemistryDatabase.Substance substance:ChemistryDatabase.get().substances){
            assertTrue("Missing model for "+substance.id, MolecularStructures.get(substance.id)!=null || IonicSchemes.get(substance.id)!=null || CrystalStructures.get(substance.id)!=null);
        }
        assertNotNull(IonicSchemes.get("Na2SO4"));
        assertNotNull(IonicSchemes.get("Ag2SO3"));
        assertTrue(IonicSchemes.get("ZnH2").label.contains("не будова"));
        assertTrue(CrystalStructures.get("C3N4").note.contains("Метастабільна"));
    }
}
