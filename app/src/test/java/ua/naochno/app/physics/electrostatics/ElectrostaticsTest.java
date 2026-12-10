package ua.naochno.app.physics.electrostatics;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import ua.naochno.app.physics.core.*;
public class ElectrostaticsTest {
  @Test
  public void inverseSquareSuperpositionAndSymmetry() {
    Scene one = Scene.empty().add(ElectrostaticsLab.object("a", "positive", 0, 0));
    double[] field = new double[3];
    ElectrostaticSolver.field(one, 1, 0, null, field);
    double first = field[0];
    ElectrostaticSolver.field(one, 2, 0, null, field);
    assertEquals(first / 4, field[0], 1e-12);
    Scene two = one.add(ElectrostaticsLab.object("b", "positive", 2, 0));
    ElectrostaticSolver.field(two, 1, 0, null, field);
    assertEquals(0, field[0], 1e-12);
    assertEquals(0, field[1], 0);
    assertTrue(field[2] > 0);
    Scene dipole = two.replace(two.object("b").property("charge", -10e-9));
    ElectrostaticSolver.field(dipole, 1, 0, null, field);
    assertEquals(2 * first, field[0], 1e-12);
    assertEquals(0, field[2], 1e-12);
  }
  @Test
  public void noSourcesSelfFieldAndTestChargeFeedback() {
    double[] field = new double[3];
    ElectrostaticSolver.field(Scene.empty(), 0, 0, null, field);
    assertArrayEquals(new double[3], field, 0);
    Scene scene = Scene.empty()
                      .add(ElectrostaticsLab.object("a", "positive", 0, 0))
                      .add(ElectrostaticsLab.object("test", "test-charge", 1, 0));
    ElectrostaticSolver.field(scene, 0, 0, "a", field);
    assertArrayEquals(new double[3], field, 0);
    ElectrostaticSolver.field(scene, 0, 0, null, field);
    for (double value : field) assertTrue(Numbers.finite(value));
    assertEquals(0, field[0], 0);
  }
  @Test
  public void dielectricAndIdealPlates() {
    double[] field = new double[3];
    Scene one = Scene.empty().add(ElectrostaticsLab.object("a", "positive", 0, 0));
    ElectrostaticSolver.field(one, 1, 0, null, field);
    double first = field[0];
    Scene dielectric = one.add(ElectrostaticsLab.object("eps", "dielectric", 0, 1));
    ElectrostaticSolver.field(dielectric, 1, 0, null, field);
    assertEquals(first / 2, field[0], 1e-12);
    Scene plates = Scene.empty().add(ElectrostaticsLab.object("p", "plates", 1, 1));
    ElectrostaticSolver.field(plates, 1, 1, null, field);
    assertEquals(200, field[0], 0);
    ElectrostaticSolver.field(plates, 0, 1, null, field);
    assertEquals(0, field[0], 0);
  }
  @Test
  public void dynamicsEditingResetAndSnapshots() {
    ElectrostaticsLab lab = new ElectrostaticsLab();
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      assertFalse(s.measurements(p.scene.objects.get(0).id).isEmpty());
      s.step(1.0 / 120);
      s.reset();
      assertSame(p.scene, s.scene());
    }
    LabSession s = lab.createSession();
    Scene original =
        Scene.empty()
            .add(ElectrostaticsLab.object("a", "positive", 0, 0))
            .add(ElectrostaticsLab.object("b", "positive", 1, 0).property("mobile", true));
    s.open(original);
    for (int i = 0; i < 120; i++) s.step(1.0 / 120);
    assertTrue(s.scene().object("b").x > 1);
    assertEquals(1, original.object("b").x, 0);
    s.reset();
    assertSame(original, s.scene());
  }
}
