package ua.naochno.app.physics.magnetism;
import org.junit.Test;
import static org.junit.Assert.*;
import ua.naochno.app.physics.core.*;
public class MagnetismTest {
  @Test
  public void wireInverseRadiusAndCurrentSign() {
    Scene scene = Scene.empty().add(MagnetismLab.object("wire", "wire", 0, 0));
    double[] b = new double[3];
    new MagneticField(scene).sample(1, 0, null, b);
    double initial = b[1];
    new MagneticField(scene).sample(2, 0, null, b);
    assertEquals(initial / 2, b[1], 1e-15);
    new MagneticField(scene.replace(scene.object("wire").property("current", -5)))
        .sample(1, 0, null, b);
    assertEquals(-initial, b[1], 1e-15);
  }
  @Test
  public void dipoleSymmetryAndPoleReversal() {
    Scene scene = Scene.empty().add(MagnetismLab.object("m", "magnet", 0, 0));
    double[] a = new double[3], b = new double[3];
    MagneticField field = new MagneticField(scene);
    field.sample(.5, .3, null, a);
    field.sample(-.5, -.3, null, b);
    assertArrayEquals(a, b, 1e-15);
    new MagneticField(scene.replace(scene.object("m").property("reversed", true)))
        .sample(.5, .3, null, b);
    assertEquals(-a[0], b[0], 1e-15);
    assertEquals(-a[1], b[1], 1e-15);
  }
  @Test
  public void loopAndSolenoidMatchAnalyticAxis() {
    double[] b = new double[3];
    Scene loop = Scene.empty().add(MagnetismLab.object("l", "loop", 0, 0));
    new MagneticField(loop).sample(.3, 0, null, b);
    assertEquals(MagneticField.axisField(1, 1, .2, 0, .3), b[0], 1e-12);
    assertEquals(0, b[1], 1e-15);
    Scene solenoid = Scene.empty().add(MagnetismLab.object("l", "solenoid", 0, 0));
    new MagneticField(solenoid).sample(0, 0, null, b);
    assertEquals(MagneticField.axisField(1, 100, .2, .6, 0), b[0], Math.abs(b[0]) * .02);
  }
  @Test
  public void faradayConstantAndLinearFlux() {
    assertEquals(0, MagneticField.faraday(100, .01, .01, .1), 0);
    assertEquals(-2, MagneticField.faraday(100, .01, .012, .1), 1e-12);
  }
  @Test
  public void inductionMotionGalvanometerAndReset() {
    MagnetismLab lab = new MagnetismLab();
    MagnetismLab.Session session = (MagnetismLab.Session) lab.createSession();
    Preset experiment = lab.presets().get(3);
    session.open(experiment.scene);
    session.step(1.0 / 120);
    assertTrue(Math.abs(session.emf("pickup")) > 0);
    assertEquals(session.emf("pickup") / 11, session.meterCurrent("meter"), 1e-15);
    session.apply(Commands.property(
        "magnet", MagnetismLab.specification("magnet").property("moving"), false));
    session.step(1.0 / 120);
    assertEquals(0, session.emf("pickup"), 0);
    session.reset();
    assertSame(experiment.scene, session.scene());
    for (Preset p : lab.presets()) {
      session.open(p.scene);
      for (SceneObject o : p.scene.objects)
        for (Measurement m : session.measurements(o.id)) assertTrue(Numbers.finite(m.value));
    }
  }
}
