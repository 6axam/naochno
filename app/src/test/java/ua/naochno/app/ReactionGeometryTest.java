package ua.naochno.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class ReactionGeometryTest {
    @Test public void geometryKeepsEveryFormulaAtomAndOnlyCuratedBonds() {
        for (ChemistryDatabase.Substance substance : ChemistryDatabase.get().substances) {
            ReactionGeometry g = new ReactionGeometry(substance, 1);
            assertEquals(substance.id, substance.atomCount, g.x.length);
            int expected = 0;
            MolecularStructures.Structure molecule = MolecularStructures.get(substance.id);
            IonicSchemes.Scheme ions = IonicSchemes.get(substance.id);
            if (molecule != null) expected = molecule.bonds.size();
            else if (ions != null) for (IonicSchemes.Component component : ions.components) expected += component.bonds.size();
            assertEquals(substance.id, expected, g.bonds.size());
            for (ReactionGeometry.Edge edge : g.bonds) {
                assertTrue(substance.id, edge.a >= 0 && edge.a < g.x.length && edge.b >= 0 && edge.b < g.x.length && edge.a != edge.b);
            }
            int charge = 0;
            for (ReactionGeometry.Ion ion : g.ions) charge += ion.charge;
            assertEquals(substance.id, 0, charge);
        }
    }
    @Test public void ionGeometryRetainsChargedComponents() {
        ChemistryDatabase.Substance salt = ChemistryDatabase.get().substance("NaCl");
        ReactionGeometry geometry = new ReactionGeometry(salt, 1);
        assertEquals(2, geometry.ions.size());
        assertEquals(0, geometry.bonds.size());
        assertNotEquals(geometry.ions.get(0).charge, geometry.ions.get(1).charge);
    }
}
