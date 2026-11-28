package ua.naochno.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class CrystalStructuresTest {
    @Test public void cellsHaveVerifiedCompositionAndSource(){
        assertEquals(95,CrystalStructures.all().size());
        assertEquals(8,CrystalStructures.get("NaCl").sites.size());
        assertEquals(30,CrystalStructures.get("Fe2O3").sites.size());
        for(CrystalStructures.Cell cell:CrystalStructures.all().values())assertTrue(cell.url.startsWith("https://www.crystallography.net/cod/"));
    }
}
