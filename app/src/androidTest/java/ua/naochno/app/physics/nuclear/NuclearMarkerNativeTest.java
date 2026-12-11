package ua.naochno.app.physics.nuclear;
import static org.junit.Assert.*;

import android.graphics.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.LabRenderer;
/** Exercises actual Android Canvas pixels: markers remain distinguishable without colour cues. */
@RunWith(AndroidJUnit4.class)
public class NuclearMarkerNativeTest {
  @Test
  public void remainingMarkersAreSolidAndDecayedMarkersAreCrosses() {
    Map<String, Object> properties = NuclearLab.CO.defaults();
    properties.put("count", 100.0);
    SceneObject sample = new SceneObject("sample", "co60", .8, .8, 0, false, properties);
    Scene scene = new Scene(Collections.singletonList(sample), Collections.emptyList(),
        Collections.singletonMap("sample/alive", 50.0));
    LabRenderer.Projection projection = new LabRenderer.Projection() {
      public float x(double metres) {
        return (float) (metres * 200);
      }
      public float y(double metres) {
        return (float) (metres * 200);
      }
      public double worldX(float x) {
        return x / 200.0;
      }
      public double worldY(float y) {
        return y / 200.0;
      }
      public float pixelsPerMetre() {
        return 200;
      }
      public float dp(float value) {
        return value;
      }
    };
    Bitmap bitmap = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888);
    try {
      Canvas canvas = new Canvas(bitmap);
      canvas.drawColor(Color.WHITE);
      new NuclearUi().renderer().draw(canvas, scene, projection, null, false);
      // First marker is centred at (120,120); marker50 at (120,165).
      assertTrue(
          "A survivor fills its horizontal radius", Color.red(bitmap.getPixel(122, 120)) < 220);
      assertTrue("A decayed cross leaves its horizontal radius empty",
          Color.red(bitmap.getPixel(122, 165)) > 240);
      assertTrue(
          "A decayed cross has an inked diagonal", Color.red(bitmap.getPixel(122, 167)) < 220);
    } finally {
      bitmap.recycle();
    }
  }
}
