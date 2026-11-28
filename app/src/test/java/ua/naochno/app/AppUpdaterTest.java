package ua.naochno.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class AppUpdaterTest {
    @Test public void comparesAllVersionComponentsNumerically(){
        assertTrue(AppUpdater.compareVersions("0.10.0","0.9.99")>0);
        assertTrue(AppUpdater.compareVersions("1.0.0","0.99.99")>0);
        assertTrue(AppUpdater.compareVersions("0.5.0","0.5.1")<0);
        assertEquals(0,AppUpdater.compareVersions("0.5.0","0.5.0"));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsNonReleaseTags(){AppUpdater.compareVersions("0.5.0-beta","0.5.0");}
}
