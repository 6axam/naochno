package ua.naochno.app.physics.core.ui;

import android.content.Context;
import android.view.View;
import java.util.*;
import ua.naochno.app.physics.core.*;

/** A fresh UI adapter is created for each workspace; solvers remain Android-independent. */
public interface LabUi {
  LabRenderer renderer();
  default List<LabTool> tools() {
    return Collections.emptyList();
  }
  /** Return a module-owned inspector section, or null. Apply commands then invoke changed. */
  default View inspectorSection(
      Context context, LabSession session, SceneObject selected, Runnable changed) {
    return null;
  }
}
