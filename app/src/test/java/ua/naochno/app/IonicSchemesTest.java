package ua.naochno.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class IonicSchemesTest {
    @Test public void allSchemesLoadWithBalancedComposition(){
        assertEquals(126,IonicSchemes.all().size());
        IonicSchemes.Scheme sulphate=IonicSchemes.get("Al2(SO4)3");assertNotNull(sulphate);assertEquals(5,sulphate.components.size());
        IonicSchemes.Scheme hydrate=IonicSchemes.get("Na2SO4·10H2O");assertNotNull(hydrate);assertEquals(13,hydrate.components.size());
    }
}
