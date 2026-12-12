package ua.naochno.app.physics.unified;

import java.util.*;
import ua.naochno.app.physics.core.*;

/** Owns edit history and advances the original solvers against one shared scene. */
public final class UnifiedSession extends BaseLabSession {
  private final Map<String, LabSession> modules = new LinkedHashMap<>();
  public UnifiedSession() {
    for (PhysicsLab lab : UnifiedLab.modules()) modules.put(lab.id(), lab.createSession());
  }
  public LabSession nativeSession(String id) {
    LabSession session = modules.get(id);
    if (session == null) throw new IllegalArgumentException("Невідома лабораторія");
    return session;
  }
  private static String owner(SceneObject object) {
    int colon = object.typeId.indexOf(':');
    if (colon <= 0) throw new IllegalArgumentException("Невідомий тип об’єкта");
    return object.typeId.substring(0, colon);
  }
  private static Scene project(Scene scene, String id) {
    if (id.equals("mechanics")) return MechanicalAttachments.project(scene);
    if (id.equals("circuits")) return CircuitBridge.project(scene);
    if (id.equals("magnetism")) return MagneticCircuit.project(scene);
    return ScenePartition.extract(scene, id);
  }
  private static Scene replace(Scene scene, String id, Scene part) {
    if (id.equals("mechanics")) return MechanicalAttachments.merge(scene, part);
    if (id.equals("circuits")) return CircuitBridge.replace(scene, part);
    return ScenePartition.replace(scene, id, part);
  }
  protected void validate(Scene scene) {
    for (SceneObject o : scene.objects) UnifiedLab.module(owner(o));
    MechanicalAttachments.validate(scene);
    for (Scene.Connection c : scene.connections) {
      if (!owner(scene.object(c.fromId)).equals(owner(scene.object(c.toId)))
          && !MechanicalAttachments.isAttachment(c) && !CircuitBridge.isWire(scene, c))
        throw new IllegalArgumentException("Несумісні точки з’єднання");
    }
    for (PhysicsLab lab : UnifiedLab.modules()) {
      Scene part = project(scene, lab.id());
      if (!part.objects.isEmpty() || !part.connections.isEmpty() || !part.state.isEmpty())
        lab.createSession().open(part);
    }
  }
  protected void onSceneChanged(Scene previous, Scene current) {
    Scene adjusted = MechanicalAttachments.followMounts(previous, current);
    for (PhysicsLab lab : UnifiedLab.modules()) {
      String id = lab.id();
      LabSession module = modules.get(id);
      Scene part = project(adjusted, id);
      module.open(part);
      adjusted = replace(adjusted, id, module.scene());
    }
    publish(adjusted);
  }
  public boolean timeDependent() { return true; }
  public void step(double dt) {
    super.step(dt);
    Scene result = scene();
    LabSession mechanics = modules.get("mechanics");
    mechanics.step(dt);
    Scene moved = MechanicalAttachments.merge(result, mechanics.scene());
    for (PhysicsLab lab : UnifiedLab.modules()) {
      String id = lab.id();
      if (id.equals("mechanics")) continue;
      LabSession module = modules.get(id);
      Scene before = project(result, id), after = project(moved, id);
      boolean changed = false;
      for (SceneObject o : after.objects) {
        SceneObject old = before.object(o.id);
        if (o.x != old.x || o.y != old.y || o.angle != old.angle || !o.properties.equals(old.properties)) { changed = true; break; }
      }
      if (changed) module.open(after);
      if (module.timeDependent() && !module.scene().objects.isEmpty()) module.step(dt);
      moved = replace(moved, id, module.scene());
    }
    modules.get("circuits").open(project(moved, "circuits"));
    publish(moved);
  }
  public List<Measurement> measurements(String objectId) {
    SceneObject object = scene().object(objectId);
    List<Measurement> values = new ArrayList<>(nativeSession(owner(object)).measurements(objectId));
    if (object.typeId.equals("optics:bulb"))
      values.addAll(nativeSession("circuits").measurements(objectId));
    return values;
  }
  public List<String> diagnostics() {
    List<String> diagnostics = new ArrayList<>();
    for (PhysicsLab lab : UnifiedLab.modules()) {
      LabSession session = modules.get(lab.id());
      if (!session.scene().objects.isEmpty()) diagnostics.addAll(session.diagnostics());
    }
    return diagnostics;
  }
  /** A module sees its own object types and writes one atomic edit into shared history. */
  public LabSession view(final String id) {
    UnifiedLab.module(id);
    final UnifiedSession shared = this;
    return new LabSession() {
      public Scene scene() { return project(shared.scene(), id); }
      public void apply(SceneCommand command) {
        shared.apply(s -> replace(s, id, command.apply(project(s, id))));
      }
      public void reset() { shared.reset(); }
      public void open(Scene initial) { shared.open(replace(shared.scene(), id, initial)); }
      public boolean undo() { return shared.undo(); }
      public boolean redo() { return shared.redo(); }
      public boolean canUndo() { return shared.canUndo(); }
      public boolean canRedo() { return shared.canRedo(); }
      public boolean timeDependent() { return shared.timeDependent(); }
      public void step(double dt) { shared.step(dt); }
      public List<Measurement> measurements(String objectId) { return shared.measurements(objectId); }
      public List<String> diagnostics() { return nativeSession(id).diagnostics(); }
      public Scene snapshot() { return scene(); }
      public Scene initialSnapshot() { return project(shared.initialSnapshot(), id); }
      public void restore(Scene baseline, Scene current) {
        shared.restore(replace(shared.initialSnapshot(), id, baseline),
            replace(shared.scene(), id, current));
      }
    };
  }
}
