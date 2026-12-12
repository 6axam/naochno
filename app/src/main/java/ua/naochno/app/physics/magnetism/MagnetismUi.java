package ua.naochno.app.physics.magnetism;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;

public final class MagnetismUi implements LabUi {
  private final Renderer renderer = new Renderer();
  public LabRenderer renderer() {
    return renderer;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("vectors", "Вектори B", false),
        new DisplayOption("lines", "Лінії сумарного поля", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("vectors"))
      renderer.vectors = enabled;
    if (id.equals("lines")) {
      renderer.lines = enabled;
      renderer.sourceScene = null;
    }
  }
  public List<PlotSpec> plots() {
    return Arrays.asList(new PlotSpec("B", "Магнітне поле", "t, с", "|B|, Тл", "Тл"),
        new PlotSpec("emf", "ЕРС індукції", "t, с", "ЕРС, В", "В"));
  }
  public double plotValue(LabSession session, String plotId, String objectId) {
    if (objectId == null || session.scene().objects.isEmpty())
      return Double.NaN;
    MagnetismLab.Session s = (MagnetismLab.Session) session;
    SceneObject o = s.scene().object(objectId);
    if (plotId.equals("emf"))
      return o.typeId.equals("pickup") ? s.emf(objectId) : Double.NaN;
    double[] b = new double[3];
    s.field().sample(o.x, o.y, o.id, b);
    return Math.sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]);
  }
  public View inspectorSection(
      Context context, LabSession session, SceneObject selected, Runnable changed) {
    if (!selected.typeId.equals("galvanometer"))
      return null;
    LinearLayout panel = new LinearLayout(context);
    panel.setOrientation(LinearLayout.VERTICAL);
    TextView hint = new TextView(context);
    hint.setText("I = ЕРС / (Rкотушки + Rприладу). Без зворотного впливу на магнітне поле.");
    hint.setTextSize(14);
    panel.addView(hint);
    for (SceneObject pickup : session.scene().objects)
      if (pickup.typeId.equals("pickup")) {
        Button connect = new Button(context);
        connect.setText("Підключити котушку " + pickup.id);
        connect.setEnabled(!selected.locked && !pickup.locked);
        connect.setOnClickListener(v -> {
          session.apply(scene -> {
            List<Scene.Connection> links = new ArrayList<>();
            for (Scene.Connection c : scene.connections)
              if (!c.toId.equals(selected.id))
                links.add(c);
            links.add(new Scene.Connection(
                "signal-" + UUID.randomUUID(), pickup.id, "signal", selected.id, "signal"));
            return new Scene(scene.objects, links, scene.state);
          });
          changed.run();
        });
        panel.addView(connect);
      }
    return panel;
  }
  private static final class Renderer implements LabRenderer {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final double[] b = new double[3];
    final float[] gridX = new float[240], gridY = new float[240], bx = new float[240],
                  by = new float[240];
    final float[] fieldLines = new float[16 * 2 * 180 * 4];
    int lineSize;
    final Map<String, String> labels = new LinkedHashMap<>();
    Scene labelScene, sourceScene;
    MagneticField field;
    float oldScale;
    double oldLeft, oldTop;
    int oldWidth, oldHeight;
    boolean vectors, lines = true;
    void refresh(Scene scene, Projection p, int width, int height) {
      boolean sameObjects = labelScene != null && labelScene.objects.size() == scene.objects.size();
      if (sameObjects)
        for (int i = 0; i < scene.objects.size(); i++)
          if (labelScene.objects.get(i) != scene.objects.get(i)) {
            sameObjects = false;
            break;
          }
      if (!sameObjects) {
        labels.clear();
        for (SceneObject o : scene.objects) {
          String label = MagnetismLab.specification(o.typeId).labelUk;
          if (o.properties.containsKey("current"))
            label += String.format(Locale.ROOT, " · I=%.2g А", o.number("current"));
          labels.put(o.id, label);
        }
        labelScene = scene;
      }
      double left = p.worldX(0), top = p.worldY(0);
      boolean same = MagneticField.sameSources(sourceScene, scene);
      if (same && oldScale == p.pixelsPerMetre() && oldLeft == left && oldTop == top
          && oldWidth == width && oldHeight == height)
        return;
      if (!same || field == null)
        field = new MagneticField(scene);
      sourceScene = scene;
      oldScale = p.pixelsPerMetre();
      oldLeft = left;
      oldTop = top;
      oldWidth = width;
      oldHeight = height;
      for (int row = 0; row < 12; row++)
        for (int col = 0; col < 20; col++) {
          int index = row * 20 + col;
          gridX[index] = (col + .5f) * width / 20;
          gridY[index] = (row + .5f) * height / 12;
          field.sample(p.worldX(gridX[index]), p.worldY(gridY[index]), null, b);
          bx[index] = (float) b[0];
          by[index] = (float) b[1];
        }
      lineSize = 0;
      if (lines) {
        SceneObject source = null;
        for (SceneObject object : scene.objects)
          if (MagneticField.isSource(object)) { source = object; break; }
        for (int seed = 0; seed < 16 && source != null; seed++) for (int sign : new int[] {-1, 1}) {
          double seedAngle = 2 * Math.PI * seed / 16;
          double seedRadius = Math.max(.01, p.dp(20) / p.pixelsPerMetre());
          double startX = source.x + seedRadius * Math.cos(seedAngle), startY = source.y + seedRadius * Math.sin(seedAngle);
          double x = startX, y = startY, delta = sign * p.dp(5) / p.pixelsPerMetre();
          for (int step = 0; step < 180; step++) {
            field.sample(x, y, null, b);
            double magnitude = Math.hypot(b[0], b[1]);
            if (magnitude < 1e-15)
              break;
            double midX = x + delta*.5 * b[0] / magnitude, midY = y + delta*.5 * b[1] / magnitude;
            field.sample(midX, midY, null, b);
            magnitude = Math.hypot(b[0], b[1]);
            if (magnitude < 1e-15)
              break;
            double nextX = x + delta * b[0] / magnitude, nextY = y + delta * b[1] / magnitude;
            fieldLines[lineSize++] = p.x(x);
            fieldLines[lineSize++] = p.y(y);
            fieldLines[lineSize++] = p.x(nextX);
            fieldLines[lineSize++] = p.y(nextY);
            x = nextX;
            y = nextY;
            if (p.x(x) < -p.dp(10) || p.x(x) > width+p.dp(10) || p.y(y) < -p.dp(10) || p.y(y) > height+p.dp(10)
                || (step > 12 && Math.hypot(x-startX, y-startY) < Math.abs(delta))) break;
          }
        }
      }
    }
    public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
      refresh(scene, p, c.getWidth(), c.getHeight());
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(p.dp(1));
      paint.setColor(0x885a7eb5);
      if (lines)
        for (int i = 0; i < lineSize; i += 4)
          c.drawLine(fieldLines[i], fieldLines[i + 1], fieldLines[i + 2], fieldLines[i + 3], paint);
      if (vectors)
        for (int i = 0; i < gridX.length; i++) {
          double magnitude = Math.hypot(bx[i], by[i]);
          if (magnitude < 1e-15)
            continue;
          arrow(c, gridX[i], gridY[i], (float) (bx[i] / magnitude * p.dp(15)),
              (float) (by[i] / magnitude * p.dp(15)), p);
        }
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        String type = o.typeId;
        paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 2));
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.toDegrees(o.angle));
        if (type.equals("magnet")) {
          boolean reverse = (Boolean) o.properties.get("reversed");
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(reverse ? 0xffbb7b70 : 0xff5a7eb5);
          c.drawRect(-p.dp(42), -p.dp(15), 0, p.dp(15), paint);
          paint.setColor(reverse ? 0xff5a7eb5 : 0xffbb7b70);
          c.drawRect(0, -p.dp(15), p.dp(42), p.dp(15), paint);
          paint.setColor(Color.WHITE);
          paint.setTextSize(p.dp(16));
          c.drawText(reverse ? "N" : "S", -p.dp(28), p.dp(6), paint);
          c.drawText(reverse ? "S" : "N", p.dp(16), p.dp(6), paint);
        } else if (type.equals("wire")) {
          c.drawCircle(0, 0, p.dp(15), paint);
          if (o.number("current") >= 0) {
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(0, 0, p.dp(5), paint);
          } else {
            c.drawLine(-p.dp(8), -p.dp(8), p.dp(8), p.dp(8), paint);
            c.drawLine(-p.dp(8), p.dp(8), p.dp(8), -p.dp(8), paint);
          }
        } else if (type.equals("loop") || type.equals("solenoid") || type.equals("pickup")) {
          paint.setColor(0xffae9153);
          float radius = (float) o.number("radius") * p.pixelsPerMetre();
          int turns = type.equals("solenoid") ? 8 : 1;
          float length =
              type.equals("solenoid") ? (float) o.number("length") * p.pixelsPerMetre() : 0;
          for (int k = 0; k < turns; k++) {
            float xx = turns == 1 ? 0 : -length / 2 + length * k / (turns - 1);
            c.drawOval(xx - p.dp(8), -radius, xx + p.dp(8), radius, paint);
          }
          c.drawLine(-length / 2 - p.dp(20), 0, -length / 2 - p.dp(8), 0, paint);
          c.drawLine(length / 2 + p.dp(8), 0, length / 2 + p.dp(20), 0, paint);
        } else if (type.equals("compass")) {
          c.rotate((float) -Math.toDegrees(o.angle));
          c.drawCircle(0, 0, p.dp(23), paint);
          field.sample(o.x, o.y, o.id, b);
          if (Math.hypot(b[0], b[1]) > 1e-15) {
            c.rotate((float) Math.toDegrees(Math.atan2(b[1], b[0])));
            path.reset();
            path.moveTo(p.dp(20), 0);
            path.lineTo(-p.dp(5), -p.dp(6));
            path.lineTo(-p.dp(5), p.dp(6));
            path.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffbb7b70);
            c.drawPath(path, paint);
            path.reset();
            path.moveTo(-p.dp(20), 0);
            path.lineTo(p.dp(5), -p.dp(6));
            path.lineTo(p.dp(5), p.dp(6));
            path.close();
            paint.setColor(0xff5a7eb5);
            c.drawPath(path, paint);
          } else {
            c.drawLine(-p.dp(12), 0, p.dp(12), 0, paint);
          }
        } else if (type.equals("galvanometer")) {
          c.drawArc(-p.dp(26), -p.dp(26), p.dp(26), p.dp(26), 190, 160, false, paint);
          double current = scene.state.containsKey(o.id + ".circuitCurrent") ? scene.state.get(o.id + ".circuitCurrent") : 0;
          for (Scene.Connection link : scene.connections)
            if (link.toId.equals(o.id)) {
              Double emf = scene.state.get(link.fromId + ".emf");
              if (emf != null)
                current =
                    emf / (scene.object(link.fromId).number("resistance") + o.number("resistance"));
            }
          double angle = -Math.PI / 2 + Math.atan(current * 1000);
          c.drawLine(0, p.dp(12), (float) Math.cos(angle) * p.dp(24),
              (float) Math.sin(angle) * p.dp(24), paint);
          paint.setTextSize(p.dp(14));
          c.drawText("G", -p.dp(5), p.dp(30), paint);
        } else {
          c.drawRoundRect(-p.dp(16), -p.dp(13), p.dp(16), p.dp(13), p.dp(5), p.dp(5), paint);
          paint.setTextSize(p.dp(15));
          c.drawText("B", -p.dp(5), p.dp(6), paint);
        }
        c.restore();
        if (o.id.equals(selected)) {
          paint.setStyle(Paint.Style.STROKE);
          paint.setColor(0xff5a7eb5);
          c.drawCircle(x, y, p.dp(31), paint);
        }
        if (values) {
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(0xff272b39);
          paint.setTextSize(p.dp(14));
          c.drawText(labels.get(o.id), x + p.dp(10), y - p.dp(40), paint);
        }
      }
      paint.setColor(0xff777d8f);
      paint.setStyle(Paint.Style.FILL);
      paint.setTextSize(p.dp(12));
      c.drawText(
          "B: напрям, нормована довжина · вимірювання у Тл · N/S, ⊙/⊗", p.dp(12), p.dp(72), paint);
    }
    void arrow(Canvas c, float x, float y, float dx, float dy, Projection p) {
      float ex = x + dx, ey = y + dy;
      double a = Math.atan2(dy, dx);
      c.drawLine(x, y, ex, ey, paint);
      c.drawLine(ex, ey, ex - p.dp(5) * (float) Math.cos(a - .5),
          ey - p.dp(5) * (float) Math.sin(a - .5), paint);
      c.drawLine(ex, ey, ex - p.dp(5) * (float) Math.cos(a + .5),
          ey - p.dp(5) * (float) Math.sin(a + .5), paint);
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        double dx = p.worldX(x) - o.x, dy = p.worldY(y) - o.y,
               n = dx * Math.cos(o.angle) + dy * Math.sin(o.angle),
               t = -dx * Math.sin(o.angle) + dy * Math.cos(o.angle);
        if (o.properties.containsKey("radius")) {
          double width = o.typeId.equals("solenoid") ? o.number("length") / 2 : .1;
          if (Math.abs(n) < width + .1 && Math.abs(t) < o.number("radius") + .1)
            return o.id;
        } else if (Math.hypot(x - p.x(o.x), y - p.y(o.y))
            < p.dp(o.typeId.equals("magnet") ? 45 : 28))
          return o.id;
      }
      return null;
    }
  }
}
