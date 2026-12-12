package ua.naochno.app.physics.circuits;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class CircuitsTest {
  final CircuitsLab lab = new CircuitsLab();
  @Test public void movingWireSegmentPreservesElectricalConnections() {
    Scene scene = lab.presets().get(0).scene;
    Scene.Connection link=scene.connections.get(0);
    double[][] points=CircuitGeometry.route(scene,link);
    int segment=0;
    while(segment<points.length-1 && Math.hypot(points[segment+1][0]-points[segment][0],points[segment+1][1]-points[segment][1])<1e-9) segment++;
    assertTrue(segment<points.length-1);
    double x=(points[segment][0]+points[segment+1][0])/2+.03, y=(points[segment][1]+points[segment+1][1])/2+.03;
    Scene moved=CircuitGeometry.moveSegment(scene,link.id,segment,x,y);
    assertEquals(scene.connections.size(),moved.connections.size());
    assertEquals(.09,Math.abs(new CircuitSolver().solve(moved).readings.get("R1").current),1e-9);
    assertTrue(moved.state.get(link.id+".count")>0);
    double[][] changed=CircuitGeometry.route(moved,link);
    assertArrayEquals(points[0],changed[0],1e-9);
    assertArrayEquals(points[points.length-1],changed[changed.length-1],1e-9);
    for(int i=1;i<changed.length;i++) assertTrue(Math.abs(changed[i][0]-changed[i-1][0])<1e-9 || Math.abs(changed[i][1]-changed[i-1][1])<1e-9);
    Scene again=CircuitGeometry.moveSegment(moved,link.id,1,x+.02,y+.02);
    assertEquals(.09,Math.abs(new CircuitSolver().solve(again).readings.get("R1").current),1e-9);
    LabSession session=lab.createSession(); session.open(scene);
    session.apply(s -> CircuitGeometry.moveSegment(s,link.id,0,x,y));
    assertTrue(session.canUndo()); session.undo(); assertSame(scene,session.scene());
  }
  @Test public void wirePolarityFollowsSourceAndClosedSwitch() {
    Scene scene = Scene.empty().add(CircuitsLab.object("battery", "source", 0, 0))
        .add(CircuitsLab.object("switch", "switch", .1, 0))
        .add(CircuitsLab.object("lamp", "lamp", .2, 0));
    scene = CircuitsLab.wire(scene, "positive", "battery", "a", "switch", "a");
    scene = CircuitsLab.wire(scene, "switched", "switch", "b", "lamp", "a");
    scene = CircuitsLab.wire(scene, "negative", "battery", "b", "lamp", "b");
    Map<String, WirePolarity.Pole> poles = WirePolarity.classify(scene);
    assertEquals(WirePolarity.Pole.POSITIVE, poles.get("positive"));
    assertEquals(WirePolarity.Pole.POSITIVE, poles.get("switched"));
    assertEquals(WirePolarity.Pole.NEGATIVE, poles.get("negative"));
    scene = scene.replace(scene.object("switch").property("closed", false));
    assertEquals(WirePolarity.Pole.UNDETERMINED, WirePolarity.classify(scene).get("switched"));
    scene = scene.replace(scene.object("battery").property("voltage", -9));
    assertEquals(WirePolarity.Pole.NEGATIVE, WirePolarity.classify(scene).get("positive"));
    scene = CircuitsLab.wire(scene, "short", "battery", "a", "battery", "b");
    assertEquals(WirePolarity.Pole.UNDETERMINED, WirePolarity.classify(scene).get("short"));
  }
  @Test public void allTwoTerminalComponentsHaveExpectedDcBehavior() {
    String[] types = {"resistor", "rheostat", "capacitor", "inductor", "switch", "lamp", "laser", "flashlight", "ammeter", "voltmeter"};
    for (String type : types) {
      Scene scene = Scene.empty().add(CircuitsLab.object("source", "source", 0, 0))
          .add(CircuitsLab.object("load", type, .1, 0));
      scene = CircuitsLab.wire(scene, "first", "source", "a", "load", "a");
      scene = CircuitsLab.wire(scene, "second", "source", "b", "load", "b");
      LabSession session = lab.createSession(); session.open(scene);
      CircuitSolver.Result result = new CircuitSolver().solve(session.scene());
      assertTrue(type, result.valid);
      double expected = type.equals("capacitor") ? 0 : 9 / (.1 + scene.object("load").number("resistance"));
      assertEquals(type, expected, Math.abs(result.readings.get("load").current), 1e-8);
      if (type.equals("switch")) {
        scene = scene.replace(scene.object("load").property("closed", false));
        assertEquals(0, new CircuitSolver().solve(scene).readings.get("load").current, 1e-12);
      }
    }
  }
  @Test public void junctionAndGroundCompleteCircuit() {
    Scene scene = Scene.empty().add(CircuitsLab.object("battery", "source", 0, 0))
        .add(CircuitsLab.object("resistor", "resistor", .1, 0))
        .add(CircuitsLab.object("node", "junction", .05, 0))
        .add(CircuitsLab.object("earth", "ground", .05, .1));
    scene = CircuitsLab.wire(scene, "a", "battery", "a", "node", "a");
    scene = CircuitsLab.wire(scene, "b", "node", "a", "resistor", "a");
    scene = CircuitsLab.wire(scene, "c", "resistor", "b", "battery", "b");
    scene = CircuitsLab.wire(scene, "d", "node", "a", "earth", "a");
    CircuitSolver.Result result = new CircuitSolver().solve(scene);
    assertTrue(result.valid); assertEquals(9 / 100.1, Math.abs(result.readings.get("resistor").current), 1e-9);
  }
  @Test public void smallComponentContactsFollowRotationAndGrid() {
    SceneObject lamp = CircuitsLab.object("lamp", "lamp", .1, .2)
        .transform(.1, .2, Math.PI / 2);
    double[] a = CircuitGeometry.pin(lamp, "a"), b = CircuitGeometry.pin(lamp, "b");
    assertEquals(.1, a[0], 1e-9);
    assertEquals(.19, a[1], 1e-9);
    assertEquals(.1, b[0], 1e-9);
    assertEquals(.21, b[1], 1e-9);
    assertEquals(.015, CircuitGeometry.snap(.014), 1e-9);
  }
  @Test
  public void ohmSeriesParallelAndDivider() {
    double[] expected = {.09, .03, .09};
    for (int i = 0; i < 3; i++) {
      CircuitSolver.Result r = new CircuitSolver().solve(lab.presets().get(i).scene);
      assertTrue(r.diagnostics.toString(), r.valid);
      assertEquals(expected[i], Math.abs(r.readings.get("R1").current), 1e-9);
      if (i == 2)
        assertEquals(.18, Math.abs(r.readings.get("U1").current), 1e-9);
    }
    CircuitSolver.Result r = new CircuitSolver().solve(lab.presets().get(4).scene);
    assertEquals(3, Math.abs(r.readings.get("R1").voltage), 1e-9);
    assertEquals(6, Math.abs(r.readings.get("R2").voltage), 1e-9);
  }
  @Test
  public void kclAndIndependentNetworks() {
    Scene a = lab.presets().get(0).scene;
    Scene b = Scene.empty()
                  .add(CircuitsLab.object("U2", "source", 0, 2).property("internal", 0))
                  .add(CircuitsLab.object("R2", "resistor", 1, 2).property("resistance", 200));
    b = CircuitsLab.wire(
        CircuitsLab.wire(b, "w3", "U2", "a", "R2", "a"), "w4", "U2", "b", "R2", "b");
    List<SceneObject> objects = new ArrayList<>(a.objects);
    objects.addAll(b.objects);
    List<Scene.Connection> links = new ArrayList<>(a.connections);
    links.addAll(b.connections);
    CircuitSolver.Result r =
        new CircuitSolver().solve(new Scene(objects, links, Collections.emptyMap()));
    assertTrue(r.valid);
    assertEquals(.045, Math.abs(r.readings.get("R2").current), 1e-9);
    assertEquals(0, r.readings.get("R1").current + r.readings.get("U1").current, 1e-9);
  }
  @Test
  public void openSwitchAndIdealShortAreDiagnostic() {
    Scene s = lab.presets().get(0).scene;
    SceneObject r = s.object("R1");
    s = s.replace(new SceneObject(
        r.id, "switch", r.x, r.y, 0, false, CircuitsLab.specification("switch").defaults())
            .property("closed", false));
    CircuitSolver.Result result = new CircuitSolver().solve(s);
    assertTrue(result.valid);
    assertEquals(0, result.readings.get("R1").current, 0);
    Scene shorted = lab.presets().get(3).scene.replace(
        lab.presets().get(3).scene.object("U1").property("internal", 0));
    assertFalse(new CircuitSolver().solve(shorted).valid);
  }
  @Test
  public void geometryNeverDeterminesTopologyAndUndoRestoresTNode() {
    LabSession session = lab.createSession();
    Scene original = lab.presets().get(0).scene;
    session.open(original);
    session.apply(Commands.move("R1", .6, .9, Math.PI));
    assertEquals(2, session.scene().connections.size());
    assertEquals(
        .09, Math.abs(new CircuitSolver().solve(session.scene()).readings.get("R1").current), 1e-9);
    session.undo();
    session.apply(s -> CircuitGeometry.split(s, "w1", 1.2, .65));
    assertEquals(3, session.scene().connections.size());
    assertEquals(3, session.scene().objects.size());
    session.undo();
    assertSame(original, session.scene());
  }
  @Test
  public void presetResetAndValidation() {
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      s.apply(Commands.property("U1", CircuitsLab.specification("source").property("voltage"), 12));
      s.reset();
      assertSame(p.scene, s.scene());
    }
    LabSession s = lab.createSession();
    s.open(lab.presets().get(0).scene);
    Scene before = s.scene();
    try {
      s.apply(scene -> CircuitsLab.wire(scene, "bad", "U1", "missing", "R1", "a"));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(before, s.scene());
  }
}
