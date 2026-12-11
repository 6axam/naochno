package ua.naochno.app.physics.waves;
import static org.junit.Assert.*;

import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class WaveTest {
  @Test
  public void travellingSuperpositionAndWavelength() {
    assertEquals(2, WaveModel.wavelength(4, 2), 0);
    double a = WaveModel.travelling(.1, 2, 4, .2, .13, 0);
    assertEquals(2 * a, a + a, 1e-12);
    assertEquals(0, a + WaveModel.travelling(.1, 2, 4, .2, .13, Math.PI), 1e-12);
  }
  @Test
  public void standingNodesAndBoundedAmplitude() {
    for (int k = 0; k < 100; k++) {
      double t = k * .017;
      for (int j = 0; j <= 3; j++) assertEquals(0, WaveModel.standing(.2, 2, 3, 3, j, t, 0), 1e-12);
      assertTrue(Math.abs(WaveModel.standing(.2, 2, 3, 3, .45, t, 0)) <= .2);
    }
  }
  @Test
  public void presetsResetAndEdit() {
    WaveLab lab = new WaveLab();
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      Scene baseline = s.scene();
      s.step(.01);
      assertTrue(WaveLab.time(s.scene()) > 0);
      assertFalse(s.canUndo());
      s.reset();
      assertSame(baseline, s.scene());
      for (SceneObject o : s.scene().objects)
        for (Measurement m : s.measurements(o.id)) assertTrue(Numbers.finite(m.value));
    }
    try {
      WaveModel.wavelength(1, 0);
      fail();
    } catch (IllegalArgumentException expected) {
    }
    LabSession s = lab.createSession();
    s.open(lab.presets().get(0).scene);
    s.apply(Commands.property("source", WaveLab.WATER.property("frequency"), 4));
    assertEquals(.5, s.measurements("source").get(3).value, 1e-12);
    try {
      s.step(1);
      fail();
    } catch (IllegalArgumentException expected) {
    }
  }
  @Test
  public void mediaAreSeparatedAndPulseHasNoFictitiousFrequency() {
    WaveLab lab = new WaveLab();
    LabSession s = lab.createSession();
    s.open(lab.presets().get(0).scene);
    Scene before = s.scene();
    try {
      s.apply(
          Commands.add(new SceneObject("air", "speaker", 1, 1, 0, false, WaveLab.AIR.defaults())));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(before, s.scene());
    s.open(Scene.empty().add(
        new SceneObject("pulse", "pulse", 0, 0, 0, false, WaveLab.PULSE.defaults())));
    s.step(.01);
    assertEquals(3, s.measurements("pulse").size());
    assertEquals(.12, s.measurements("pulse").get(1).value, 0);
  }
}
