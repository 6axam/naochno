package ua.naochno.app.physics.optics;
import static org.junit.Assert.*;

import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class OpticsTest {
  @Test public void flashlightHasThreeRaysStartingAtItsPosition() {
    SceneObject light = OpticsLab.object("light", "flashlight", .125, .35);
    OpticsSolver.Result result = new OpticsSolver().trace(Scene.empty().add(light));
    assertEquals(3, result.rays);
    for (OpticsSolver.Segment ray : result.segments) {
      assertEquals(light.x, ray.x1, 1e-9);
      assertEquals(light.y, ray.y1, 1e-9);
    }
    assertEquals(.03, OpticsLab.object("lens", "converging", 0, 0).number("aperture"), 1e-9);
  }
  @Test public void parallelBeamStartsWithFiveParallelRays() {
    SceneObject beam = OpticsLab.object("beam", "beam", 0, 0);
    OpticsSolver.Result result = new OpticsSolver().trace(Scene.empty().add(beam));
    assertEquals(5, result.rays);
    for (OpticsSolver.Segment segment : result.segments)
      assertEquals(segment.y1, segment.y2, 1e-9);
  }
  @Test public void refractingSurfaceChangesRayDirection() {
    Scene scene = Scene.empty()
        .add(OpticsLab.object("laser", "laser", .01, .01).transform(.01, .01, Math.PI / 6))
        .add(OpticsLab.object("surface", "interface", .03, .022).property("aperture", .1));
    OpticsSolver.Result result = new OpticsSolver().trace(scene);
    boolean bent = false;
    for (int i = 1; i < result.segments.size(); i++) {
      OpticsSolver.Segment a = result.segments.get(i - 1), b = result.segments.get(i);
      if ("surface".equals(a.hitObject) && a.sourceId.equals(b.sourceId)
          && Math.abs(Math.atan2(a.y2-a.y1, a.x2-a.x1) - Math.atan2(b.y2-b.y1, b.x2-b.x1)) > .01)
        bent = true;
    }
    assertTrue(bent);
  }
  @Test public void rotationSnapCanBeEnabledAndDisabled() {
    assertEquals(Math.PI / 8, RotationSnap.apply(Math.toRadians(24), true), 1e-12);
    assertEquals(Math.toRadians(24), RotationSnap.apply(Math.toRadians(24), false), 1e-12);
    assertEquals(-Math.PI / 4, RotationSnap.apply(Math.toRadians(-43), true), 1e-12);
  }
  @Test
  public void reflectionRefractionAndCriticalAngle() {
    double a = Math.PI / 6;
    double[] reflected = OpticsSolver.reflect(Math.cos(a), Math.sin(a), 1, 0);
    assertEquals(-Math.cos(a), reflected[0], 1e-12);
    assertEquals(Math.sin(a), reflected[1], 1e-12);
    double[] refracted = OpticsSolver.refract(Math.cos(a), Math.sin(a), 1, 0, 1, 1.5);
    assertEquals(19.4712206, Math.toDegrees(Math.atan2(refracted[1], refracted[0])), 1e-6);
    double critical = Math.asin(1 / 1.5);
    assertEquals(41.8103149, Math.toDegrees(critical), 1e-6);
    assertNull(
        OpticsSolver.refract(Math.cos(critical + .01), Math.sin(critical + .01), 1, 0, 1.5, 1));
  }
  @Test
  public void thinLensImageAndParallelFocus() {
    double[] image = OpticsSolver.thinLensImage(.1, .2, .03);
    assertEquals(.2, image[0], 1e-12);
    assertEquals(-.03, image[1], 1e-12);
    assertNull(OpticsSolver.thinLensImage(.1, .1, .03));
    Scene scene = Scene.empty()
                      .add(OpticsLab.object("a", "arrow", .5, .8).property("height", .12))
                      .add(OpticsLab.object("l", "converging", 1.5, .8).property("focal", .5).property("aperture", .8));
    OpticsSolver.Result r = new OpticsSolver().trace(scene);
    assertEquals(1, r.images.size());
    assertEquals(2.5, r.images.get(0).x, 1e-6);
    assertEquals(.92, r.images.get(0).y, 1e-6);
    assertEquals(.8, r.images.get(0).baseY, 1e-6);
    assertEquals(-1, (r.images.get(0).y - r.images.get(0).baseY) / (-.12), 1e-6);
  }
  @Test
  public void screenStopsPhysicalRaysAndRotationRetraces() {
    OpticsLab lab = new OpticsLab();
    LabSession session = lab.createSession();
    Scene s = Scene.empty()
                  .add(OpticsLab.object("laser", "laser", .2, .8))
                  .add(OpticsLab.object("s", "screen", 1, .8))
                  .add(OpticsLab.object("back", "screen", 2, .8));
    session.open(s);
    OpticsSolver.Result before = ((OpticsLab.Session) session).result();
    assertTrue(before.hits.size() > 0);
    for (OpticsSolver.ScreenHit hit : before.hits) assertEquals("s", hit.id);
    session.apply(Commands.move("s", 1, 3, 0));
    OpticsSolver.Result after = ((OpticsLab.Session) session).result();
    assertNotSame(before, after);
    assertTrue(after.hits.size() > 0);
    assertEquals("back", after.hits.get(0).id);
    session.reset();
    assertSame(s, session.scene());
  }
  @Test
  public void virtualLensAndBoundedSourceModes() {
    Scene s = Scene.empty()
                  .add(OpticsLab.object("a", "arrow", .5, .8))
                  .add(OpticsLab.object("l", "diverging", 1.5, .8).property("focal", .5));
    OpticsSolver.Result r = new OpticsSolver().trace(s);
    assertTrue(r.images.get(0).virtual);
    assertEquals(1.5 - 1.0 / 3, r.images.get(0).x, 1e-6);
    OpticsLab lab = new OpticsLab();
    for (Preset p : lab.presets()) {
      LabSession session = lab.createSession();
      session.open(p.scene);
      OpticsSolver.Result result = ((OpticsLab.Session) session).result();
      assertTrue(result.rays <= OpticsSolver.MAX_RAYS);
      for (OpticsSolver.Segment ray : result.segments) {
        assertTrue(Numbers.finite(ray.x2));
        assertTrue(Numbers.finite(ray.y2));
      }
    }
  }
  @Test
  public void plateReturnsParallelRayAndDisabledLampEmitsNothing() {
    Scene plate = Scene.empty()
                      .add(OpticsLab.object("a", "laser", .2, .5).transform(.2, .5, .2))
                      .add(OpticsLab.object("p", "plate", 1, .8).property("aperture", 2));
    OpticsSolver.Result r = new OpticsSolver().trace(plate);
    OpticsSolver.Segment last = r.segments.get(r.segments.size() - 1);
    assertEquals(.2 + .0015, Math.atan2(last.y2 - last.y1, last.x2 - last.x1), .002);
    Scene off = Scene.empty().add(OpticsLab.object("a", "bulb", 0, 0).property("enabled", false));
    assertTrue(new OpticsSolver().trace(off).segments.isEmpty());
  }
}
