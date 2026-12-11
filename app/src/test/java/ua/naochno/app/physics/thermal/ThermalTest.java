package ua.naochno.app.physics.thermal;
import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class ThermalTest {
  @Test
  public void editingThermalInitialStateAndUndoPreserveHeatHistory() {
    ThermalLab lab = new ThermalLab();
    LabSession session = lab.createSession();
    session.open(lab.presets().get(1).scene);
    for (int i = 0; i < 120; i++) session.step(1.0 / 120);
    Scene before = session.snapshot();
    double heat = before.object("gas").number("Q");
    assertTrue(heat > 0);
    session.apply(
        Commands.property("gas", ThermalLab.spec("vessel").property("temperature"), 400.0));
    assertEquals(0, session.scene().object("gas").number("Q"), 0);
    session.undo();
    assertSame(before, session.scene());
    assertEquals(heat, session.scene().object("gas").number("Q"), 0);
  }
  @Test
  public void idealGasAndBoylesLaw() {
    double p = Thermodynamics.pressure(1, 300, .024);
    assertEquals(103930.78, p, .02);
    assertEquals(p / 2, Thermodynamics.pressure(1, 300, .048), 1e-8);
  }
  @Test
  public void fixedAndFreePistonConserveFirstLaw() {
    for (boolean free : new boolean[] {false, true}) {
      Thermodynamics.GasStep r = Thermodynamics.heatGas(
          1, 300, .024, 1.5 * Thermodynamics.R, 100, 10, free, false, 103930.7827);
      assertEquals(1000, r.heat, 1e-10);
      assertEquals(r.deltaU, r.heat - r.work, 1e-8);
      if (!free)
        assertEquals(0, r.work, 0);
      else
        assertEquals(103930.7827, Thermodynamics.pressure(1, r.temperature, r.volume), 1e-8);
    }
  }
  @Test
  public void isothermalWorkAndHeatEqual() {
    Thermodynamics.GasStep r = Thermodynamics.heatGas(1, 300, .024, 1.5 * Thermodynamics.R, 0, 1,
        true, true, Thermodynamics.pressure(1, 300, .048));
    assertEquals(.048, r.volume, 1e-12);
    assertEquals(300, r.temperature, 0);
    assertEquals(0, r.deltaU, 0);
    assertEquals(Thermodynamics.R * 300 * Math.log(2), r.work, 1e-8);
    assertEquals(r.work, r.heat, 0);
  }
  @Test
  public void equalCapacityBodiesReachFiftyCelsiusAndConserveHeat() {
    double t1 = 293.15, t2 = 353.15, c1 = 1000, c2 = 1000;
    for (int i = 0; i < 1200; i++) {
      double q = Thermodynamics.exchangedHeat(c1, t1, c2, t2, 1000, 1.0 / 120);
      t1 += q / c1;
      t2 -= q / c2;
    }
    assertEquals(323.15, t1, 1e-6);
    assertEquals(323.15, t2, 1e-6);
    assertEquals(646300, c1 * t1 + c2 * t2, 1e-6);
    assertEquals(323.15, Thermodynamics.equilibriumTemperature(c1, 293.15, c2, 353.15), 1e-10);
  }
  @Test
  public void presetsRunEditResetAndEnergyBalance() {
    ThermalLab lab = new ThermalLab();
    for (Preset preset : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(preset.scene);
      for (int i = 0; i < 120; i++) s.step(1.0 / 120);
      for (SceneObject o : s.scene().objects)
        for (Measurement m : s.measurements(o.id)) assertTrue(Numbers.finite(m.value));
      if (preset.id.equals("isochoric")) {
        SceneObject gas = s.scene().object("gas");
        assertEquals(gas.number("deltaU"), gas.number("Q") - gas.number("A"), 1e-8);
      }
      s.reset();
      assertEquals(preset.scene.objects.size(), s.scene().objects.size());
      for (SceneObject o : preset.scene.objects)
        if (o.properties.containsKey("temperature"))
          assertEquals(o.number("temperature"), s.scene().object(o.id).number("temperature"), 0);
    }
  }
  @Test
  public void invalidTemperatureCannotPoisonModel() {
    ThermalLab lab = new ThermalLab();
    LabSession s = lab.createSession();
    s.open(lab.presets().get(0).scene);
    Scene scene = s.scene();
    try {
      s.apply(Commands.property("gas", ThermalLab.spec("piston").property("temperature"), -10));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(scene, s.scene());
  }
}
