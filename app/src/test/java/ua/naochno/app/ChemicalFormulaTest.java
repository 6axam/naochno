package ua.naochno.app;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;
public class ChemicalFormulaTest {
    @Test public void expandsSubscriptsAndGroups(){assertEquals(Arrays.asList("H","H","O"),ChemicalFormula.atoms("H₂O"));assertEquals(Arrays.asList("Cu","N","O","O","O","N","O","O","O"),ChemicalFormula.atoms("Cu(NO₃)₂"));assertEquals(Arrays.asList("Cu","O","H","O","H"),ChemicalFormula.atoms("Cu(OH)₂↓"));}
    @Test public void allCatalogFormulasCanBeExpanded(){for(ReactionCatalog.Rule r:ReactionCatalog.RULES){assertFalse(ChemicalFormula.atoms(r.a).isEmpty());assertFalse(ChemicalFormula.atoms(r.b).isEmpty());for(String p:r.products)assertFalse(ChemicalFormula.atoms(p).isEmpty());}}
    @Test(expected=IllegalArgumentException.class) public void rejectsMalformedFormula(){ChemicalFormula.atoms("Cu(OH");}
}
