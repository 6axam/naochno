package ua.naochno.app.physics.core.ui;
import static org.junit.Assert.*;
import org.junit.Test;
public class DoubleTapSequenceTest {
  @Test public void onlyNearbySecondTapOnSameItemOpensProperties() {
    DoubleTapSequence taps=new DoubleTapSequence();
    assertFalse(taps.tap("lamp",1000,10,10,300,24));
    assertTrue(taps.tap("lamp",1200,12,10,300,24));
    assertFalse(taps.tap("lamp",1300,12,10,300,24));
    assertFalse(taps.tap("other",1400,12,10,300,24));
    assertFalse(taps.tap("other",1800,12,10,300,24));
    assertFalse(taps.tap("other",1900,80,10,300,24));
    taps.clear();assertFalse(taps.tap("other",2000,80,10,300,24));
    assertFalse(taps.tap(null,2050,80,10,300,24));
  }
}
