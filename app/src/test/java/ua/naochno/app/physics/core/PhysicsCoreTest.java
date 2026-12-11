package ua.naochno.app.physics.core;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.ui.SceneJson;
import ua.naochno.app.physics.measurement.SpringMeasurementLab;

public class PhysicsCoreTest {
  private final SpringMeasurementLab lab = new SpringMeasurementLab();
  private LabSession preset() {
    LabSession s = lab.createSession();
    s.open(lab.presets().get(0).scene);
    return s;
  }
  @Test
  public void hookeLawAndDisplayUnits() {
    LabSession s = preset();
    assertEquals(10, s.measurements("spring-1").get(0).value, 1e-10);
    PropertySpec extension = SpringMeasurementLab.SPRING.property("extension");
    assertEquals(.125, extension.parseDisplay("12,5"), 1e-10);
    assertEquals(.125, extension.parseDisplay("12.5"), 1e-10);
    s.apply(Commands.property("spring-1", extension, extension.parseDisplay("20")));
    assertEquals(20, s.measurements("spring-1").get(0).value, 1e-10);
    s.apply(Commands.property("spring-1", extension, 0));
    assertEquals(0, s.measurements("spring-1").get(0).value, 0);
  }
  @Test
  public void invalidEditsAndLoadsAreAtomic() {
    LabSession s = preset();
    Scene before = s.snapshot();
    for (String invalid : Arrays.asList("NaN", "Infinity", "-1", "51", "abc", "")) {
      try {
        s.apply(Commands.property("spring-1", SpringMeasurementLab.SPRING.property("extension"),
            SpringMeasurementLab.SPRING.property("extension").parseDisplay(invalid)));
        fail(invalid);
      } catch (IllegalArgumentException expected) {
      }
      assertSame(before, s.scene());
      assertFalse(s.canUndo());
    }
    try {
      s.apply(scene -> scene.replace(scene.object("spring-1").property("k", 0)));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    try {
      s.open(Scene.empty().add(
          new SceneObject("bad", "unknown", 0, 0, 0, false, Collections.emptyMap())));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(before, s.scene());
    s.reset();
    assertSame(before, s.scene());
  }
  @Test
  public void historySnapshotsResetDuplicateAndLock() {
    LabSession s = preset();
    Scene original = s.snapshot();
    s.apply(Commands.move("spring-1", 1, 2, Math.PI));
    assertEquals(1, s.scene().object("spring-1").x, 0);
    assertEquals(.4, original.object("spring-1").x, 0);
    assertTrue(s.undo());
    assertSame(original, s.scene());
    assertTrue(s.redo());
    assertEquals(2, s.scene().object("spring-1").y, 0);
    s.apply(Commands.duplicate("spring-1", "copy"));
    assertEquals(2, s.scene().objects.size());
    s.apply(Commands.lock("copy", true));
    Scene locked = s.snapshot();
    try {
      s.apply(Commands.remove("copy"));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(locked, s.scene());
    s.apply(Commands.lock("copy", false));
    s.apply(Commands.remove("copy"));
    assertEquals(1, s.scene().objects.size());
    s.reset();
    assertSame(original, s.scene());
    assertFalse(s.canUndo());
    assertFalse(s.canRedo());
  }
  @Test
  public void deleteRemovesDependentLinksInSameCommandAndUndoRestoresThem() {
    Scene scene = Scene.empty()
                      .add(new SceneObject("a", "node", 0, 0, 0, false, Collections.emptyMap()))
                      .add(new SceneObject("b", "node", 1, 0, 0, false, Collections.emptyMap()));
    Scene linked = new Scene(scene.objects,
        Collections.singletonList(new Scene.Connection("wire", "a", "p", "b", "n")),
        Collections.emptyMap());
    BaseLabSession session = new BaseLabSession() {
      protected void validate(Scene s) {}
      public List<Measurement> measurements(String id) {
        return Collections.emptyList();
      }
    };
    session.open(linked);
    session.apply(Commands.remove("a"));
    assertTrue(session.scene().connections.isEmpty());
    assertEquals(1, session.scene().objects.size());
    session.undo();
    assertSame(linked, session.scene());
    try {
      new Scene(scene.objects,
          Collections.singletonList(new Scene.Connection("wire", "absent", "p", "b", "n")),
          Collections.emptyMap());
      fail();
    } catch (IllegalArgumentException expected) {
    }
  }
  @Test
  public void jsonRoundTripAndRejection() throws Exception {
    LabSession s = preset();
    s.apply(Commands.lock("spring-1", true));
    String json = SceneJson.encode(lab.id(), s.snapshot());
    Scene restored = SceneJson.decode(lab.id(), json);
    s.open(restored);
    assertTrue(s.scene().object("spring-1").locked);
    assertEquals(10, s.measurements("spring-1").get(0).value, 0);
    assertEquals(json, SceneJson.encode(lab.id(), restored));
    for (String invalid : Arrays.asList(json.replace("\"version\":1", "\"version\":99"),
             json.replace(lab.id(), "other"), "{}")) {
      try {
        SceneJson.decode(lab.id(), invalid);
        fail(invalid);
      } catch (IllegalArgumentException | org.json.JSONException expected) {
      }
    }
  }
  @Test
  public void allPresetsAreEditableAndHaveGuidance() {
    for (Preset p : lab.presets()) {
      assertTrue(p.steps.size() >= 2);
      assertFalse(p.expected.isEmpty());
      LabSession s = lab.createSession();
      s.open(p.scene);
      assertTrue(Numbers.finite(s.measurements("spring-1").get(0).value));
      s.apply(Commands.property("spring-1", SpringMeasurementLab.SPRING.property("k"), 200));
      s.reset();
      assertSame(p.scene, s.scene());
    }
    assertTrue(PhysicsCurriculum.labIds(7, 1).contains("mechanics"));
    assertTrue(PhysicsCurriculum.labIds(11, 0).contains("circuits"));
    assertTrue(PhysicsCurriculum.labIds(7, 2).contains(lab.id()));
  }
  @Test
  public void snapshotsAreImmutableAndObjectIdsUnique() {
    Scene scene = preset().snapshot();
    try {
      scene.objects.clear();
      fail();
    } catch (UnsupportedOperationException expected) {
    }
    try {
      scene.objects.get(0).properties.put("k", 0);
      fail();
    } catch (UnsupportedOperationException expected) {
    }
    try {
      scene.add(scene.objects.get(0));
      fail();
    } catch (IllegalArgumentException expected) {
    }
  }
  @Test
  public void restoringActivityKeepsResetBaselineAndRejectsInvalidSnapshotsAtomically() {
    LabSession session = preset();
    Scene baseline = session.initialSnapshot();
    session.apply(Commands.property("spring-1", SpringMeasurementLab.SPRING.property("k"), 200));
    Scene changed = session.snapshot();
    session.restore(baseline, changed);
    assertFalse(session.canUndo());
    assertSame(changed, session.scene());
    Scene invalid = Scene.empty().add(
        new SceneObject("bad", "missing", 0, 0, 0, false, Collections.emptyMap()));
    try {
      session.restore(invalid, Scene.empty());
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(changed, session.scene());
    assertSame(baseline, session.initialSnapshot());
    session.reset();
    assertSame(baseline, session.scene());
  }
  @Test
  public void schemaPreservesPortIdsAndModuleState() throws Exception {
    Scene nodes = Scene.empty()
                      .add(new SceneObject("a", "node", 0, 0, 0, false, Collections.emptyMap()))
                      .add(new SceneObject("b", "node", 1, 0, 0, false, Collections.emptyMap()));
    Scene initial = new Scene(nodes.objects,
        Collections.singletonList(new Scene.Connection("wire", "a", "plus", "b", "minus")),
        Collections.singletonMap("time", .25));
    Scene decoded = SceneJson.decode("future-module", SceneJson.encode("future-module", initial));
    assertEquals("plus", decoded.connections.get(0).fromPort);
    assertEquals("minus", decoded.connections.get(0).toPort);
    assertEquals("a", decoded.connections.get(0).fromId);
    assertEquals("b", decoded.connections.get(0).toId);
    assertEquals(.25, decoded.state.get("time"), 0);
  }
  private static final class Timed extends BaseLabSession {
    double time;
    protected void validate(Scene scene) {}
    public boolean timeDependent() {
      return true;
    }
    public void step(double dt) {
      time += dt;
    }
    public List<Measurement> measurements(String id) {
      return Collections.emptyList();
    }
  }
  @Test
  public void fixedClockIsFrameIndependentBoundedAndPauses() {
    Timed a = new Timed(), b = new Timed();
    FixedStepClock ca = new FixedStepClock(), cb = new FixedStepClock();
    ca.running(true);
    cb.running(true);
    for (int i = 0; i < 60; i++) ca.advance(1.0 / 60, a);
    for (int i = 0; i < 30; i++) cb.advance(1.0 / 30, b);
    assertEquals(1, a.time, 1e-10);
    assertEquals(a.time, b.time, 1e-10);
    assertEquals(12, ca.advance(100, a));
    double before = a.time;
    ca.running(false);
    ca.advance(5, a);
    assertEquals(before, a.time, 0);
    ca.running(true);
    assertEquals(0, ca.advance(Double.NaN, a));
    assertEquals(0, ca.advance(-1, a));
    assertEquals(0, ca.advance(1, new SpringMeasurementLab().createSession()));
  }
}
