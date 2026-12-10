package ua.naochno.app.physics.core.ui;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import ua.naochno.app.MainActivity;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.measurement.*;

/** Real API-23 MotionEvents, including pointer transitions and cancellation. */
@RunWith(AndroidJUnit4.class)
public class PhysicsTouchTest {
  private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
  private Activity activity;
  private PhysicsWorkspace workspace;
  private PhysicsField field;
  private LabSession session;
  private long downTime, time;
  @Before
  public void setup() {
    Intent intent = new Intent(instrumentation.getTargetContext(), MainActivity.class);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    activity = instrumentation.startActivitySync(intent);
    instrumentation.runOnMainSync(() -> {
      SpringMeasurementLab source = new SpringMeasurementLab();
      session = source.createSession();
      session.open(source.presets().get(0).scene);
      PhysicsLab lab = new PhysicsLab() {
        public String id() {
          return source.id();
        }
        public String title() {
          return source.title();
        }
        public String description() {
          return source.description();
        }
        public String help() {
          return source.help();
        }
        public List<ObjectSpec> catalog() {
          return source.catalog();
        }
        public List<Preset> presets() {
          return source.presets();
        }
        public LabSession createSession() {
          return session;
        }
      };
      workspace = new PhysicsWorkspace(activity, lab, () -> {});
      activity.setContentView(workspace);
      field = findField(workspace);
    });
    instrumentation.waitForIdleSync();
    downTime = SystemClock.uptimeMillis();
    time = downTime;
  }
  private PhysicsField findField(View view) {
    if (view instanceof PhysicsField)
      return (PhysicsField) view;
    if (view instanceof ViewGroup)
      for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
        PhysicsField found = findField(((ViewGroup) view).getChildAt(i));
        if (found != null)
          return found;
      }
    return null;
  }
  @After
  public void finish() {
    instrumentation.runOnMainSync(() -> activity.finish());
  }
  private void event(int action, float... xy) {
    int count = xy.length / 2;
    MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[count];
    MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
    for (int i = 0; i < count; i++) {
      properties[i] = new MotionEvent.PointerProperties();
      properties[i].id = i;
      properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
      coords[i] = new MotionEvent.PointerCoords();
      coords[i].x = xy[i * 2];
      coords[i].y = xy[i * 2 + 1];
      coords[i].pressure = 1;
      coords[i].size = 1;
    }
    MotionEvent event = MotionEvent.obtain(downTime, time += 40, action, count, properties, coords,
        0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
    field.onTouchEvent(event);
    event.recycle();
  }
  @Test
  public void dragCommitsOneUndoEntryAndCancelCommitsNothing() {
    instrumentation.runOnMainSync(() -> {
      Scene initial = session.scene();
      float x = field.x(.55), y = field.y(.65);
      event(MotionEvent.ACTION_DOWN, x, y);
      event(MotionEvent.ACTION_MOVE, x + 100, y + 50);
      assertSame(initial, session.scene());
      event(MotionEvent.ACTION_CANCEL, x + 100, y + 50);
      assertFalse(session.canUndo());
      event(MotionEvent.ACTION_DOWN, x, y);
      event(MotionEvent.ACTION_MOVE, x + 100, y + 50);
      event(MotionEvent.ACTION_UP, x + 100, y + 50);
      assertTrue(session.scene().object("spring-1").x > .4);
      assertTrue(session.undo());
      assertSame(initial, session.scene());
      assertFalse(session.canUndo());
    });
  }
  @Test
  public void pinchCancelsPendingObjectDragAndZoomsWithoutEdits() {
    instrumentation.runOnMainSync(() -> {
      Scene initial = session.scene();
      float x = field.x(.55), y = field.y(.65), scale = field.pixelsPerMetre();
      event(MotionEvent.ACTION_DOWN, x, y);
      event(MotionEvent.ACTION_MOVE, x + 20, y);
      event(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), x, y,
          x + 200, y);
      event(MotionEvent.ACTION_MOVE, x - 50, y, x + 250, y);
      event(MotionEvent.ACTION_MOVE, x - 100, y, x + 300, y);
      event(MotionEvent.ACTION_MOVE, x - 150, y, x + 450, y);
      event(MotionEvent.ACTION_MOVE, x - 200, y, x + 600, y);
      event(MotionEvent.ACTION_MOVE, x - 250, y, x + 750, y);
      event(MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), x - 100,
          y, x + 300, y);
      event(MotionEvent.ACTION_UP, x - 100, y);
      assertSame(initial, session.scene());
      assertFalse(session.canUndo());
      assertTrue("Scale after pinch: " + field.pixelsPerMetre() + "; initial: " + scale,
          field.pixelsPerMetre() > scale);
    });
  }
  @Test
  public void emptyDragPansAndCancelRestoresCamera() {
    instrumentation.runOnMainSync(() -> {
      float origin = field.x(0);
      event(MotionEvent.ACTION_DOWN, 100, 500);
      event(MotionEvent.ACTION_MOVE, 220, 520);
      assertEquals(origin + 120, field.x(0), .1);
      event(MotionEvent.ACTION_CANCEL, 220, 520);
      assertEquals(origin, field.x(0), .1);
      assertFalse(session.canUndo());
    });
  }
  @Test
  public void lockedObjectCannotBeDraggedOrDroppedInTrash() {
    instrumentation.runOnMainSync(() -> {
      session.apply(Commands.lock("spring-1", true));
      Scene initial = session.scene();
      float x = field.x(.55), y = field.y(.65);
      event(MotionEvent.ACTION_DOWN, x, y);
      event(MotionEvent.ACTION_MOVE, field.getWidth() - 20, field.getHeight() - 20);
      event(MotionEvent.ACTION_UP, field.getWidth() - 20, field.getHeight() - 20);
      assertSame(initial, session.scene());
    });
  }
  @Test
  public void dropDeletesAndUndoRestoresObject() {
    instrumentation.runOnMainSync(() -> {
      Scene initial = session.scene();
      float x = field.x(.55), y = field.y(.65);
      event(MotionEvent.ACTION_DOWN, x, y);
      event(MotionEvent.ACTION_MOVE, field.getWidth() - 20, field.getHeight() - 20);
      event(MotionEvent.ACTION_UP, field.getWidth() - 20, field.getHeight() - 20);
      assertTrue(session.scene().objects.isEmpty());
      session.undo();
      assertSame(initial, session.scene());
    });
  }
  @Test
  public void inspectorClosesBeforeWorkspaceExitAndStateRestores() {
    instrumentation.runOnMainSync(() -> {
      workspace.selected("spring-1");
      assertTrue(workspace.closePanel());
      assertFalse(workspace.closePanel());
      session.apply(Commands.property("spring-1", SpringMeasurementLab.SPRING.property("k"), 200));
      android.os.Bundle saved = workspace.saveState();
      session.apply(Commands.clear());
      workspace.restoreState(saved);
      assertEquals(200, session.scene().object("spring-1").number("k"), 0);
      assertFalse(session.canUndo());
      session.reset();
      assertEquals(100, session.scene().object("spring-1").number("k"), 0);
    });
  }
}
