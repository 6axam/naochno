package ua.naochno.app.physics.unified;

import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.circuits.CircuitSolver;

/** Gives magnetic components the current calculated by the shared DC circuit. */
public final class MagneticCircuit {
  private MagneticCircuit() {}
  public static Scene project(Scene unified) {
    Scene magnetic = ScenePartition.extract(unified, "magnetism");
    CircuitSolver.Result result = new CircuitSolver().solve(CircuitBridge.project(unified));
    Set<String> connected = new HashSet<>();
    for (Scene.Connection c : unified.connections) if (CircuitBridge.isWire(unified, c)) {
      connected.add(c.fromId); connected.add(c.toId);
    }
    List<SceneObject> objects = new ArrayList<>();
    Map<String, Double> state = new LinkedHashMap<>(magnetic.state);
    for (SceneObject object : magnetic.objects) {
      CircuitSolver.Reading reading = result.readings.get(object.id);
      if (connected.contains(object.id) && reading != null) {
        double current = result.valid ? Math.max(-100, Math.min(100, reading.current)) : 0;
        if (object.properties.containsKey("current")) object = object.property("current", current);
        if (object.typeId.equals("galvanometer")) state.put(object.id + ".circuitCurrent", current);
      } else state.remove(object.id + ".circuitCurrent");
      objects.add(object);
    }
    return new Scene(objects, magnetic.connections, state);
  }
}
