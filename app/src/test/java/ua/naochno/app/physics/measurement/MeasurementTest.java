package ua.naochno.app.physics.measurement;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
public class MeasurementTest {
  private LabSession setup(int index) {
    MeasurementLab lab = new MeasurementLab();
    LabSession s = lab.createSession();
    s.open(lab.presets().get(index).scene);
    return s;
  }
  @Test
  public void densitySiAndVolumeUnits() {
    assertEquals(2000, MeasurementModel.density(.05, 25e-6), 1e-10);
    assertEquals(.02, MeasurementModel.round(.015, .01), 1e-15);
    PropertySpec volume = MeasurementLab.IRREGULAR.property("volume");
    assertEquals(25e-6, volume.parseDisplay("25"), 1e-15);
    assertEquals(1e-6, new Units.Unit("см³", 1e6, 0).toSI("1"), 0);
    boolean found = false;
    for (Units.Unit unit : Units.choices(volume))
      if (unit.symbol.equals("см³"))
        found = true;
    assertTrue(found);
    for (double v : new double[] {0, -1, Double.NaN}) try {
        MeasurementModel.density(.05, v);
        fail();
      } catch (IllegalArgumentException expected) {
      }
  }
  @Test
  public void geometryRequiredAndRulerUsesEndpointDifference() {
    LabSession s = setup(0);
    MeasurementModel.Reading reading = MeasurementModel.read(s.scene(), s.scene().object("ruler"));
    assertTrue(reading.valid);
    assertEquals(.08, reading.value, 1e-12);
    assertEquals(.02, reading.initial, 1e-12);
    assertEquals(.1, reading.finalValue, 1e-12);
    s.apply(Commands.move("body", .08, .18, 0));
    assertFalse(MeasurementModel.read(s.scene(), s.scene().object("ruler")).valid);
    Scene before = s.snapshot();
    try {
      s.apply(MeasurementModel.record("ruler"));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(before, s.scene());
  }
  @Test
  public void displacedVolumeIsDifferenceOfTwoQuantizedReadings() {
    LabSession s = setup(1);
    MeasurementModel.Reading reading =
        MeasurementModel.read(s.scene(), s.scene().object("cylinder"));
    assertTrue(reading.valid);
    assertEquals(50e-6, reading.initial, 1e-15);
    assertEquals(75e-6, reading.finalValue, 1e-15);
    assertEquals(25e-6, reading.value, 1e-15);
    s.apply(MeasurementModel.record("cylinder"));
    assertEquals(25e-6, MeasurementModel.summary(s.scene(), "body", "volume").mean, 1e-15);
  }
  @Test
  public void measuredMassAndVolumeYieldDensityAfterMovingBody() {
    LabSession s = setup(2);
    s.apply(MeasurementModel.record("balance"));
    s.apply(Commands.move("body", .18, .1125, 0));
    s.apply(MeasurementModel.record("cylinder"));
    double mass = MeasurementModel.summary(s.scene(), "body", "mass").mean,
           volume = MeasurementModel.summary(s.scene(), "body", "volume").mean;
    assertEquals(2000, MeasurementModel.density(mass, volume), 1e-10);
    assertEquals(2, s.scene().connections.size());
    s.apply(Commands.remove("body"));
    assertTrue(s.scene().connections.isEmpty());
    for (String key : s.scene().state.keySet())
      assertTrue(key.startsWith("reads/") || key.startsWith("seed/"));
    s.undo();
    assertEquals(2, s.scene().connections.size());
  }
  @Test
  public void repeatsSeedResetAndTruthEditsInvalidateOldRows() {
    LabSession a = setup(3), b = setup(3);
    for (LabSession s : Arrays.asList(a, b))
      s.apply(Commands.property("balance", MeasurementLab.BALANCE.property("error"), .002));
    for (int i = 0; i < 10; i++) {
      a.apply(MeasurementModel.record("balance"));
      b.apply(MeasurementModel.record("balance"));
    }
    MeasurementModel.Summary sa = MeasurementModel.summary(a.scene(), "body", "mass"),
                             sb = MeasurementModel.summary(b.scene(), "body", "mass");
    assertEquals(sa.mean, sb.mean, 0);
    assertTrue(sa.absolute >= .0025);
    assertEquals(10, sa.count);
    a.apply(Commands.property("body", MeasurementLab.BLOCK.property("mass"), .1));
    assertTrue(a.scene().connections.isEmpty());
    a.undo();
    assertEquals(10, a.scene().connections.size());
    a.reset();
    assertTrue(a.scene().connections.isEmpty());
    assertTrue(a.scene().state.isEmpty());
  }
  @Test
  public void caliperContactAndCapacity() {
    LabSession s = setup(0);
    SceneObject body = s.scene().object("body");
    SceneObject caliper =
        new SceneObject("caliper", "caliper", .04, .1, 0, false, MeasurementLab.CALIPER.defaults());
    s.apply(Commands.add(caliper));
    assertEquals(.08, MeasurementModel.minimumJaw(s.scene(), caliper), 1e-12);
    assertTrue(MeasurementModel.read(s.scene(), caliper).valid);
    s.apply(Commands.property("caliper", MeasurementLab.CALIPER.property("opening"), .07));
    assertFalse(MeasurementModel.read(s.scene(), s.scene().object("caliper")).valid);
  }
  @Test
  public void rowLimitsAndPresetsRemainEditable() {
    LabSession s = setup(3);
    for (int i = 0; i < 20; i++) s.apply(MeasurementModel.record("balance"));
    Scene before = s.snapshot();
    try {
      s.apply(MeasurementModel.record("balance"));
      fail();
    } catch (IllegalArgumentException expected) {
    }
    assertSame(before, s.scene());
    MeasurementLab lab = new MeasurementLab();
    for (Preset p : lab.presets()) {
      LabSession session = lab.createSession();
      session.open(p.scene);
      for (SceneObject o : session.scene().objects)
        for (Measurement m : session.measurements(o.id)) assertTrue(Numbers.finite(m.value));
      session.reset();
      assertTrue(session.scene().connections.isEmpty());
    }
  }
}
