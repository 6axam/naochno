package ua.naochno.app.physics.mechanics;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.TextView;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;

public final class MechanicsUi implements LabUi {
  private final Renderer renderer = new Renderer();
  public void setExternallyConnectedSprings(Set<String> ids) {
    renderer.externalSprings = new HashSet<>(ids);
  }
  private final List<LabTool> tools =
      Arrays.asList(new VectorTool(false), new VectorTool(true), new ConnectTool());
  public LabRenderer renderer() {
    return renderer;
  }
  public List<LabTool> tools() {
    return tools;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("vectors", "Вектори v, mg, F", true),
        new DisplayOption("trails", "Траєкторії", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("vectors"))
      renderer.vectors = enabled;
    if (id.equals("trails"))
      renderer.trajectories = enabled;
  }
  public List<PlotSpec> plots() {
    return Arrays.asList(new PlotSpec("x", "Координата", "t, с", "x, м", "м"),
        new PlotSpec("y", "Вертикальна координата", "t, с", "y, м", "м"),
        new PlotSpec("speed", "Швидкість", "t, с", "v, м/с", "м/с"),
        new PlotSpec("energy", "Механічна енергія", "t, с", "E, Дж", "Дж"));
  }
  public double plotValue(LabSession session, String plotId, String objectId) {
    if (objectId == null)
      return Double.NaN;
    SceneObject o = session.scene().object(objectId);
    if (!MechanicsLab.isBody(o))
      return Double.NaN;
    double v = Math.hypot(o.number("vx"), o.number("vy"));
    if (plotId.equals("x"))
      return o.x;
    if (plotId.equals("y"))
      return o.y;
    if (plotId.equals("speed"))
      return v;
    double energy = .5 * o.number("mass") * v * v - o.number("mass") * o.number("g") * o.y;
    for (Scene.Connection link : session.scene().connections)
      if (link.toId.equals(o.id)) {
        SceneObject spring = session.scene().object(link.fromId);
        double extension = Math.hypot(o.x - spring.x, o.y - spring.y) - spring.number("rest");
        energy += .5 * spring.number("k") * extension * extension;
      }
    return energy;
  }
  public View inspectorSection(
      Context context, LabSession session, SceneObject selected, Runnable changed) {
    TextView text = new TextView(context);
    text.setText("F = ma · Fпруж = −k·Δℓ\nВектор швидкості: 1 м стрілки = 5 м/с. Вектор сили: 1 м "
        + "= 20 Н.\nДля з’єднання: пружина → тіло. Початок пружини закріплено до світу.");
    text.setTextSize(14);
    text.setTextColor(0xff777d8f);
    return text;
  }
  private static String hitBody(Scene scene, double x, double y) {
    for (int i = scene.objects.size() - 1; i >= 0; i--) {
      SceneObject o = scene.objects.get(i);
      if (MechanicsLab.isBody(o)
          && Math.hypot(o.x - x, o.y - y) < Math.max(.02, o.number("radius")))
        return o.id;
    }
    return null;
  }
  private final class VectorTool implements LabTool {
    private final boolean force;
    private String id;
    private double sx, sy;
    VectorTool(boolean force) {
      this.force = force;
    }
    public String id() {
      return force ? "force" : "velocity";
    }
    public String label() {
      return force ? "Сила" : "Швидкість";
    }
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        id = in.handleId != null ? in.handleId : hitBody(session.scene(), in.x, in.y);
        if (id == null || session.scene().object(id).locked)
          return false;
        SceneObject o = session.scene().object(id);
        sx = o.x;
        sy = o.y;
        renderer.preview = true;
        renderer.sx = sx;
        renderer.sy = sy;
        renderer.ex = in.x;
        renderer.ey = in.y;
        return true;
      }
      if (id == null)
        return false;
      renderer.ex = in.x;
      renderer.ey = in.y;
      if (in.action == Input.Action.UP) {
        double scale = force ? 20 : 5;
        double vx = Math.max(-100, Math.min(100, (in.x - sx) * scale)),
               vy = Math.max(-100, Math.min(100, (in.y - sy) * scale));
        String objectId = id;
        session.apply(scene -> {
          SceneObject o = scene.object(objectId);
          if (o.locked)
            return scene;
          return scene.replace(
              o.property(force ? "fx" : "vx", vx).property(force ? "fy" : "vy", vy));
        });
        cancel();
      }
      return true;
    }
    public void cancel() {
      id = null;
      renderer.preview = false;
    }
  }
  private final class ConnectTool implements LabTool {
    private String from;
    public String id() {
      return "connect-spring";
    }
    public String label() {
      return "З’єднати";
    }
    private String pendingBody;
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        pendingBody = null;
        for (SceneObject o : session.scene().objects)
          if (o.typeId.equals("spring") && Math.hypot(o.x - in.x, o.y - in.y) < .02) {
            from = o.id;
            renderer.connectionFrom = from;
            return true;
          }
        pendingBody = hitBody(session.scene(), in.x, in.y);
        return true;
      }
      if (in.action == Input.Action.UP && from != null && pendingBody != null) {
        String anchor = from, body = pendingBody;
        session.apply(scene -> {
          List<Scene.Connection> links = new ArrayList<>();
          for (Scene.Connection c : scene.connections)
            if (!c.toId.equals(body))
              links.add(c);
          links.add(
              new Scene.Connection(UUID.randomUUID().toString(), anchor, "anchor", body, "centre"));
          return new Scene(scene.objects, links, scene.state);
        });
        from = null;
        pendingBody = null;
        renderer.connectionFrom = null;
      }
      return true;
    }
    public void cancel() {
      from = null;
      renderer.connectionFrom = null;
    }
  }
  public static final class Renderer implements LabRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Rect visible = new Rect();
    boolean vectors = true, trajectories = true, preview;
    double sx, sy, ex, ey;
    String connectionFrom;
    Set<String> externalSprings = Collections.emptySet();
    private final double[][] trailX = new double[64][256], trailY = new double[64][256];
    private final int[] trailN = new int[64];
    private final String[] trailId = new String[64];
    private double lastTime = -1;
    private void line(Canvas c, float x, float y, float ex, float ey, int color, float width) {
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(width);
      paint.setColor(color);
      c.drawLine(x, y, ex, ey, paint);
    }
    private void arrow(
        Canvas c, Projection p, double x, double y, double dx, double dy, int color, String label) {
      float ax = p.x(x), ay = p.y(y), bx = p.x(x + dx), by = p.y(y + dy);
      line(c, ax, ay, bx, by, color, p.dp(2));
      double a = Math.atan2(by - ay, bx - ax);
      line(c, bx, by, bx - (float) Math.cos(a - .45) * p.dp(9),
          by - (float) Math.sin(a - .45) * p.dp(9), color, p.dp(2));
      line(c, bx, by, bx - (float) Math.cos(a + .45) * p.dp(9),
          by - (float) Math.sin(a + .45) * p.dp(9), color, p.dp(2));
      paint.setStyle(Paint.Style.FILL);
      paint.setTextSize(p.dp(14));
      c.drawText(label, bx + p.dp(4), by - p.dp(4), paint);
    }
    public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
      c.getClipBounds(visible);
      Double tv = scene.state.get("time");
      double t = tv == null ? 0 : tv;
      if (t < lastTime)
        Arrays.fill(trailN, 0);
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        boolean body = MechanicsLab.isBody(o);
        if (body && i < 64 && t != lastTime) {
          if (!o.id.equals(trailId[i])) {
            trailId[i] = o.id;
            trailN[i] = 0;
          }
          int index = trailN[i] % 256;
          trailX[i][index] = o.x;
          trailY[i][index] = o.y;
          trailN[i]++;
        }
        if (body && trajectories && i < 64) {
          paint.setColor(0xffb2bfd2);
          paint.setStrokeWidth(p.dp(1));
          int count = Math.min(256, trailN[i]);
          for (int j = 1; j < count; j++) {
            int a = (trailN[i] - count + j - 1) % 256, b = (trailN[i] - count + j) % 256;
            c.drawLine(
                p.x(trailX[i][a]), p.y(trailY[i][a]), p.x(trailX[i][b]), p.y(trailY[i][b]), paint);
          }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(o.id.equals(selected) ? 0xffc7d9f0 : 0xffe8f0fb);
        if (body) {
          float r = (float) o.number("radius") * p.pixelsPerMetre();
          if (o.typeId.equals("disc"))
            c.drawCircle(x, y, r, paint);
          else if (o.typeId.equals("weight")) {
            c.drawRoundRect(x - r, y - r, x + r, y + r, p.dp(5), p.dp(5), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xff5a7eb5);
            c.drawCircle(x, y - r - p.dp(4), p.dp(4), paint);
          } else if (o.typeId.equals("block"))
            c.drawRoundRect(x - r, y - r, x + r, y + r, p.dp(3), p.dp(3), paint);
          else
            c.drawRoundRect(x - r, y - r * .8f, x + r, y + r * .8f, p.dp(3), p.dp(3), paint);
          paint.setStyle(Paint.Style.STROKE);
          paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff777d8f);
          paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 1.5f));
          c.drawCircle(x, y, r, paint);
          if (vectors) {
            if (Math.hypot(o.number("vx"), o.number("vy")) > 1e-9)
              arrow(c, p, o.x, o.y, o.number("vx") * .2, o.number("vy") * .2, 0xff5a7eb5, "v");
            if (o.number("g") > 0)
              arrow(c, p, o.x, o.y, 0, o.number("mass") * o.number("g") * .05, 0xff777d8f, "mg");
            if (o.number("fx") != 0 || o.number("fy") != 0)
              arrow(c, p, o.x, o.y, o.number("fx") * .05, o.number("fy") * .05, 0xffae9153, "F");
          }
        } else if (o.typeId.equals("spring")) {
          paint.setColor(0xff5a7eb5);
          paint.setStyle(Paint.Style.STROKE);
          paint.setStrokeWidth(p.dp(2));
          c.drawCircle(x, y, p.dp(8), paint);
          boolean connected = externalSprings.contains(o.id);
          for (int linkIndex = 0; linkIndex < scene.connections.size(); linkIndex++) {
            Scene.Connection link = scene.connections.get(linkIndex);
            if (link.fromId.equals(o.id)) {
              connected = true;
              SceneObject b = scene.object(link.toId);
              float bx = p.x(b.x), by = p.y(b.y);
              paint.setColor(selectedLink(selected, link.id) ? 0xff272b39 : 0xff5a7eb5);
              paint.setStrokeWidth(p.dp(selectedLink(selected, link.id) ? 4 : 2));
              SpringGlyph.draw(c, paint, x, y, bx, by, p.dp(7));
            }
          }
          if (!connected) {
            float endY = freeSpringEnd(y, o, p);
            SpringGlyph.draw(c, paint, x, y, x, endY, p.dp(7));
          }
          if (o.id.equals(connectionFrom))
            c.drawCircle(x, y, p.dp(16), paint);
        } else {
          float endX = p.x(o.x + o.number("length") * Math.cos(o.angle)),
                endY = p.y(o.y + o.number("length") * Math.sin(o.angle));
          line(c, x, y, endX, endY, 0xff777d8f, p.dp(5));
          float dx=endX-x, dy=endY-y, distance=(float)Math.hypot(dx,dy);
          if (distance > 0) {
            float ux=dx/distance, uy=dy/distance, nx=-uy, ny=ux;
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(p.dp(1.3f)); paint.setColor(0xff777d8f);
            for (float offset=p.dp(4); offset<distance; offset+=p.dp(10)) {
              float sx=x+ux*offset, sy=y+uy*offset;
              c.drawLine(sx, sy, sx+(nx-ux*.5f)*p.dp(7), sy+(ny-uy*.5f)*p.dp(7), paint);
            }
          }
        }
        if (values) {
          paint.setStyle(Paint.Style.FILL);
          paint.setTextSize(p.dp(14));
          paint.setColor(0xff272b39);
          c.drawText(MechanicsLab.spec(o.typeId).labelUk, x + p.dp(8), y - p.dp(25), paint);
        }
      }
      lastTime = t;
      if (preview)
        arrow(c, p, sx, sy, ex - sx, ey - sy, 0xffae9153, "→");
    }
    private static boolean selectedLink(String selected, String id) {
      return selected != null && selected.length() == 12 + id.length()
          && selected.startsWith("@connection:") && selected.regionMatches(12, id, 0, id.length());
    }
    private float freeSpringEnd(float y, SceneObject object, Projection p) {
      float length = Math.max(p.dp(40), Math.min(p.dp(80), (float) object.number("rest") * p.pixelsPerMetre()));
      return y + length > visible.bottom - p.dp(12) && y - length >= visible.top + p.dp(12)
          ? y - length : y + length;
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        double wx = p.worldX(x), wy = p.worldY(y);
        if (MechanicsLab.isBody(o)) {
          if (o.typeId.equals("block") && Math.abs(o.x - wx) <= Math.max(o.number("radius"), p.dp(24) / p.pixelsPerMetre())
              && Math.abs(o.y - wy) <= Math.max(o.number("radius"), p.dp(24) / p.pixelsPerMetre()))
            return o.id;
          if (!o.typeId.equals("block") && Math.hypot(o.x - wx, o.y - wy)
              < Math.max(o.number("radius"), p.dp(24) / p.pixelsPerMetre()))
            return o.id;
        } else if (o.typeId.equals("spring")) {
          float endY = freeSpringEnd(p.y(o.y), o, p);
          if (Math.hypot(o.x - wx, o.y - wy) < p.dp(24) / p.pixelsPerMetre()
              || (!externalSprings.contains(o.id) && LinkGeometry.springHit(x, y, p.x(o.x), p.y(o.y),
                  p.x(o.x), endY, p.dp(7), p.dp(12))))
            return o.id;
        } else {
          double dx = wx - o.x, dy = wy - o.y,
                 along = dx * Math.cos(o.angle) + dy * Math.sin(o.angle),
                 normal = -dx * Math.sin(o.angle) + dy * Math.cos(o.angle);
          if (along >= 0 && along <= o.number("length")
              && Math.abs(normal) < p.dp(24) / p.pixelsPerMetre())
            return o.id;
        }
      }
      return null;
    }
    public String hitConnection(Scene scene, Projection p, float x, float y) {
      for (int i = scene.connections.size() - 1; i >= 0; i--) {
        Scene.Connection c = scene.connections.get(i);
        SceneObject a = scene.object(c.fromId), b = scene.object(c.toId);
        if (LinkGeometry.springHit(x, y, p.x(a.x), p.y(a.y), p.x(b.x), p.y(b.y), p.dp(7), p.dp(24)))
          return c.id;
      }
      return null;
    }
    public Handle hitHandle(Scene scene, Projection p, float x, float y) {
      if (!vectors)
        return null;
      for (SceneObject o : scene.objects)
        if (MechanicsLab.isBody(o) && !o.locked && Math.hypot(o.number("vx"), o.number("vy")) > .1
            && Math.hypot(p.x(o.x + o.number("vx") * .2) - x, p.y(o.y + o.number("vy") * .2) - y)
                < p.dp(20))
          return new Handle("velocity", o.id);
      return null;
    }
  }
}
