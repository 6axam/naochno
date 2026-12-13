package ua.naochno.app.physics.unified;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import ua.naochno.app.physics.circuits.CircuitsLab;
import ua.naochno.app.physics.core.Commands;
import ua.naochno.app.physics.core.LabSession;
import ua.naochno.app.physics.core.Preset;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;
import ua.naochno.app.physics.core.ui.SceneJson;
import ua.naochno.app.physics.mechanics.MechanicsLab;
import ua.naochno.app.physics.optics.OpticsLab;
import ua.naochno.app.physics.optics.OpticsSolver;

public class UnifiedPhysicsTest {
  @Test public void poweredLightsStopOnPauseAndResumeWithoutChangingCircuit() {
    for(String type:new String[]{"lamp","laser","flashlight"}) {
      Scene scene=Scene.empty().add(ScenePartition.qualify("circuits",CircuitsLab.object("battery","source",0,0)))
          .add(ScenePartition.qualify("circuits",CircuitsLab.object("light",type,.1,0)))
          .add(ScenePartition.qualify("optics",OpticsLab.object("independent","laser",.2,0)));
      scene=link(scene,"one","battery","a","light","a");scene=link(scene,"two","battery","b","light","b");
      assertFalse((Boolean)ElectricLight.opticalScene(scene,false).object("light").properties.get("enabled"));
      assertTrue((Boolean)ElectricLight.opticalScene(scene,false).object("independent").properties.get("enabled"));
      assertTrue((Boolean)ElectricLight.opticalScene(scene,true).object("light").properties.get("enabled"));
      assertEquals(2,scene.connections.size());
    }
  }
  @Test public void savedExperimentRestoresObjectsWiresAndDirections() throws Exception {
    Scene scene = Scene.empty()
        .add(ScenePartition.qualify("circuits", CircuitsLab.object("battery", "source", .12, .32)))
        .add(ScenePartition.qualify("circuits", CircuitsLab.object("laser", "laser", .24, .18)
            .transform(.24, .18, Math.PI / 4)))
        .add(ScenePartition.qualify("optics", OpticsLab.object("lens", "converging", .5, .5)));
    scene = link(scene, "w1", "battery", "a", "laser", "a");
    scene = link(scene, "w2", "battery", "b", "laser", "b");
    Scene restored = SceneJson.decode("unified", SceneJson.encode("unified", scene));
    LabSession session = new UnifiedLab().createSession(); session.open(restored);
    assertEquals(.24, session.scene().object("laser").x, 1e-12);
    assertEquals(.18, session.scene().object("laser").y, 1e-12);
    assertEquals(Math.PI / 4, session.scene().object("laser").angle, 1e-12);
    assertEquals(2, session.scene().connections.size());
    assertTrue((Boolean) ElectricLight.opticalScene(session.scene()).object("laser").properties.get("enabled"));
  }
  @Test public void rotatingPoweredLightKeepsContactsAndTurnsRays() {
    for (String type : new String[]{"laser", "flashlight"}) {
      SceneObject lamp = CircuitsLab.object("light", type, .2, .1);
      double[] a = ua.naochno.app.physics.circuits.CircuitGeometry.pin(lamp, "a");
      double[] b = ua.naochno.app.physics.circuits.CircuitGeometry.pin(lamp, "b");
      SceneObject rotated = lamp.transform(lamp.x, lamp.y, Math.PI / 2);
      assertArrayEquals(a, ua.naochno.app.physics.circuits.CircuitGeometry.pin(rotated, "a"), 1e-12);
      assertArrayEquals(b, ua.naochno.app.physics.circuits.CircuitGeometry.pin(rotated, "b"), 1e-12);
      Scene scene = Scene.empty().add(ScenePartition.qualify("circuits", CircuitsLab.object("source", "source", 0, 0)))
          .add(ScenePartition.qualify("circuits", rotated));
      scene = link(scene, "a", "source", "a", "light", "a");
      scene = link(scene, "b", "source", "b", "light", "b");
      Scene optical = ElectricLight.opticalScene(scene);
      assertEquals(Math.PI / 2, optical.object("light").angle, 1e-12);
      OpticsSolver.Segment ray = new OpticsSolver().trace(optical).segments.get(1);
      assertTrue(ray.y2 > ray.y1);
    }
  }
  @Test public void independentShortDoesNotExtinguishWorkingLights() {
    for (String type : new String[]{"lamp", "laser", "flashlight"}) {
      Scene scene = Scene.empty()
          .add(ScenePartition.qualify("circuits", CircuitsLab.object("battery", "source", 0, 0)))
          .add(ScenePartition.qualify("circuits", CircuitsLab.object("light", type, .1, 0)))
          .add(ScenePartition.qualify("circuits", CircuitsLab.object("short", "source", .3, 0).property("internal", 0)));
      scene = link(scene, "one", "battery", "a", "light", "a");
      scene = link(scene, "two", "battery", "b", "light", "b");
      scene = link(scene, "bad", "short", "a", "short", "b");
      assertFalse(new ua.naochno.app.physics.circuits.CircuitSolver().solve(CircuitBridge.project(scene)).valid);
      assertTrue(type, (Boolean) ElectricLight.opticalScene(scene).object("light").properties.get("enabled"));
    }
  }
  @Test public void userWiresEachPoweredLightThroughCircuitView() {
    for (String type : new String[]{"lamp", "laser", "flashlight"}) {
      UnifiedSession session = new UnifiedSession();
      session.open(Scene.empty()
          .add(ScenePartition.qualify("circuits", CircuitsLab.object("battery", "source", 0, 0)))
          .add(ScenePartition.qualify("circuits", CircuitsLab.object("light", type, .08, 0))));
      LabSession view = session.view("circuits");
      view.apply(s -> ua.naochno.app.physics.circuits.CircuitGeometry.connect(s, "battery:a", "light:a", java.util.Collections.emptyList()));
      assertEquals(type, 1, session.scene().connections.size());
      view.apply(s -> ua.naochno.app.physics.circuits.CircuitGeometry.connect(s, "battery:b", "light:b", java.util.Collections.emptyList()));
      assertEquals(type, 2, session.scene().connections.size());
      assertTrue(type, (Boolean) ElectricLight.opticalScene(session.scene()).object("light").properties.get("enabled"));
      session.step(.01);
      assertTrue(type, (Boolean) ElectricLight.opticalScene(session.scene()).object("light").properties.get("enabled"));
    }
  }
  @Test public void magneticCoilUsesCurrentFromConnectedCircuit() throws Exception {
    Scene scene = Scene.empty()
        .add(ScenePartition.qualify("circuits", CircuitsLab.object("battery", "source", 0, 0)))
        .add(ScenePartition.qualify("magnetism", ua.naochno.app.physics.magnetism.MagnetismLab.object("coil", "solenoid", .1, 0)));
    scene = link(scene, "one", "battery", "a", "coil", "a");
    scene = link(scene, "two", "battery", "b", "coil", "b");
    LabSession session = new UnifiedLab().createSession();
    session.open(SceneJson.decode("unified", SceneJson.encode("unified", scene)));
    assertTrue(Math.abs(MagneticCircuit.project(session.scene()).object("coil").number("current")) > .01);
    session.step(.01);
    session.apply(Commands.removeConnection("two"));
    assertEquals(0, MagneticCircuit.project(session.scene()).object("coil").number("current"), 1e-8);
  }
  @Test public void newPhysicalObjectsFitSmallWorkspaceAndRemainValid() {
    String[] types = {"mechanics:floor", "mechanics:spring", "fluids:tank", "fluids:wood", "electrostatics:plates", "electrostatics:ruler",
        "magnetism:loop", "magnetism:solenoid", "magnetism:pickup", "waves:string"};
    UnifiedLab lab = new UnifiedLab();
    for (String type : types) {
      ua.naochno.app.physics.core.ObjectSpec spec = null;
      for (ua.naochno.app.physics.core.ObjectSpec item : lab.catalog()) if (item.typeId.equals(type)) spec = item;
      assertNotNull(type, spec);
      SceneObject object = ua.naochno.app.physics.core.PhysicsObjectSizing.forNewObject(
          "unified", lab.createObject(spec, "item", .1, .1));
      lab.createSession().open(Scene.empty().add(object));
      if (type.equals("fluids:tank")) assertEquals(.03, object.number("height"), 1e-12);
      if (type.equals("mechanics:floor")) assertEquals(.03, object.number("length"), 1e-12);
      if (type.equals("mechanics:spring")) assertEquals(.03, object.number("rest"), 1e-12);
      if (type.equals("fluids:wood")) {
        assertEquals(.01, Math.cbrt(object.number("volume")), 1e-12);
        assertEquals(500, object.number("mass") / object.number("volume"), 1e-9);
      }
      if (type.equals("magnetism:loop")) assertEquals(.015, object.number("radius"), 1e-12);
      if (type.equals("waves:string")) assertEquals(.03, object.number("length"), 1e-12);
    }
  }
  @Test public void hiddenDuplicatesRemainSupportedInSavedScenes() throws Exception {
    assertFalse(ua.naochno.app.physics.core.CatalogVisibility.visible("unified", "optics:bulb"));
    assertFalse(ua.naochno.app.physics.core.CatalogVisibility.visible("unified", "mechanics:bar"));
    assertFalse(ua.naochno.app.physics.core.CatalogVisibility.visible("unified", "mechanics:weight"));
    assertTrue(ua.naochno.app.physics.core.CatalogVisibility.visible("unified", "circuits:lamp"));
    Scene scene = Scene.empty().add(ScenePartition.qualify("optics", OpticsLab.object("old-bulb", "bulb", 0, 0)))
        .add(ScenePartition.qualify("mechanics", MechanicsLab.object("bar", "old-bar", .1, .1)))
        .add(ScenePartition.qualify("mechanics", MechanicsLab.object("weight", "old-weight", .2, .2)));
    LabSession session = new UnifiedLab().createSession();
    session.open(SceneJson.decode("unified", SceneJson.encode("unified", scene)));
    assertEquals(3, session.scene().objects.size());
  }
  @Test public void electricalDirectionalLightsRequireClosedCircuitButOpticalOnesDoNot() {
    for (String type : new String[] {"laser", "flashlight"}) {
      Scene scene = Scene.empty()
          .add(ScenePartition.qualify("circuits", CircuitsLab.object("battery", "source", .1, .1)))
          .add(ScenePartition.qualify("circuits", CircuitsLab.object("powered", type, .2, .1)))
          .add(ScenePartition.qualify("optics", OpticsLab.object("independent", type, .3, .1)));
      LabSession session = new UnifiedLab().createSession();
      session.open(scene);
      Scene optical = ElectricLight.opticalScene(session.scene());
      assertFalse((Boolean) optical.object("powered").properties.get("enabled"));
      assertTrue((Boolean) optical.object("independent").properties.get("enabled"));
      scene = link(scene, "one", "battery", "a", "powered", "a");
      scene = link(scene, "two", "battery", "b", "powered", "b");
      session.open(scene);
      optical = ElectricLight.opticalScene(session.scene());
      assertTrue(type, (Boolean) optical.object("powered").properties.get("enabled"));
      assertEquals(.205, optical.object("powered").x, 1e-9);
      int expected = type.equals("flashlight") ? 3 : 15;
      int count = 0;
      for (OpticsSolver.Segment ray : new OpticsSolver().trace(optical).segments)
        if (ray.sourceId.equals("powered")) count++;
      assertEquals(type, expected, count);
      session.apply(Commands.removeConnection("two"));
      assertFalse((Boolean) ElectricLight.opticalScene(session.scene()).object("powered").properties.get("enabled"));
    }
  }
  @Test public void perObjectGridSettingSurvivesSceneChangesAndSave() throws Exception {
    Scene scene = Scene.empty().add(ScenePartition.qualify("optics", OpticsLab.object("lens", "converging", 1, 1)));
    LabSession session = new UnifiedLab().createSession();
    session.open(scene);
    session.apply(s -> {
      java.util.Map<String, Double> state = new java.util.LinkedHashMap<>(s.state);
      state.put("ui.snap.off.lens", 1d);
      state.put("ui.rotation.off.lens", 1d);
      return new Scene(s.objects, s.connections, state);
    });
    session.apply(Commands.move("lens", 1.123, 1.456, 0));
    Scene restored = SceneJson.decode("unified", SceneJson.encode("unified", session.scene()));
    assertEquals(1d, restored.state.get("ui.snap.off.lens"), 0);
    assertEquals(1d, restored.state.get("ui.rotation.off.lens"), 0);
    assertEquals(1.123, restored.object("lens").x, 1e-9);
    assertTrue(session.undo());
    assertTrue(session.scene().state.containsKey("ui.snap.off.lens"));
    assertTrue(session.undo());
    assertFalse(session.scene().state.containsKey("ui.snap.off.lens"));
  }
  private static Scene demo() {
    for (Preset preset : new UnifiedLab().presets())
      if (preset.id.equals("shared-light")) return preset.scene;
    throw new AssertionError("missing shared preset");
  }
  private static OpticsSolver.Result light(Scene scene) {
    return new OpticsSolver().trace(ElectricLight.opticalScene(scene));
  }
  private static Scene link(Scene scene, String id, String from, String fromPort,
      String to, String toPort) {
    List<Scene.Connection> links = new ArrayList<>(scene.connections);
    links.add(new Scene.Connection(id, from, fromPort, to, toPort));
    return new Scene(scene.objects, links, scene.state);
  }
  private static OpticsSolver.Segment firstLensExit(OpticsSolver.Result rays, String lens) {
    for (OpticsSolver.Segment ray : rays.segments)
      if (lens.equals(ray.lastOptic)) return ray;
    throw new AssertionError("no light emerged from lens");
  }

  @Test public void allLaboratoryPresetsOpenInSharedSession() {
    UnifiedLab lab = new UnifiedLab();
    assertTrue(lab.catalog().size() > 50);
    assertTrue(lab.presets().size() > 10);
    for (Preset preset : lab.presets()) {
      LabSession session = lab.createSession();
      try { session.open(preset.scene); }
      catch (RuntimeException ex) { throw new AssertionError("preset " + preset.id, ex); }
      assertEquals(preset.scene.objects.size(), session.scene().objects.size());
    }
  }

  @Test public void poweredCircuitLampLightsPrismAndSwitchingOffStopsRays() {
    LabSession session = new UnifiedLab().createSession();
    session.open(demo());
    OpticsSolver.Result on = light(session.scene());
    assertTrue(on.rays > 0);
    boolean hit = false;
    for (OpticsSolver.Segment ray : on.segments)
      if (ray.sourceId.equals("lamp") && "prism".equals(ray.hitObject)) hit = true;
    assertTrue("circuit lamp must illuminate prism", hit);
    session.apply(s -> s.replace(s.object("battery").property("voltage", 0.0)));
    assertEquals(0, light(session.scene()).rays);
    assertTrue(session.undo());
    assertTrue(light(session.scene()).rays > 0);
  }

  @Test public void opticsAndCircuitBulbsBothProduceLightFromPower() {
    Scene scene = Scene.empty()
        .add(ScenePartition.qualify("circuits", CircuitsLab.object("battery", "source", .2, .8)))
        .add(ScenePartition.qualify("circuits", CircuitsLab.object("electrical", "lamp", 1, .8)))
        .add(ScenePartition.qualify("optics", OpticsLab.object("optical", "bulb", 2, .8)));
    scene = link(scene, "w1", "battery", "a", "electrical", "a");
    scene = link(scene, "w2", "electrical", "b", "optical", "a");
    scene = link(scene, "w3", "optical", "b", "battery", "b");
    LabSession session = new UnifiedLab().createSession();
    session.open(scene);
    Scene light = ElectricLight.opticalScene(session.scene());
    assertTrue((Boolean) light.object("electrical").properties.get("enabled"));
    assertTrue((Boolean) light.object("optical").properties.get("enabled"));
    session.apply(Commands.removeConnection("w3"));
    light = ElectricLight.opticalScene(session.scene());
    assertFalse((Boolean) light.object("electrical").properties.get("enabled"));
    assertFalse((Boolean) light.object("optical").properties.get("enabled"));
  }

  @Test public void springMovesLensAndChangesOutgoingRays() {
    Scene scene = Scene.empty()
        .add(ScenePartition.qualify("optics", OpticsLab.object("beam", "beam", .3, .8)))
        .add(ScenePartition.qualify("optics", OpticsLab.object("lens", "converging", 1.5, .8)))
        .add(ScenePartition.qualify("mechanics", MechanicsLab.object("spring", "spring", 1.5, .2)));
    scene = link(scene, "suspension", "spring", "anchor", "lens", "centre");
    LabSession session = new UnifiedLab().createSession();
    session.open(scene);
    OpticsSolver.Segment before = firstLensExit(light(session.scene()), "lens");
    double oldY = session.scene().object("lens").y;
    session.step(.05);
    assertNotEquals(oldY, session.scene().object("lens").y, 1e-7);
    OpticsSolver.Segment after = firstLensExit(light(session.scene()), "lens");
    assertNotEquals(before.y2, after.y2, 1e-6);
  }

  @Test public void springMovesDifferentOpticalObjectsAndConnectionSurvivesUndo() throws Exception {
    for (String type : new String[] {"prism", "converging", "diverging", "mirror", "plate"}) {
      Scene scene = Scene.empty()
          .add(ScenePartition.qualify("optics", OpticsLab.object("target", type, 1.5, .8)))
          .add(ScenePartition.qualify("mechanics", MechanicsLab.object("spring", "spring", 1.5, .2)));
      scene = link(scene, "suspension", "spring", "anchor", "target", "centre");
      LabSession session = new UnifiedLab().createSession();
      session.open(SceneJson.decode("unified", SceneJson.encode("unified", scene)));
      double before = session.scene().object("target").y;
      session.step(.05);
      assertNotEquals(type, before, session.scene().object("target").y, 1e-7);
      session.apply(Commands.removeConnection("suspension"));
      assertTrue(session.undo());
      assertEquals(type, 1, session.scene().connections.size());
    }
  }

  @Test public void springContactsFollowOpticalShapeAndRotation() {
    SceneObject spring = ScenePartition.qualify("mechanics", MechanicsLab.object("spring", "s", 1, 0));
    SceneObject lens = ScenePartition.qualify("optics", OpticsLab.object("lens", "converging", 1, 1));
    double[] end = MechanicalAttachments.visibleSpringEnd(spring, lens);
    assertEquals(1, end[0], 1e-9);
    assertEquals(.985, end[1], 1e-9);
    SceneObject prism = ScenePartition.qualify("optics", OpticsLab.object("prism", "prism", 1, 1));
    end = MechanicalAttachments.visibleSpringEnd(spring, prism);
    assertEquals(1, end[0], 1e-9);
    assertEquals(.985, end[1], 1e-9);
    SceneObject rotated = lens.transform(1, 1, Math.PI / 2);
    end = MechanicalAttachments.visibleSpringEnd(spring, rotated);
    assertEquals(1, end[0], 1e-9);
    assertEquals(1, end[1], 1e-9);
  }

  @Test(expected = IllegalArgumentException.class)
  public void duplicateSpringConnectionIsRejected() {
    Scene scene = Scene.empty()
        .add(ScenePartition.qualify("optics", OpticsLab.object("target", "prism", 1, 1)))
        .add(ScenePartition.qualify("mechanics", MechanicsLab.object("spring", "spring", 1, .2)));
    scene = link(scene, "one", "spring", "anchor", "target", "centre");
    scene = link(scene, "two", "spring", "anchor", "target", "centre");
    new UnifiedLab().createSession().open(scene);
  }

  @Test public void sharedConnectionsSurviveSavingAndDeletingIsUndoable() throws Exception {
    LabSession session = new UnifiedLab().createSession();
    session.open(demo());
    Scene saved = SceneJson.decode("unified", SceneJson.encode("unified", session.scene()));
    LabSession restored = new UnifiedLab().createSession();
    restored.open(saved);
    assertEquals(3, restored.scene().connections.size());
    boolean foundSuspension = false;
    for (Scene.Connection connection : restored.scene().connections)
      if (connection.id.equals("lens-spring")) {
        foundSuspension = true;
        assertEquals("centre", connection.toPort);
        assertEquals("lens", connection.toId);
      }
    assertTrue(foundSuspension);
    restored.apply(Commands.remove("lens"));
    assertEquals(2, restored.scene().connections.size());
    assertTrue(restored.undo());
    assertEquals(3, restored.scene().connections.size());
    assertEquals("optics:converging", restored.scene().object("lens").typeId);
    assertTrue(restored.redo());
    assertEquals(2, restored.scene().connections.size());
  }
}
