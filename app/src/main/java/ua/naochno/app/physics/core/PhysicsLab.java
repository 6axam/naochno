package ua.naochno.app.physics.core;
import java.util.List;
/** Pure Java module contract. The Android renderer is registered separately. */
public interface PhysicsLab {
  String id();
  String title();
  String description();
  String help();
  List<ObjectSpec> catalog();
  List<Preset> presets();
  LabSession createSession();
  default SceneObject createObject(ObjectSpec type, String id, double x, double y) {
    return new SceneObject(id, type.typeId, x, y, 0, false, type.defaults());
  }
  /** Physical metres represented by one 220dp camera unit; model transforms stay SI. */
  default double metresPerWorldUnit() {
    return 1;
  }
}
