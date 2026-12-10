package ua.naochno.app.physics.electrostatics;

import android.graphics.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;

public final class ElectrostaticsUi implements LabUi {
  private final Renderer renderer = new Renderer();
  public LabRenderer renderer() {
    return renderer;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("field", "Вектори E", true),
        new DisplayOption("potential", "Карта потенціалу", false),
        new DisplayOption("force", "Сила на вибраному заряді", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("field"))
      renderer.vectors = enabled;
    if (id.equals("potential"))
      renderer.potential = enabled;
    if (id.equals("force"))
      renderer.force = enabled;
  }
  public List<PlotSpec> plots() {
    return Collections.singletonList(
        new PlotSpec("field", "Поле в точці об’єкта", "t, с", "|E|, Н/Кл", "Н/Кл"));
  }
  public double plotValue(LabSession session, String plotId, String objectId) {
    if (objectId == null || session.scene().objects.isEmpty())
      return 0;
    SceneObject o = session.scene().object(objectId);
    double[] field = new double[3];
    ElectrostaticSolver.field(session.scene(), o.x, o.y, o.id, field);
    return Math.hypot(field[0], field[1]);
  }
  private static final class Renderer implements LabRenderer {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final double[] field = new double[3];
    final double[] ex = new double[280], ey = new double[280], potentialValues = new double[280];
    final float[] px = new float[280], py = new float[280];
    final Map<String, String> labels = new LinkedHashMap<>();
    Scene cached;
    float oldScale;
    double oldX, oldY, maxV;
    int oldWidth, oldHeight;
    String legend = "";
    boolean vectors = true, potential, force = true;
    void refresh(Scene scene, Projection p, int width, int height) {
      double left = p.worldX(0), top = p.worldY(0);
      if (cached == scene && oldScale == p.pixelsPerMetre() && oldX == left && oldY == top
          && oldWidth == width && oldHeight == height)
        return;
      cached = scene;
      oldScale = p.pixelsPerMetre();
      oldX = left;
      oldY = top;
      oldWidth = width;
      oldHeight = height;
      maxV = 0;
      for (int row = 0; row < 14; row++)
        for (int col = 0; col < 20; col++) {
          int i = row * 20 + col;
          px[i] = (col + .5f) * width / 20;
          py[i] = (row + .5f) * height / 14;
          ElectrostaticSolver.field(scene, p.worldX(px[i]), p.worldY(py[i]), null, field);
          ex[i] = field[0];
          ey[i] = field[1];
          potentialValues[i] = field[2];
          maxV = Math.max(maxV, Math.abs(field[2]));
        }
      legend =
          String.format(Locale.ROOT, "E: напрям, нормована довжина · V: −%.2g…+%.2g В", maxV, maxV);
      labels.clear();
      for (SceneObject o : scene.objects)
        labels.put(o.id,
            ElectrostaticsLab.charge(o)
                ? String.format(Locale.ROOT, "q = %.3g нКл", o.number("charge") * 1e9)
                : ElectrostaticsLab.specification(o.typeId).labelUk);
    }
    public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
      refresh(scene, p, c.getWidth(), c.getHeight());
      paint.setStrokeWidth(p.dp(1.2f));
      for (int i = 0; i < px.length; i++) {
        if (potential) {
          double normalized = maxV == 0 ? 0 : potentialValues[i] / maxV;
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(Color.argb((int) (20 + 60 * Math.abs(normalized)),
              normalized >= 0 ? 190 : 90, 120, normalized < 0 ? 190 : 90));
          c.drawRect(px[i] - oldWidth / 40f, py[i] - oldHeight / 28f, px[i] + oldWidth / 40f,
              py[i] + oldHeight / 28f, paint);
        }
        if (vectors) {
          double magnitude = Math.hypot(ex[i], ey[i]);
          if (magnitude < 1e-10)
            continue;
          paint.setColor(0x995a7eb5);
          paint.setStyle(Paint.Style.STROKE);
          arrow(c, px[i], py[i], (float) (ex[i] / magnitude * p.dp(16)),
              (float) (ey[i] / magnitude * p.dp(16)), p);
        }
      }
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        String type = o.typeId;
        paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 2));
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        if (ElectrostaticsLab.charge(o)) {
          boolean positive = o.number("charge") >= 0;
          paint.setColor(positive ? 0xffbb7b70 : 0xff5a7eb5);
          paint.setStyle(Paint.Style.FILL);
          c.drawCircle(x, y, p.dp(18), paint);
          paint.setColor(Color.WHITE);
          paint.setStyle(Paint.Style.STROKE);
          c.drawLine(x - p.dp(8), y, x + p.dp(8), y, paint);
          if (positive)
            c.drawLine(x, y - p.dp(8), x, y + p.dp(8), paint);
          if (o.id.equals(selected)) {
            paint.setColor(0xff272b39);
            c.drawCircle(x, y, p.dp(23), paint);
            if (force) {
              ElectrostaticSolver.field(scene, o.x, o.y, o.id, field);
              double fx = o.number("charge") * field[0], fy = o.number("charge") * field[1],
                     length = Math.hypot(fx, fy);
              if (length > 0)
                arrow(
                    c, x, y, (float) (fx / length * p.dp(65)), (float) (fy / length * p.dp(65)), p);
            }
          }
        } else if (type.equals("plates")) {
          c.save();
          c.translate(x, y);
          c.rotate((float) Math.toDegrees(o.angle));
          float d = (float) o.number("separation") * p.pixelsPerMetre() / 2,
                h = (float) o.number("height") * p.pixelsPerMetre() / 2;
          paint.setStrokeWidth(p.dp(4));
          paint.setColor(0xffbb7b70);
          c.drawLine(-d, -h, -d, h, paint);
          paint.setColor(0xff5a7eb5);
          c.drawLine(d, -h, d, h, paint);
          paint.setStyle(Paint.Style.FILL);
          paint.setTextSize(p.dp(16));
          c.drawText(o.number("voltage") >= 0 ? "+" : "−", -d - p.dp(18), 0, paint);
          c.drawText(o.number("voltage") >= 0 ? "−" : "+", d + p.dp(8), 0, paint);
          c.restore();
        } else if (type.equals("ruler")) {
          c.save();
          c.translate(x, y);
          c.rotate((float) Math.toDegrees(o.angle));
          float length = (float) o.number("length") * p.pixelsPerMetre();
          c.drawLine(0, 0, length, 0, paint);
          for (int k = 0; k <= 10; k++)
            c.drawLine(length * k / 10, 0, length * k / 10, p.dp(k % 5 == 0 ? 10 : 5), paint);
          c.restore();
        } else if (type.equals("dielectric")) {
          c.drawRoundRect(
              x - p.dp(23), y - p.dp(16), x + p.dp(23), y + p.dp(16), p.dp(6), p.dp(6), paint);
          paint.setTextSize(p.dp(14));
          paint.setStyle(Paint.Style.FILL);
          c.drawText("εr", x - p.dp(10), y + p.dp(5), paint);
        } else {
          c.drawCircle(x, y, p.dp(11), paint);
          c.drawLine(x - p.dp(17), y, x + p.dp(17), y, paint);
          c.drawLine(x, y - p.dp(17), x, y + p.dp(17), paint);
        }
        if (values) {
          paint.setColor(0xff272b39);
          paint.setStyle(Paint.Style.FILL);
          paint.setTextSize(p.dp(14));
          c.drawText(labels.get(o.id), x + p.dp(12), y - p.dp(30), paint);
        }
      }
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(0xff777d8f);
      paint.setTextSize(p.dp(12));
      c.drawText(legend, p.dp(12), p.dp(72), paint);
    }
    void arrow(Canvas c, float x, float y, float dx, float dy, Projection p) {
      float endX = x + dx, endY = y + dy;
      double angle = Math.atan2(dy, dx);
      c.drawLine(x, y, endX, endY, paint);
      float length = p.dp(5);
      c.drawLine(endX, endY, endX - length * (float) Math.cos(angle - .5),
          endY - length * (float) Math.sin(angle - .5), paint);
      c.drawLine(endX, endY, endX - length * (float) Math.cos(angle + .5),
          endY - length * (float) Math.sin(angle + .5), paint);
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        if (o.typeId.equals("plates")) {
          double dx = p.worldX(x) - o.x, dy = p.worldY(y) - o.y,
                 n = dx * Math.cos(o.angle) + dy * Math.sin(o.angle),
                 t = -dx * Math.sin(o.angle) + dy * Math.cos(o.angle);
          if (Math.abs(n) < o.number("separation") / 2 + .1
              && Math.abs(t) < o.number("height") / 2 + .1)
            return o.id;
        } else if (Math.hypot(x - p.x(o.x), y - p.y(o.y)) < p.dp(27))
          return o.id;
      }
      return null;
    }
  }
}
