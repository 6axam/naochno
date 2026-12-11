package ua.naochno.app.physics.fluids;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class FluidsTest {
  @Test
  public void communicatingVesselsIncludeImmersionAndRebalanceAfterBodyMotion() {
    FluidsLab lab = new FluidsLab();
    LabSession session = lab.createSession();
    Scene initial =
        lab.presets().get(2).scene.add(FluidsLab.object("wood", "body", .45, 1.0, "mass", .5));
    session.open(initial);
    double total =
        initial.object("left").number("volume") + initial.object("right").number("volume");
    session.step(1.0 / 120);
    assertEquals(.74, FluidsLab.level(session.scene(), session.scene().object("left")), 1e-10);
    assertEquals(.74, FluidsLab.level(session.scene(), session.scene().object("right")), 1e-10);
    session.apply(Commands.property("body", FluidsLab.spec("wood").property("released"), true));
    for (int i = 0; i < 120; i++) {
      session.step(1.0 / 120);
      Scene scene = session.scene();
      assertEquals(FluidsLab.level(scene, scene.object("left")),
          FluidsLab.level(scene, scene.object("right")), 1e-10);
      assertEquals(total,
          scene.object("left").number("volume") + scene.object("right").number("volume"), 1e-12);
    }
    assertTrue(session.scene().object("body").y < initial.object("body").y);
  }
  @Test
  public void zeroGravityPreservesIndividualConnectedVesselVolumes() {
    FluidsLab lab = new FluidsLab();
    Scene initial = lab.presets().get(2).scene;
    initial = initial.replace(initial.object("left").property("g", 0.0))
                  .replace(initial.object("right").property("g", 0.0));
    LabSession session = lab.createSession();
    session.open(initial);
    session.step(1.0 / 120);
    assertEquals(initial.object("left").number("volume"),
        session.scene().object("left").number("volume"), 0);
    assertEquals(initial.object("right").number("volume"),
        session.scene().object("right").number("volume"), 0);
    assertTrue(session.diagnostics().get(0).contains("g=0"));
    double[] pure = Hydrostatics.communicate(Arrays.asList(
        FluidsLab.tank(initial.object("left")), FluidsLab.tank(initial.object("right"))));
    assertEquals(.035, pure[0], 0);
    assertEquals(.01, pure[1], 0);
  }
  @Test
  public void heterogeneousConnectedGravityAndExternalPressureEditsRejectAtomically() {
    FluidsLab lab = new FluidsLab();
    LabSession session = lab.createSession();
    session.open(lab.presets().get(2).scene);
    Scene before = session.snapshot();
    for (String property : Arrays.asList("g", "p0")) {
      try {
        session.apply(Commands.property("left", FluidsLab.spec("tank").property(property),
            property.equals("g") ? 10.0 : 100000.0));
        fail(property);
      } catch (IllegalArgumentException expected) {
        assertTrue(expected.getMessage().contains("g"));
      }
      assertSame(before, session.scene());
      assertFalse(session.canUndo());
    }
  }
  @Test
  public void zeroGravityDoesNotArtificiallyFloatReleasedBody() {
    FluidsLab lab = new FluidsLab();
    LabSession session = lab.createSession();
    session.open(lab.presets().get(0).scene);
    session.apply(Commands.property("tank", FluidsLab.spec("tank").property("g"), 0));
    double y = session.scene().object("body").y;
    session.step(1.0 / 120);
    assertEquals(y, session.scene().object("body").y, 0);
    for (Measurement m : session.measurements("body"))
      if (m.label.equals("Сила Архімеда") || m.label.equals("Вага mg"))
        assertEquals(0, m.value, 0);
  }
  @Test
  public void hydrostaticBenchmarks() {
    assertEquals(9810, Hydrostatics.gaugePressure(1000, 9.81, 1), 1e-9);
    assertEquals(9.81, Hydrostatics.buoyancy(1000, 9.81, .001), 1e-9);
    assertEquals(.5, Hydrostatics.floatingFraction(.5, .001, 1000), 1e-12);
    assertEquals(100, Hydrostatics.pressForce(10, .001, .01), 1e-9);
    assertEquals(.005, Hydrostatics.pressDisplacement(.05, .001, .01), 1e-12);
  }
  @Test
  public void volumeConservedAndCommunicatingLevelsEqual() {
    List<Hydrostatics.Tank> tanks =
        Arrays.asList(new Hydrostatics.Tank(0, 0, .5, 1, .1, .035, 1000, 9.81),
            new Hydrostatics.Tank(1, 0, .5, 1, .1, .005, 1000, 9.81));
    double[] result = Hydrostatics.communicate(tanks);
    assertEquals(.04, result[0] + result[1], 1e-12);
    assertEquals(result[0] / tanks.get(0).area(), result[1] / tanks.get(1).area(), 1e-12);
  }
  @Test
  public void displacementRaisesLevelWithoutCreatingLiquid() {
    Hydrostatics.Tank tank = new Hydrostatics.Tank(0, 0, 1, 1, .1, .05, 1000, 9.81);
    double empty = Hydrostatics.level(tank, Collections.emptyList());
    Hydrostatics.Body body = new Hydrostatics.Body(.5, .8, 1, .001);
    double full = Hydrostatics.level(tank, Collections.singletonList(body));
    assertTrue(full < empty);
    assertEquals(.05,
        tank.area() * (tank.bottom() - full)
            - Hydrostatics.immersedVolume(body, full, tank.bottom()),
        1e-10);
  }
  @Test
  public void equilibriumBodyHalfImmersed() {
    Hydrostatics.Tank t = new Hydrostatics.Tank(0, 0, 1, 1, .1, .05, 1000, 9.81);
    Hydrostatics.Body b = new Hydrostatics.Body(.5, .5, .5, .001);
    assertEquals(.5, Hydrostatics.equilibriumY(t, b, .5), 1e-12);
  }
  @Test
  public void presetsResetAndInvalidVolumesDoNotCorruptScene() {
    FluidsLab lab = new FluidsLab();
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      s.step(1.0 / 120);
      for (SceneObject o : s.scene().objects)
        for (Measurement m : s.measurements(o.id)) assertTrue(Numbers.finite(m.value));
      s.reset();
      assertSame(p.scene, s.scene());
    }
    LabSession s = lab.createSession();
    Scene initial = lab.presets().get(0).scene;
    s.open(initial);
    try {
      s.apply(Commands.property("tank", FluidsLab.spec("tank").property("volume"), .5));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(initial, s.scene());
  }
}
