package ua.naochno.app.physics.mechanics;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class MechanicsTest {
  @Test
  public void fastSmallDiscsCannotTunnelAndTransferElasticVelocity() {
    MechanicsSolver.Body a = new MechanicsSolver.Body("a", 0, 0, 1, .03),
                         b = new MechanicsSolver.Body("b", .25, 0, 1, .03);
    a.vx = 100;
    a.restitution = b.restitution = 1;
    MechanicsSolver.step(
        Arrays.asList(a, b), Collections.emptyList(), Collections.emptyList(), 1.0 / 120);
    assertEquals(0, a.vx, 1e-8);
    assertEquals(100, b.vx, 1e-8);
    assertTrue(a.x < b.x);
    assertEquals(5000, a.kinetic() + b.kinetic(), 1e-6);
  }
  @Test
  public void unsafeExtremeMotionRejectsBeforeAdvancingBodies() {
    MechanicsSolver.Body a = new MechanicsSolver.Body("a", 0, 0, 1, .03),
                         b = new MechanicsSolver.Body("b", .25, 0, 1, .03);
    a.vx = 1e6;
    try {
      MechanicsSolver.step(
          Arrays.asList(a, b), Collections.emptyList(), Collections.emptyList(), 1.0 / 120);
      fail();
    } catch (IllegalArgumentException expected) {
      assertTrue(expected.getMessage().contains("безпечного кроку"));
    }
    assertEquals(0, a.x, 0);
    assertEquals(.25, b.x, 0);
    assertEquals(1e6, a.vx, 0);
  }
  @Test
  public void unsafeSpringAccelerationAlsoUsesResourceGuard() {
    MechanicsSolver.Body a = new MechanicsSolver.Body("a", 0, 0, 1, .03),
                         b = new MechanicsSolver.Body("b", .25, 0, 1, .03);
    List<MechanicsSolver.Spring> spring =
        Collections.singletonList(new MechanicsSolver.Spring("a", 1, 0, 1e12, .1, 0));
    try {
      MechanicsSolver.step(Arrays.asList(a, b), Collections.emptyList(), spring, 1.0 / 120);
      fail();
    } catch (IllegalArgumentException expected) {
      assertTrue(expected.getMessage().contains("безпечного кроку"));
    }
    assertEquals(0, a.x, 0);
    assertEquals(0, a.vx, 0);
    assertEquals(.25, b.x, 0);
  }
  @Test
  public void restingContactAppliesCoulombFrictionOncePerPhysicalStep() {
    MechanicsSolver.Body body = new MechanicsSolver.Body("body", .5, .9, 1, .1);
    body.g = 9.81;
    body.vx = 2;
    body.friction = .2;
    MechanicsSolver.step(Collections.singletonList(body),
        Collections.singletonList(new MechanicsSolver.Plane(0, 1, 2, 0, .2)),
        Collections.emptyList(), .1);
    assertEquals(2 - .2 * 9.81 * .1, body.vx, 1e-7);
  }
  @Test
  public void fastBodyCannotTunnelThroughThinFloor() {
    MechanicsSolver.Body b = new MechanicsSolver.Body("fast", .5, 0, 1, .05);
    b.vy = 1e6;
    MechanicsSolver.step(Collections.singletonList(b),
        Collections.singletonList(new MechanicsSolver.Plane(0, 1, 2, 0, 0)),
        Collections.emptyList(), 1.0 / 120);
    assertTrue(b.y <= .9500001);
    assertEquals(0, b.vy, 1e-8);
  }
  @Test
  public void fallingBodyAndConstantVelocity() {
    MechanicsSolver.Body b = new MechanicsSolver.Body("b", 0, 0, 1, .1);
    b.g = 9.81;
    for (int i = 0; i < 120; i++)
      MechanicsSolver.step(Collections.singletonList(b), Collections.emptyList(),
          Collections.emptyList(), 1.0 / 120);
    assertEquals(4.905, b.y, .02);
    assertEquals(9.81, b.vy, 1e-8);
    b.g = 0;
    b.vx = 2;
    double x = b.x;
    MechanicsSolver.step(
        Collections.singletonList(b), Collections.emptyList(), Collections.emptyList(), .1);
    assertEquals(x + .2, b.x, 1e-8);
  }
  @Test
  public void newtonsLawAndHooke() {
    MechanicsSolver.Body b = new MechanicsSolver.Body("b", 0, 0, 2, .1);
    b.fx = 10;
    MechanicsSolver.step(
        Collections.singletonList(b), Collections.emptyList(), Collections.emptyList(), .1);
    assertEquals(.5, b.vx, 1e-9);
    assertEquals(-20, MechanicsSolver.springForce(100, .2), 0);
  }
  @Test
  public void elasticEqualMassCollisionTransfersVelocity() {
    MechanicsSolver.Body a = new MechanicsSolver.Body("a", 0, 0, 1, .1),
                         b = new MechanicsSolver.Body("b", .19, 0, 1, .1);
    a.vx = 1;
    a.restitution = b.restitution = 1;
    MechanicsSolver.collide(a, b);
    assertEquals(0, a.vx, 1e-10);
    assertEquals(1, b.vx, 1e-10);
  }
  @Test
  public void floorPreventsPenetrationAndNoNanForOverlappingCentres() {
    MechanicsSolver.Body b = new MechanicsSolver.Body("b", .5, 0, 1, .1);
    b.g = 9.81;
    List<MechanicsSolver.Plane> planes =
        Collections.singletonList(new MechanicsSolver.Plane(0, 1, 2, 0, .3));
    for (int i = 0; i < 1200; i++)
      MechanicsSolver.step(
          Collections.singletonList(b), planes, Collections.emptyList(), 1.0 / 120);
    assertTrue(b.y <= .900001);
    MechanicsSolver.Body a = new MechanicsSolver.Body("a", b.x, b.y, 1, .1);
    MechanicsSolver.collide(a, b);
    assertTrue(Numbers.finite(b.x));
  }
  @Test
  public void presetsEditResetAndSnapshots() {
    MechanicsLab lab = new MechanicsLab();
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      s.step(1.0 / 120);
      for (SceneObject o : s.scene().objects)
        for (Measurement m : s.measurements(o.id)) assertTrue(Numbers.finite(m.value));
      s.reset();
      assertSame(p.scene, s.scene());
      SceneObject body = null;
      for (SceneObject o : s.scene().objects)
        if (MechanicsLab.isBody(o)) {
          body = o;
          break;
        }
      if (body != null) {
        s.apply(Commands.property(body.id, MechanicsLab.spec(body.typeId).property("mass"), 2.0));
        assertTrue(s.undo());
        assertSame(p.scene, s.scene());
      }
    }
  }
}
