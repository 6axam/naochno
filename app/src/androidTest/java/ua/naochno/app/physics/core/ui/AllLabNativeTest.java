package ua.naochno.app.physics.core.ui;

import static org.junit.Assert.*;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.os.ParcelFileDescriptor;
import android.view.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import ua.naochno.app.MainActivity;
import ua.naochno.app.physics.core.*;

/** Every preset is attached, drawn, selected and edited through native Views on API23. */
@RunWith(AndroidJUnit4.class)
public class AllLabNativeTest {
  private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
  private PhysicsField field(View v) {
    if (v instanceof PhysicsField)
      return (PhysicsField) v;
    if (v instanceof ViewGroup)
      for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
        PhysicsField f = field(((ViewGroup) v).getChildAt(i));
        if (f != null)
          return f;
      }
    return null;
  }
  private String shell(String command) throws IOException {
    ParcelFileDescriptor descriptor =
        instrumentation.getUiAutomation().executeShellCommand(command);
    ByteArrayOutputStream result = new ByteArrayOutputStream();
    try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
      byte[] bytes = new byte[1024];
      int count;
      while ((count = in.read(bytes)) != -1) result.write(bytes, 0, count);
    }
    return result.toString("UTF-8");
  }
  @Test
  public void allRegisteredPresetsRenderAndExposeInspectableObjects() throws Exception {
    Intent intent = new Intent(instrumentation.getTargetContext(), MainActivity.class);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    Activity activity = instrumentation.startActivitySync(intent);
    List<String> errors = new ArrayList<>();
    try {
      for (PhysicsLab source : PhysicsRegistry.labs()) {
        boolean screenshot = true;
        for (Preset preset : source.presets()) {
          final PhysicsWorkspace[] workspace = new PhysicsWorkspace[1];
          final LabSession session = source.createSession();
          try {
            instrumentation.runOnMainSync(() -> {
              session.open(preset.scene);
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
                public double metresPerWorldUnit() {
                  return source.metresPerWorldUnit();
                }
                public SceneObject createObject(ObjectSpec type, String id, double x, double y) {
                  return source.createObject(type, id, x, y);
                }
              };
              workspace[0] =
                  new PhysicsWorkspace(activity, lab, PhysicsRegistry.ui(lab.id()), () -> {});
              activity.setContentView(workspace[0]);
            });
            instrumentation.waitForIdleSync();
            final boolean save = screenshot;
            instrumentation.runOnMainSync(() -> {
              PhysicsWorkspace view = workspace[0];
              PhysicsField f = field(view);
              assertNotNull(f);
              assertTrue(f.getWidth() > f.getHeight());
              if (session.timeDependent())
                for (int i = 0; i < 12; i++) session.step(FixedStepClock.DT);
              view.changed();
              Bitmap image =
                  Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
              Canvas screenshotCanvas = new Canvas(image);
              screenshotCanvas.drawColor(0xfff9f9f7);
              view.draw(screenshotCanvas);
              if (save) {
                try {
                  File directory = new File(activity.getExternalFilesDir(null), "physics-qa");
                  directory.mkdirs();
                  try (FileOutputStream out =
                           new FileOutputStream(new File(directory, source.id() + ".png"))) {
                    image.compress(Bitmap.CompressFormat.PNG, 100, out);
                  }
                } catch (IOException e) {
                  throw new RuntimeException(e);
                }
              }
              image.recycle();
              for (SceneObject object : session.scene().objects) {
                view.selected(object.id);
                Bitmap inspection =
                    Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.RGB_565);
                view.draw(new Canvas(inspection));
                inspection.recycle();
                assertTrue(view.closePanel());
                for (Measurement m : session.measurements(object.id))
                  assertTrue(Numbers.finite(m.value));
              }
              if (!session.scene().objects.isEmpty()) {
                SceneObject object = session.scene().objects.get(0);
                float x = f.x(object.x), y = f.y(object.y);
                if (x > 50 && x < f.getWidth() - 50 && y > f.dp(70)
                    && y < f.getHeight() - f.dp(70)) {
                  long now = android.os.SystemClock.uptimeMillis();
                  MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
                  f.onTouchEvent(down);
                  down.recycle();
                  MotionEvent cancel =
                      MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_CANCEL, x, y, 0);
                  f.onTouchEvent(cancel);
                  cancel.recycle();
                }
              }
              if (!session.scene().connections.isEmpty()) {
                view.selected("@connection:" + session.scene().connections.get(0).id);
                assertTrue(view.closePanel());
              }
              android.os.Bundle state = view.saveState();
              view.restoreState(state);
              view.pause();
            });
            screenshot = false;
          } catch (Throwable failure) {
            errors.add(source.id() + "/" + preset.id + ": " + failure);
          }
        }
      }
      shell("mkdir -p /sdcard/Download/naochno-qa");
      for (PhysicsLab lab : PhysicsRegistry.labs()) {
        shell("cp /sdcard/Android/data/ua.naochno.app/files/physics-qa/" + lab.id()
            + ".png /sdcard/Download/naochno-qa/" + lab.id() + ".png");
        assertTrue(shell("ls /sdcard/Download/naochno-qa/" + lab.id() + ".png")
                .contains(lab.id() + ".png"));
      }
    } finally {
      instrumentation.runOnMainSync(activity::finish);
    }
    assertTrue(errors.toString(), errors.isEmpty());
  }
}
