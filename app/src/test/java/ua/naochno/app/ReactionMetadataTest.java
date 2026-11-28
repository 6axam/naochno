package ua.naochno.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class ReactionMetadataTest {
    @Test public void preservesKnownPrecipitateForImportedEquation(){assertEquals("↓",ReactionMetadata.marks(ChemistryDatabase.get().reaction("R033")).get("AgCl"));}
    @Test public void doesNotApplyMarkersToUnrelatedReaction(){assertTrue(ReactionMetadata.marks(ChemistryDatabase.get().reaction("R001")).isEmpty());}
}
