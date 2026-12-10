package ua.naochno.app.physics.core;
import java.util.List;
public interface LabSession {
  Scene scene();
  void apply(SceneCommand command);
  void reset();
  void open(Scene initial);
  boolean undo();
  boolean redo();
  boolean canUndo();
  boolean canRedo();
  boolean timeDependent();
  void step(double dt);
  List<Measurement> measurements(String objectId);
  List<String> diagnostics();
  Scene snapshot();
  Scene initialSnapshot();
  void restore(Scene baseline, Scene current);
}
