package ua.naochno.app.physics.atomic;
import org.junit.Test;
import static org.junit.Assert.*;
import ua.naochno.app.physics.core.*;
public class AtomicTest {
  @Test
  public void photoeffectThresholdEnergyAndIntensity() {
    double work = 2 * AtomicModel.E;
    assertEquals(2.47968, AtomicModel.photonEnergy(500e-9) / AtomicModel.E, 1e-4);
    assertEquals(.47968, AtomicModel.kineticEnergy(500e-9, work) / AtomicModel.E, 1e-4);
    assertFalse(AtomicModel.emission(700e-9, work));
    assertEquals(0, AtomicModel.idealCurrentDensity(700e-9, 100, work, 0), 0);
    assertEquals(2 * AtomicModel.idealCurrentDensity(500e-9, 100, work, 0),
        AtomicModel.idealCurrentDensity(500e-9, 200, work, 0), 0);
    assertEquals(0, AtomicModel.idealCurrentDensity(500e-9, 200, work, .5), 0);
  }
  @Test
  public void hydrogenSpectrumConservesPhotonEnergy() {
    assertEquals(656, AtomicModel.transitionWavelength(3, 2) * 1e9, 1);
    assertEquals(AtomicModel.transitionEnergy(3, 2),
        AtomicModel.photonEnergy(AtomicModel.transitionWavelength(3, 2)), 1e-30);
    try {
      AtomicModel.transitionEnergy(2, 2);
      fail();
    } catch (IllegalArgumentException expected) {
    }
  }
  @Test
  public void setupsAreEditableAndSpatialIlluminationMatters() {
    AtomicLab lab = new AtomicLab();
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      for (SceneObject o : s.scene().objects)
        for (Measurement m : s.measurements(o.id)) assertTrue(Numbers.finite(m.value));
      Scene before = s.snapshot();
      SceneObject first = before.objects.get(0);
      s.apply(Commands.move(first.id, first.x + .1, first.y, first.angle));
      s.reset();
      assertSame(before, s.scene());
    }
    LabSession s = lab.createSession();
    s.open(lab.presets().get(0).scene);
    assertNotNull(AtomicLab.lightFor(s.scene(), s.scene().object("plate")));
    s.apply(Commands.move("plate", 1.35, 1.4, 0));
    assertNull(AtomicLab.lightFor(s.scene(), s.scene().object("plate")));
  }
}
