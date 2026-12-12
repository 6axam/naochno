package ua.naochno.app.physics.unified;

import ua.naochno.app.physics.circuits.CircuitSolver;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;
import ua.naochno.app.physics.optics.OpticsLab;

/** Supplies the optical solver with a light source driven by each electrical lamp. */
public final class ElectricLight {
  private ElectricLight() {}

  public static Scene opticalScene(Scene unified) {
    Scene circuit = ScenePartition.extract(unified, "circuits");
    Scene optical = ScenePartition.extract(unified, "optics");
    CircuitSolver.Result result = new CircuitSolver().solve(circuit);
    for (SceneObject object : circuit.objects) {
      if (!object.typeId.equals("lamp")) continue;
      CircuitSolver.Reading reading = result.readings.get(object.id);
      double power = result.valid && reading != null ? Math.abs(reading.power) : 0;
      SceneObject lamp = OpticsLab.object(object.id, "bulb", object.x, object.y)
          .transform(object.x, object.y, object.angle)
          .property("enabled", power > 1e-9)
          .property("brightness", Math.max(.1, Math.min(1, power)));
      optical = optical.add(lamp);
    }
    return optical;
  }
}
