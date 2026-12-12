package ua.naochno.app.physics.core.ui;
import java.util.*;
import ua.naochno.app.physics.atomic.*;
import ua.naochno.app.physics.circuits.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.electrostatics.*;
import ua.naochno.app.physics.fluids.*;
import ua.naochno.app.physics.gravity.*;
import ua.naochno.app.physics.magnetism.*;
import ua.naochno.app.physics.measurement.*;
import ua.naochno.app.physics.mechanics.*;
import ua.naochno.app.physics.nuclear.*;
import ua.naochno.app.physics.optics.*;
import ua.naochno.app.physics.relativity.*;
import ua.naochno.app.physics.thermal.*;
import ua.naochno.app.physics.waves.*;
import ua.naochno.app.physics.unified.*;
/** Integrator-owned registry. Exposed laboratories have a solver, native UI and tests. */
public final class PhysicsRegistry {
  private PhysicsRegistry() {}
  public static List<PhysicsLab> labs() {
    return Arrays.asList(new CircuitsLab(), new OpticsLab(), new MechanicsLab(), new FluidsLab(),
        new ElectrostaticsLab(), new MagnetismLab(), new ThermalLab(), new WaveLab(),
        new GravityLab(), new AtomicLab(), new NuclearLab(), new RelativityLab(),
        new MeasurementLab(), new SpringMeasurementLab());
  }
  public static LabUi ui(String id) {
    switch (id) {
      case "unified":
        return new UnifiedUi();
      case "electrostatics":
        return new ElectrostaticsUi();
      case "measurement":
        return new MeasurementUi();
      case "magnetism":
        return new MagnetismUi();
      case "thermal":
        return new ThermalUi();
      case "optics":
        return new OpticsUi();
      case "gravity":
        return new GravityUi();
      case "atomic":
        return new AtomicUi();
      case "nuclear":
        return new NuclearUi();
      case "relativity":
        return new RelativityUi();
      case "circuits":
        return new CircuitsUi();
      case "mechanics":
        return new MechanicsUi();
      case "fluids":
        return new FluidsUi();
      case "waves":
        return new WaveUi();
      case "spring-measurement":
        return () -> new SpringRenderer();
      default:
        throw new IllegalArgumentException("Невідома лабораторія " + id);
    }
  }
}
