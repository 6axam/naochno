package ua.naochno.app.physics.relativity;
import org.junit.Test;
import static org.junit.Assert.*;
import ua.naochno.app.physics.core.*;
public class RelativityTest {
  @Test
  public void gammaAndLength() {
    assertEquals(1, RelativityModel.gamma(0), 0);
    assertEquals(1.25, RelativityModel.gamma(.6), 1e-14);
    assertEquals(1.6, RelativityModel.contracted(2, .6), 1e-14);
    for (double b : new double[] {1, -1, Double.NaN, Double.POSITIVE_INFINITY}) try {
        RelativityModel.gamma(b);
        fail();
      } catch (IllegalArgumentException expected) {
      }
  }
  @Test
  public void transformsInverseLightAndInterval() {
    for (double b : new double[] {0, .6, .99, -.6}) {
      double x = 1.4, t = 8e-9, xp = RelativityModel.transformedX(x, t, b),
             tp = RelativityModel.transformedT(x, t, b);
      assertEquals(x, RelativityModel.transformedX(xp, tp, -b), 1e-12);
      assertEquals(t, RelativityModel.transformedT(xp, tp, -b), 1e-20);
      assertEquals(RelativityModel.interval(x, t), RelativityModel.interval(xp, tp), 1e-12);
      double lightX = RelativityModel.C * t;
      assertEquals(RelativityModel.C,
          RelativityModel.transformedX(lightX, t, b) / RelativityModel.transformedT(lightX, t, b),
          1e-4);
    }
  }
  @Test
  public void lightClockHasInvariantSpeedBetweenBounces() {
    double beta = .6, t = 1e-10, dt = 1e-12, h = .5,
           dy = RelativityModel.lightClockY(t + dt, beta, h)
        - RelativityModel.lightClockY(t, beta, h),
           dx = beta * RelativityModel.C * dt;
    assertEquals(RelativityModel.C, Math.hypot(dx, dy) / dt, .01);
  }
  @Test
  public void presetsEditStepReset() {
    RelativityLab lab = new RelativityLab();
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      s.step(.01);
      assertTrue(RelativityLab.time(s.scene()) > 0);
      s.reset();
      assertEquals(0, RelativityLab.time(s.scene()), 0);
      s.apply(Commands.property("train", RelativityLab.TRAIN.property("beta"), 0));
      for (Measurement m : s.measurements("train")) assertTrue(Numbers.finite(m.value));
    }
  }
}
