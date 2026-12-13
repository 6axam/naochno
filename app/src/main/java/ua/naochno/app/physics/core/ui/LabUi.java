package ua.naochno.app.physics.core.ui;

import android.content.Context;
import android.view.View;
import java.util.*;
import ua.naochno.app.physics.core.*;

/** A fresh UI adapter is created for each workspace; solvers remain Android-independent. */
public interface LabUi {
  LabRenderer renderer();
  default void setSimulationRunning(boolean running) {}
  default boolean showProperty(SceneObject object, PropertySpec property) {
    return true;
  }
  default List<DisplayOption> displayOptions() {
    return Collections.emptyList();
  }
  default void setDisplayOption(String id, boolean enabled) {}
  default List<PlotSpec> plots() {
    return Collections.emptyList();
  }
  /** Return NaN when no meaningful scalar can be sampled (host leaves a gap). */
  default double plotXValue(
      LabSession session, String plotId, String objectId, double timeSeconds) {
    return timeSeconds;
  }
  default double plotValue(LabSession session, String plotId, String objectId) {
    return Double.NaN;
  }
  default double snapMetres() {
    return 0;
  }
  default double rotationStepRadians() {
    return Math.PI / 8;
  }

  default List<LabTool> tools() {
    return Collections.emptyList();
  }
  default View connectionInspector(
      Context context, LabSession session, Scene.Connection connection, Runnable changed) {
    return null;
  }
  /** Return a module-owned inspector section, or null. Apply commands then invoke changed. */
  default View inspectorSection(
      Context context, LabSession session, SceneObject selected, Runnable changed) {
    return null;
  }
}
