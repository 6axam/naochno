package ua.naochno.app.physics.core;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import ua.naochno.app.physics.core.ui.*;

/**
 * Integration, not just isolated formula checks: every registered preset survives
 * time/load/edit/reset.
 */
@RunWith(Parameterized.class)
public class AllLabContractTest {
  @Parameterized.Parameters(name = "{0}/{1}")
  public static Collection<Object[]> scenes() {
    List<Object[]> result = new ArrayList<>();
    for (PhysicsLab lab : PhysicsRegistry.labs())
      for (Preset preset : lab.presets())
        result.add(new Object[] {lab.id(), preset.id, lab, preset});
    return result;
  }
  private final PhysicsLab lab;
  private final Preset preset;
  public AllLabContractTest(String labId, String presetId, PhysicsLab lab, Preset preset) {
    this.lab = lab;
    this.preset = preset;
  }
  private LabSession open() {
    LabSession session = lab.createSession();
    session.open(preset.scene);
    return session;
  }
  private void advance(LabSession session) {
    if (session.timeDependent())
      for (int i = 0; i < 120; i++) session.step(FixedStepClock.DT);
  }
  private void finiteReadings(LabSession session) {
    for (SceneObject o : session.scene().objects)
      for (Measurement m : session.measurements(o.id)) assertTrue(m.label, Numbers.finite(m.value));
  }
  @Test
  public void presetCalculatesAndRoundTripsTimeState() throws Exception {
    LabSession session = open();
    finiteReadings(session);
    advance(session);
    finiteReadings(session);
    Scene snapshot = session.snapshot();
    LabSession restored = lab.createSession();
    restored.open(SceneJson.decode(lab.id(), SceneJson.encode(lab.id(), snapshot)));
    if (session.timeDependent()) {
      session.step(FixedStepClock.DT);
      restored.step(FixedStepClock.DT);
    }
    equivalent(session.scene(), restored.scene());
    finiteReadings(restored);
  }
  @Test
  public void resettingRestoresCalculatedBaselineAfterSimulation() {
    LabSession session = open();
    Scene baseline = session.snapshot();
    advance(session);
    session.reset();
    equivalent(baseline, session.scene());
    assertFalse(session.canUndo());
    assertFalse(session.canRedo());
    assertTrue(preset.steps.size() >= 2 && preset.steps.size() <= 3);
    assertFalse(preset.expected.isEmpty());
  }
  @Test
  public void editsRemainAtomicAndUndoable() {
    LabSession session = open();
    for (SceneObject o : session.scene().objects) {
      ObjectSpec type = null;
      for (ObjectSpec s : lab.catalog())
        if (s.typeId.equals(o.typeId))
          type = s;
      assertNotNull(type);
      for (PropertySpec property : type.properties) {
        if (!property.editable || property.valueType != PropertySpec.ValueType.NUMBER)
          continue;
        Scene before = session.snapshot();
        double candidate = Math.min(property.max, o.number(property.id) + property.step);
        if (candidate == o.number(property.id))
          candidate = property.min;
        try {
          session.apply(Commands.property(o.id, property, candidate));
          assertTrue(session.canUndo());
          assertTrue(session.undo());
          equivalent(before, session.scene());
          assertTrue(session.redo());
          finiteReadings(session);
          return;
        } catch (IllegalArgumentException expected) {
          equivalent(before, session.scene());
        }
      }
    }
    finiteReadings(session);
  }
  private static void equivalent(Scene a, Scene b) {
    assertEquals(a.objects.size(), b.objects.size());
    assertEquals(a.connections.size(), b.connections.size());
    for (SceneObject x : a.objects) {
      SceneObject y = b.object(x.id);
      assertEquals(x.typeId, y.typeId);
      assertEquals(x.locked, y.locked);
      close(x.x, y.x);
      close(x.y, y.y);
      close(x.angle, y.angle);
      assertEquals(x.properties.keySet(), y.properties.keySet());
      for (String key : x.properties.keySet()) {
        Object u = x.properties.get(key), v = y.properties.get(key);
        if (u instanceof Number)
          close(((Number) u).doubleValue(), ((Number) v).doubleValue());
        else
          assertEquals(u, v);
      }
    }
    assertEquals(a.state.keySet(), b.state.keySet());
    for (String key : a.state.keySet()) close(a.state.get(key), b.state.get(key));
    for (int i = 0; i < a.connections.size(); i++) {
      Scene.Connection x = a.connections.get(i), y = b.connections.get(i);
      assertEquals(x.id, y.id);
      assertEquals(x.fromId, y.fromId);
      assertEquals(x.fromPort, y.fromPort);
      assertEquals(x.toId, y.toId);
      assertEquals(x.toPort, y.toPort);
    }
  }
  private static void close(double expected, double actual) {
    assertEquals(expected, actual, Math.max(1e-25, Math.abs(expected) * 1e-10));
  }
}
