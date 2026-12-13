package ua.naochno.app.physics.unified;

import ua.naochno.app.physics.circuits.CircuitSolver;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;
import ua.naochno.app.physics.optics.OpticsLab;

/** Supplies the optical solver with a light source driven by each electrical lamp. */
public final class ElectricLight {
  private ElectricLight() {}

  public static Scene opticalScene(Scene unified) { return opticalScene(unified,true); }
  public static Scene opticalScene(Scene unified, boolean running) {
    Scene circuit = CircuitBridge.project(unified);
    Scene optical = ScenePartition.extract(unified, "optics");
    CircuitSolver.Result result = new CircuitSolver().solve(circuit);
    for (SceneObject object : optical.objects) {
      if (!object.typeId.equals("bulb")) continue;
      boolean wired = false;
      for (Scene.Connection link : circuit.connections)
        if (link.fromId.equals(object.id) || link.toId.equals(object.id)) { wired = true; break; }
      if (!wired) continue;
      CircuitSolver.Reading reading = result.readings.get(object.id);
      double power = reading != null ? Math.abs(reading.power) : 0;
      optical = optical.replace(object.property("enabled", (Boolean) object.properties.get("enabled")
          && running && power > 1e-9).property("brightness", Math.max(.1, Math.min(1, power))));
    }
    for (SceneObject object : circuit.objects) {
      if ((!object.typeId.equals("lamp") && !object.typeId.equals("laser")
              && !object.typeId.equals("flashlight"))
          || unified.object(object.id).typeId.equals("optics:bulb"))
        continue;
      CircuitSolver.Reading reading = result.readings.get(object.id);
      double power = reading != null ? Math.abs(reading.power) : 0;
      String opticalType = object.typeId.equals("lamp") ? "bulb" : object.typeId;
      double offset = object.typeId.equals("lamp") ? 0 : .005;
      double x = object.x + offset * Math.cos(object.angle), y = object.y + offset * Math.sin(object.angle);
      SceneObject lamp = OpticsLab.object(object.id, opticalType, x, y)
          .transform(x, y, object.angle)
          .property("enabled", running && power > 1e-9)
          .property("brightness", Math.max(.1, Math.min(1, power)));
      optical = optical.add(lamp);
    }
    return optical;
  }
}
