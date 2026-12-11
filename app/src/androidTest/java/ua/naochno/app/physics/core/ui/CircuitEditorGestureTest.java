package ua.naochno.app.physics.core.ui;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import ua.naochno.app.MainActivity;
import ua.naochno.app.physics.circuits.CircuitGeometry;
import ua.naochno.app.physics.circuits.CircuitSolver;
import ua.naochno.app.physics.circuits.CircuitsLab;
import ua.naochno.app.physics.circuits.CircuitsUi;
import ua.naochno.app.physics.core.LabSession;
import ua.naochno.app.physics.core.ObjectSpec;
import ua.naochno.app.physics.core.PhysicsLab;
import ua.naochno.app.physics.core.Preset;
import ua.naochno.app.physics.core.Scene;
import ua.naochno.app.physics.core.SceneObject;

/**
 * Native field events exercise the production circuit renderer, tools, host and commands together.
 */
@RunWith(AndroidJUnit4.class)
public class CircuitEditorGestureTest {
  private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
  private final CircuitsLab source = new CircuitsLab();
  private Activity activity;
  private PhysicsWorkspace workspace;
  private PhysicsField field;
  private CircuitsUi ui;
  private LabSession session;
  private long downTime, eventTime;

  @Before
  public void setup() {
    Intent intent = new Intent(instrumentation.getTargetContext(), MainActivity.class);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    activity = instrumentation.startActivitySync(intent);
    instrumentation.runOnMainSync(() -> {
      session = source.createSession();
      session.open(Scene.empty()
              .add(CircuitsLab.object("R1", "resistor", .7, .8))
              .add(CircuitsLab.object("R2", "resistor", 1.9, .8))
              // Coincident geometry must not create an electrical junction by itself.
              .add(CircuitsLab.object("J1", "junction", .95, .8)));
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
      ui = new CircuitsUi();
      workspace = new PhysicsWorkspace(activity, lab, ui, () -> {});
      activity.setContentView(workspace);
      field = findField(workspace);
    });
    instrumentation.waitForIdleSync();
    assertNotNull(field);
    assertTrue(field.getWidth() > 0);
    assertTrue(field.getHeight() > 0);
    downTime = eventTime = SystemClock.uptimeMillis();
  }

  @After
  public void finish() {
    if (activity != null)
      instrumentation.runOnMainSync(() -> activity.finish());
  }

  private PhysicsField findField(View view) {
    if (view instanceof PhysicsField)
      return (PhysicsField) view;
    if (view instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) view;
      for (int i = 0; i < group.getChildCount(); i++) {
        PhysicsField result = findField(group.getChildAt(i));
        if (result != null)
          return result;
      }
    }
    return null;
  }

  private void event(int action, float... xy) {
    if (action == MotionEvent.ACTION_DOWN)
      downTime = eventTime + 40;
    int count = xy.length / 2;
    MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[count];
    MotionEvent.PointerCoords[] coordinates = new MotionEvent.PointerCoords[count];
    for (int i = 0; i < count; i++) {
      properties[i] = new MotionEvent.PointerProperties();
      properties[i].id = i;
      properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
      coordinates[i] = new MotionEvent.PointerCoords();
      coordinates[i].x = xy[i * 2];
      coordinates[i].y = xy[i * 2 + 1];
      coordinates[i].pressure = 1;
      coordinates[i].size = 1;
    }
    MotionEvent event = MotionEvent.obtain(downTime, eventTime += 40, action, count, properties,
        coordinates, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
    field.onTouchEvent(event);
    event.recycle();
  }

  private float[] pin(String objectId, String port) {
    double[] coordinate = CircuitGeometry.pin(session.scene().object(objectId), port);
    return new float[] {field.x(coordinate[0]), field.y(coordinate[1])};
  }

  private void tapPin(String objectId, String port) {
    float[] coordinate = pin(objectId, port);
    event(MotionEvent.ACTION_DOWN, coordinate);
    event(MotionEvent.ACTION_UP, coordinate);
  }

  private void assertWire(String from, String fromPort, String to, String toPort) {
    assertEquals(1, session.scene().connections.size());
    Scene.Connection connection = session.scene().connections.get(0);
    assertEquals(from, connection.fromId);
    assertEquals(fromPort, connection.fromPort);
    assertEquals(to, connection.toId);
    assertEquals(toPort, connection.toPort);
  }

  @Test
  public void twoTapsPrioritizePinOverCoincidentObjectAndCommitOneWire() {
    instrumentation.runOnMainSync(() -> {
      Scene before = session.scene();
      float[] start = pin("R1", "b");
      // The ordinary body hit belongs to J1; the visible R1:b pin must take priority.
      assertEquals("J1", ui.renderer().hitTest(before, field, start[0], start[1]));
      assertEquals("pin:R1:b", ui.renderer().hitHandle(before, field, start[0], start[1]).handleId);
      assertSame(LabTool.SELECT, field.tool);
      tapPin("R1", "b");
      assertSame(before, session.scene());
      assertFalse(session.canUndo());
      tapPin("R2", "a");
      assertWire("R1", "b", "R2", "a");
      assertSame(before.object("R1"), session.scene().object("R1"));
      assertSame(before.object("J1"), session.scene().object("J1"));
      assertTrue(session.undo());
      assertSame(before, session.scene());
      assertFalse(session.canUndo());
    });
  }

  @Test
  public void draggingBetweenPinsKeepsPreviewOutOfHistoryUntilUp() {
    instrumentation.runOnMainSync(() -> {
      Scene before = session.scene();
      float[] start = pin("R1", "b"), end = pin("R2", "a");
      event(MotionEvent.ACTION_DOWN, start);
      event(MotionEvent.ACTION_MOVE, (start[0] + end[0]) / 2, start[1] - field.dp(36));
      event(MotionEvent.ACTION_MOVE, end);
      assertSame(before, session.scene());
      assertFalse(session.canUndo());
      event(MotionEvent.ACTION_UP, end);
      assertWire("R1", "b", "R2", "a");
      assertSame(before.object("R1"), session.scene().object("R1"));
      assertTrue(session.undo());
      assertSame(before, session.scene());
      assertFalse(session.canUndo());
    });
  }

  @Test
  public void cancelDiscardsDraggedWireBeforeTheNextPinTap() {
    instrumentation.runOnMainSync(() -> {
      Scene before = session.scene();
      float[] start = pin("R1", "b"), end = pin("R2", "a");
      event(MotionEvent.ACTION_DOWN, start);
      event(MotionEvent.ACTION_MOVE, end);
      event(MotionEvent.ACTION_CANCEL, end);
      assertSame(before, session.scene());
      assertFalse(session.canUndo());
      tapPin("R2", "a");
      assertSame(
          "A cancelled source pin must not survive into the next gesture", before, session.scene());
      tapPin("R1", "b");
      assertWire("R2", "a", "R1", "b");
    });
  }

  @Test
  public void cancelBetweenTwoTapsClearsPendingToolEvenWithoutAnActiveGesture() {
    instrumentation.runOnMainSync(() -> {
      Scene before = session.scene();
      tapPin("R1", "b");
      float[] start = pin("R1", "b");
      event(MotionEvent.ACTION_CANCEL, start);
      tapPin("R2", "a");
      assertSame("Pending tap-to-connect state must be cancelled too", before, session.scene());
      assertFalse(session.canUndo());
      tapPin("R1", "b");
      assertWire("R2", "a", "R1", "b");
    });
  }

  @Test
  public void pinchBetweenWireTapsCancelsPendingEndpointAndDoesNotEditNetlist() {
    instrumentation.runOnMainSync(() -> {
      Scene before = session.scene();
      tapPin("R1", "b");
      float scale = field.pixelsPerMetre(), center = field.x(1.3);
      float y = field.getHeight() * .65f;
      float radius = Math.min(center, field.getWidth() - center) * .82f;
      event(MotionEvent.ACTION_DOWN, center - radius * .25f, y);
      event(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          center - radius * .25f, y, center + radius * .25f, y);
      for (float span : new float[] {.4f, .6f, .8f, 1f}) {
        event(MotionEvent.ACTION_MOVE, center - radius * span, y, center + radius * span, y);
      }
      event(MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          center - radius, y, center + radius, y);
      event(MotionEvent.ACTION_UP, center - radius, y);
      assertTrue("The sequence must exercise actual scaling", field.pixelsPerMetre() > scale);
      assertSame(before, session.scene());
      assertFalse(session.canUndo());
      float[] visibleStart = pin("R1", "b"), visibleEnd = pin("R2", "a");
      assertTrue(visibleStart[0] >= 0 && visibleStart[0] < field.getWidth());
      assertTrue(visibleEnd[0] >= 0 && visibleEnd[0] < field.getWidth());
      tapPin("R2", "a");
      assertSame("Pinch must discard the first wire endpoint", before, session.scene());
      tapPin("R1", "b");
      assertWire("R2", "a", "R1", "b");
    });
  }

  private List<String> netlist(Scene scene) {
    List<String> signatures = new ArrayList<>();
    for (Scene.Connection c : scene.connections) {
      signatures.add(c.id + "|" + c.fromId + ":" + c.fromPort + "|" + c.toId + ":" + c.toPort);
    }
    return signatures;
  }

  @Test
  public void componentDragSnapsToFiveCentimetresAndPreservesElectricalTopology() {
    instrumentation.runOnMainSync(() -> {
      Scene initial = source.presets().get(0).scene;
      session.open(initial);
      workspace.changed();
      SceneObject resistor = initial.object("R1");
      List<String> expectedNetlist = netlist(initial);
      float x = field.x(resistor.x), y = field.y(resistor.y);
      float targetX = field.x(resistor.x + .137), targetY = field.y(resistor.y + .083);
      event(MotionEvent.ACTION_DOWN, x, y);
      event(MotionEvent.ACTION_MOVE, targetX, targetY);
      assertSame(initial, session.scene());
      event(MotionEvent.ACTION_UP, targetX, targetY);
      SceneObject moved = session.scene().object("R1");
      assertEquals(CircuitGeometry.snap(resistor.x + .137), moved.x, 1e-6);
      assertEquals(CircuitGeometry.snap(resistor.y + .083), moved.y, 1e-6);
      assertEquals(resistor.angle, moved.angle, 0);
      assertEquals(expectedNetlist, netlist(session.scene()));
      assertEquals(.09,
          Math.abs(new CircuitSolver().solve(session.scene()).readings.get("R1").current), 1e-9);
      assertTrue(session.undo());
      assertSame(initial, session.scene());
      assertEquals(expectedNetlist, netlist(session.scene()));
      assertFalse(session.canUndo());
    });
  }
}
