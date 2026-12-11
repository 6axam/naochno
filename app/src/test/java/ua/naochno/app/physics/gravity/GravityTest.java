package ua.naochno.app.physics.gravity;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class GravityTest {
  @Test
  public void fastBodyCannotCrossThroughCollisionRadius() {
    List<NBodySolver.Body> bodies =
        Arrays.asList(new NBodySolver.Body("earth", 5.9722e24, 6.371e6, 0, 0, 0, 0, true),
            new NBodySolver.Body("fast", 1000, 1, 1e8, 0, -1e7, 0, false));
    assertEquals(NBodySolver.Result.COLLISION, NBodySolver.step(bodies, 20));
  }
  @Test
  public void inverseSquareAndCircularBenchmarks() {
    assertEquals(4, NBodySolver.force(1, 1, 1) / NBodySolver.force(1, 1, 2), 1e-12);
    assertEquals(1020, NBodySolver.circularSpeed(5.9722e24, 3.844e8), 5);
    assertEquals(27.3 * 86400, NBodySolver.period(5.9722e24 + 7.342e22, 3.844e8), 86400);
  }
  @Test
  public void verletConservesOrbitEnergyAndClosesOrbit() {
    double m = 5.9722e24, r = 3.844e8, v = NBodySolver.circularSpeed(m, r),
           period = NBodySolver.period(m, r);
    NBodySolver.Body earth = new NBodySolver.Body("e", m, 6.371e6, 0, 0, 0, 0, true),
                     sat = new NBodySolver.Body("s", 1000, 1, r, 0, 0, v, false);
    List<NBodySolver.Body> b = Arrays.asList(earth, sat);
    double e = NBodySolver.energy(b);
    for (int i = 0; i < 2400; i++)
      assertEquals(NBodySolver.Result.OK, NBodySolver.step(b, period / 2400));
    assertEquals(r, sat.x, r * .001);
    assertEquals(0, sat.y, r * .001);
    assertEquals(e, NBodySolver.energy(b), Math.abs(e) * 1e-5);
  }
  @Test
  public void movingTwoBodySystemConservesMomentumAcrossSeveralOrbits() {
    double m = 5.9722e24, moon = 7.342e22, r = 3.844e8, v = NBodySolver.circularSpeed(m + moon, r),
           t = NBodySolver.period(m + moon, r);
    List<NBodySolver.Body> b =
        Arrays.asList(new NBodySolver.Body("e", m, 6.371e6, 0, 0, 0, -v * moon / (m + moon), false),
            new NBodySolver.Body("m", moon, 1.7374e6, r, 0, 0, v * m / (m + moon), false));
    double energy = NBodySolver.energy(b);
    for (int i = 0; i < 4800; i++)
      assertEquals(NBodySolver.Result.OK, NBodySolver.step(b, t / 1200));
    assertEquals(0, NBodySolver.momentumX(b), 1e14);
    assertEquals(0, NBodySolver.momentumY(b), 1e14);
    assertEquals(energy, NBodySolver.energy(b), Math.abs(energy) * 1e-4);
  }
  @Test
  public void collisionAndResourceLimitAreExplicit() {
    List<NBodySolver.Body> b =
        Arrays.asList(new NBodySolver.Body("a", 1e20, 100, 0, 0, 0, 0, false),
            new NBodySolver.Body("b", 1e20, 100, 0, 0, 0, 0, false));
    assertEquals(NBodySolver.Result.COLLISION, NBodySolver.step(b, 1));
    b = Arrays.asList(new NBodySolver.Body("a", 1e20, 1, 0, 0, 0, 0, false),
        new NBodySolver.Body("b", 1e20, 1, 100, 0, 0, 0, false));
    assertEquals(NBodySolver.Result.STEP_TOO_LARGE, NBodySolver.step(b, 1e9));
  }
  @Test
  public void presetsCanRunEditAndReset() {
    GravityLab lab = new GravityLab();
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      for (int i = 0; i < 120; i++) s.step(1.0 / 120);
      assertFalse(s.scene().state.containsKey("stopped"));
      for (Measurement m : s.measurements("orbiter")) assertTrue(Numbers.finite(m.value));
      s.reset();
      assertSame(p.scene, s.scene());
      s.apply(Commands.property(
          "orbiter", GravityLab.spec(s.scene().object("orbiter").typeId).property("vy"), 500.0));
      assertTrue(s.undo());
      assertSame(p.scene, s.scene());
    }
  }
}
