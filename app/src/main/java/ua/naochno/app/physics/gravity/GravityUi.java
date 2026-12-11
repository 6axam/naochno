package ua.naochno.app.physics.gravity;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.TextView;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
public final class GravityUi implements LabUi {
  private final Renderer renderer = new Renderer();
  private final List<LabTool> tools = Collections.singletonList(new VelocityTool());
  public LabRenderer renderer() {
    return renderer;
  }
  public List<LabTool> tools() {
    return tools;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("trail", "Траєкторії", true),
        new DisplayOption("vectors", "Вектори v та g", true),
        new DisplayOption("com", "Центр мас", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("trail"))
      renderer.trails = enabled;
    if (id.equals("vectors"))
      renderer.vectors = enabled;
    if (id.equals("com"))
      renderer.com = enabled;
  }
  public List<PlotSpec> plots() {
    return Arrays.asList(
        new PlotSpec("radius", "Відстань до найближчого тіла", "t, с", "r, м", "м"),
        new PlotSpec("speed", "Швидкість", "t, с", "v, м/с", "м/с"),
        new PlotSpec("energy", "Енергія системи", "t, с", "E, Дж", "Дж"));
  }
  public double plotXValue(LabSession session, String plotId, String objectId, double timeSeconds) {
    Double time = session.scene().state.get("time");
    return time == null ? 0 : time;
  }
  public double plotValue(LabSession session, String id, String objectId) {
    if (objectId == null)
      return Double.NaN;
    SceneObject o = session.scene().object(objectId);
    if (!GravityLab.isBody(o))
      return Double.NaN;
    for (Measurement m : session.measurements(objectId))
      if ((id.equals("radius") && m.label.equals("Відстань до найближчого"))
          || (id.equals("speed") && m.label.equals("Швидкість"))
          || (id.equals("energy") && m.label.equals("Повна енергія системи")))
        return m.value;
    return Double.NaN;
  }
  public View inspectorSection(
      Context context, LabSession session, SceneObject o, Runnable changed) {
    TextView t = new TextView(context);
    t.setText("F = Gm₁m₂/r²\nРадіуси дисків на екрані умовні.\n1 с екрана = "
        + String.format(Locale.ROOT, "%.0f", GravityLab.timeScale(session.scene()))
        + " с фізики.\nВектор v: 10⁸ м стрілки = 1000 м/с.");
    t.setTextSize(14);
    t.setTextColor(0xff777d8f);
    return t;
  }
  private final class VelocityTool implements LabTool {
    private String target;
    private double sx, sy;
    public String id() {
      return "orbital-v";
    }
    public String label() {
      return "Швидкість";
    }
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        target = in.handleId;
        if (target == null) {
          double best = 1e8;
          for (SceneObject o : session.scene().objects)
            if (GravityLab.isBody(o) && Math.hypot(o.x - in.x, o.y - in.y) < best) {
              best = Math.hypot(o.x - in.x, o.y - in.y);
              target = o.id;
            }
        }
        if (target == null || session.scene().object(target).locked)
          return false;
        SceneObject o = session.scene().object(target);
        sx = o.x;
        sy = o.y;
        renderer.preview = true;
        renderer.sx = sx;
        renderer.sy = sy;
        renderer.ex = in.x;
        renderer.ey = in.y;
        return true;
      }
      if (target == null)
        return false;
      renderer.ex = in.x;
      renderer.ey = in.y;
      if (in.action == Input.Action.UP) {
        String id = target;
        double vx = Math.max(-1e8, Math.min(1e8, (in.x - sx) * 1e-5)),
               vy = Math.max(-1e8, Math.min(1e8, (in.y - sy) * 1e-5));
        session.apply(scene -> {
          SceneObject o = scene.object(id);
          if (o.locked)
            return scene;
          return scene.replace(o.property("vx", vx).property("vy", vy));
        });
        cancel();
      }
      return true;
    }
    public void cancel() {
      target = null;
      renderer.preview = false;
    }
  }
  public static final class Renderer implements LabRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean trails = true, vectors = true, com = true, preview;
    double sx, sy, ex, ey;
    private final double[][] tx = new double[24][512], ty = new double[24][512];
    private final int[] count = new int[24];
    private final String[] ids = new String[24];
    private double lastTime = -1;
    private void text(Canvas c, Projection p, String text, float x, float y, int color) {
      paint.setStyle(Paint.Style.FILL);
      paint.setTextSize(p.dp(14));
      paint.setColor(color);
      c.drawText(text, x, y, paint);
    }
    private void arrow(
        Canvas c, Projection p, float x, float y, float dx, float dy, int color, String label) {
      paint.setColor(color);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(p.dp(2));
      float ex = x + dx, ey = y + dy;
      c.drawLine(x, y, ex, ey, paint);
      double a = Math.atan2(dy, dx);
      c.drawLine(ex, ey, ex - (float) Math.cos(a - .45) * p.dp(8),
          ey - (float) Math.sin(a - .45) * p.dp(8), paint);
      c.drawLine(ex, ey, ex - (float) Math.cos(a + .45) * p.dp(8),
          ey - (float) Math.sin(a + .45) * p.dp(8), paint);
      text(c, p, label, ex + p.dp(4), ey, color);
    }
    public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
      Double tv = scene.state.get("time");
      double time = tv == null ? 0 : tv;
      if (time < lastTime)
        Arrays.fill(count, 0);
      int bodyIndex = 0;
      double mx = 0, my = 0, total = 0;
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        if (!GravityLab.isBody(o)) {
          paint.setStyle(Paint.Style.STROKE);
          paint.setStrokeWidth(p.dp(2));
          paint.setColor(0xff777d8f);
          c.drawCircle(x, y, p.dp(14), paint);
          c.drawLine(x, y, x, y - p.dp(10), paint);
          c.drawLine(x, y, x + p.dp(7), y, paint);
          if (values)
            text(c, p, "Масштаб часу", x + p.dp(20), y, 0xff777d8f);
          continue;
        }
        int index = bodyIndex++;
        if (index >= 24)
          continue;
        if (!o.id.equals(ids[index])) {
          ids[index] = o.id;
          count[index] = 0;
        }
        if (time != lastTime) {
          int n = count[index] % 512;
          tx[index][n] = o.x;
          ty[index][n] = o.y;
          count[index]++;
        }
        if (trails) {
          int n = Math.min(512, count[index]);
          paint.setStyle(Paint.Style.STROKE);
          paint.setStrokeWidth(p.dp(1));
          paint.setColor(0xffb2bfd2);
          for (int j = 1; j < n; j++) {
            int a = (count[index] - n + j - 1) % 512, b = (count[index] - n + j) % 512;
            c.drawLine(
                p.x(tx[index][a]), p.y(ty[index][a]), p.x(tx[index][b]), p.y(ty[index][b]), paint);
          }
        }
        float radius = p.dp(o.typeId.equals("star") ? 20 : o.typeId.equals("planet") ? 14 : 9);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(o.typeId.equals("star") ? 0xffead39a
                : o.typeId.equals("planet")    ? 0xff8dacd4
                                               : 0xffc4c8d0);
        c.drawCircle(x, y, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff777d8f);
        paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 1));
        c.drawCircle(x, y, radius + p.dp(3), paint);
        if (o.typeId.equals("planet")) {
          c.drawOval(x - radius * .7f, y - radius * .3f, x + radius * .4f, y + radius * .5f, paint);
        }
        if (o.typeId.equals("star")) {
          for (int ray = 0; ray < 8; ray++) {
            double a = ray * Math.PI / 4;
            c.drawLine(x + (float) Math.cos(a) * radius * 1.3f,
                y + (float) Math.sin(a) * radius * 1.3f, x + (float) Math.cos(a) * radius * 1.6f,
                y + (float) Math.sin(a) * radius * 1.6f, paint);
          }
        }
        if (values)
          text(c, p, GravityLab.spec(o.typeId).labelUk, x + radius + p.dp(5), y - radius,
              0xff272b39);
        if (vectors) {
          float vx = (float) (o.number("vx") * 1e5 * p.pixelsPerMetre()),
                vy = (float) (o.number("vy") * 1e5 * p.pixelsPerMetre());
          double vlen = Math.hypot(vx, vy);
          if (vlen > p.dp(100)) {
            vx *= p.dp(100) / vlen;
            vy *= p.dp(100) / vlen;
          }
          if (vlen > 1e-5)
            arrow(c, p, x, y, vx, vy, 0xff5a7eb5, "v");
          double gx = 0, gy = 0;
          for (int j = 0; j < scene.objects.size(); j++) {
            SceneObject other = scene.objects.get(j);
            if (!GravityLab.isBody(other) || other.id.equals(o.id))
              continue;
            double dx = other.x - o.x, dy = other.y - o.y, r = Math.hypot(dx, dy);
            if (r > 0) {
              double f = NBodySolver.G * other.number("mass") / (r * r * r);
              gx += dx * f;
              gy += dy * f;
            }
          }
          double g = Math.hypot(gx, gy);
          if (g > 0)
            arrow(c, p, x, y, (float) (gx / g * p.dp(35)), (float) (gy / g * p.dp(35)), 0xffae9153,
                "g");
        }
        total += o.number("mass");
        mx += o.number("mass") * o.x;
        my += o.number("mass") * o.y;
      }
      lastTime = time;
      if (com && total > 0) {
        float x = p.x(mx / total), y = p.y(my / total);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(p.dp(2));
        paint.setColor(0xff272b39);
        c.drawCircle(x, y, p.dp(5), paint);
        c.drawLine(x - p.dp(10), y, x + p.dp(10), y, paint);
        c.drawLine(x, y - p.dp(10), x, y + p.dp(10), paint);
        text(c, p, "ЦМ", x + p.dp(12), y + p.dp(16), 0xff272b39);
      }
      if (preview)
        arrow(c, p, p.x(sx), p.y(sy), p.x(ex) - p.x(sx), p.y(ey) - p.y(sy), 0xff5a7eb5, "v");
      if (scene.state.containsKey("stopped"))
        text(c, p, "Модель зупинено: зіткнення або завеликий крок. Зменшіть масштаб часу.",
            p.dp(16), p.dp(85), 0xffae9153);
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        if (Math.hypot(p.x(o.x) - x, p.y(o.y) - y) < p.dp(26))
          return o.id;
      }
      return null;
    }
    public Handle hitHandle(Scene scene, Projection p, float x, float y) {
      if (!vectors)
        return null;
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        if (GravityLab.isBody(o) && !o.locked && Math.hypot(o.number("vx"), o.number("vy")) > 0) {
          float vx = (float) (o.number("vx") * 1e5 * p.pixelsPerMetre()),
                vy = (float) (o.number("vy") * 1e5 * p.pixelsPerMetre());
          double len = Math.hypot(vx, vy);
          if (len > p.dp(100)) {
            vx *= p.dp(100) / len;
            vy *= p.dp(100) / len;
          }
          if (Math.hypot(p.x(o.x) + vx - x, p.y(o.y) + vy - y) < p.dp(18))
            return new Handle("orbital-v", o.id);
        }
      }
      return null;
    }
  }
}
