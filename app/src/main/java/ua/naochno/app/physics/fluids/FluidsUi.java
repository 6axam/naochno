package ua.naochno.app.physics.fluids;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;

public final class FluidsUi implements LabUi {
  private final Renderer renderer = new Renderer();
  private final List<LabTool> tools = Collections.singletonList(new PipeTool());
  public LabRenderer renderer() {
    return renderer;
  }
  public List<LabTool> tools() {
    return tools;
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("scale", "Шкали глибини", true),
        new DisplayOption("forces", "Сили mg та FА", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("scale"))
      renderer.scale = enabled;
    if (id.equals("forces"))
      renderer.forces = enabled;
  }
  public List<PlotSpec> plots() {
    return Arrays.asList(new PlotSpec("pressure", "Тиск щупа", "t, с", "pнадл, Па", "Па"),
        new PlotSpec("buoyancy", "Сила Архімеда", "t, с", "FА, Н", "Н"));
  }
  public double plotValue(LabSession session, String plotId, String objectId) {
    if (objectId == null)
      return Double.NaN;
    SceneObject o = session.scene().object(objectId);
    if (plotId.equals("pressure") && !o.typeId.equals("probe"))
      return Double.NaN;
    if (plotId.equals("buoyancy") && !FluidsLab.isBody(o))
      return Double.NaN;
    for (Measurement m : session.measurements(objectId))
      if ((plotId.equals("pressure") && m.label.equals("Надлишковий тиск"))
          || (plotId.equals("buoyancy") && m.label.equals("Сила Архімеда")))
        return m.value;
    return Double.NaN;
  }
  public View inspectorSection(Context c, LabSession session, SceneObject o, Runnable changed) {
    LinearLayout panel = new LinearLayout(c);
    panel.setOrientation(LinearLayout.VERTICAL);
    TextView formula = new TextView(c);
    formula.setText("pнадл = ρgh · FА = ρgVзанур\nРух відпущеного тіла — умовна релаксація.");
    formula.setTextSize(14);
    formula.setTextColor(0xff777d8f);
    panel.addView(formula);
    if (FluidsLab.isTank(o)) {
      for (String liquid :
          Arrays.asList("Вода · 1000", "Олія (модель) · 900", "Гліцерин · 1261,3")) {
        TextView b = new TextView(c);
        b.setText(liquid + " кг/м³");
        b.setTextSize(14);
        b.setMinHeight((int) (48 * c.getResources().getDisplayMetrics().density));
        double rho = liquid.startsWith("Вода") ? 1000 : liquid.startsWith("Олія") ? 900 : 1261.3;
        b.setOnClickListener(v -> {
          try {
            session.apply(Commands.property(o.id, FluidsLab.spec(o.typeId).property("rho"), rho));
            changed.run();
          } catch (IllegalArgumentException ex) {
            Toast.makeText(c, ex.getMessage(), Toast.LENGTH_SHORT).show();
          }
        });
        panel.addView(b);
      }
    }
    return panel;
  }
  private final class PipeTool implements LabTool {
    private String first, pending;
    public String id() {
      return "pipe";
    }
    public String label() {
      return "З’єднати порти";
    }
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        pending = in.handleId;
        if (pending == null)
          for (SceneObject o : session.scene().objects)
            if (FluidsLab.isTank(o)
                && Math.hypot(o.x + o.number("width") / 2 - in.x, o.y + o.number("height") - in.y)
                    < renderer.portTolerance()) {
              pending = o.id;
              break;
            }
        if (pending == null) {
          String pipe = renderer.pipeAt(session.scene(), in.x, in.y);
          if (pipe != null) pending = PipeTopology.PIPE + pipe;
        }
        return true;
      }
      if (in.action == Input.Action.UP && pending != null) {
        if (first == null) {
          first = pending;
          renderer.first = first;
        } else if (!first.equals(pending)) {
          String a = first, b = pending;
          session.apply(scene -> PipeTopology.connect(scene, a, b, UUID.randomUUID().toString()));
          cancel();
        }
        pending = null;
      }
      return true;
    }
    public void cancel() {
      first = null;
      pending = null;
      renderer.first = null;
    }
  }
  public static final class Renderer implements LabRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path vessel = new Path();
    private final RectF rect = new RectF();
    boolean scale = true, forces = true;
    String first;
    private Projection projection;
    double portTolerance() { return projection == null ? .01 : projection.dp(20) / projection.pixelsPerMetre(); }
    String pipeAt(Scene scene, double x, double y) {
      return projection == null ? null : hitConnection(scene, projection, projection.x(x), projection.y(y));
    }
    private float[] port(SceneObject object, Projection p) {
      return new float[] {p.x(object.x + object.number("width") / 2), p.y(object.y + object.number("height"))};
    }
    private float[] nearest(float[][] route, float x, float y) {
      float best = Float.POSITIVE_INFINITY, bx = x, by = y;
      for (int i = 1; i < route.length; i++) {
        float[] a=route[i-1], b=route[i]; float dx=b[0]-a[0], dy=b[1]-a[1], d=dx*dx+dy*dy;
        float t=d == 0 ? 0 : Math.max(0, Math.min(1, ((x-a[0])*dx+(y-a[1])*dy)/d));
        float px=a[0]+dx*t, py=a[1]+dy*t, distance=(px-x)*(px-x)+(py-y)*(py-y);
        if (distance < best) { best=distance; bx=px; by=py; }
      }
      return new float[] {bx, by};
    }
    private float[][] route(Scene scene, Scene.Connection link, Projection p, int depth) {
      float[] a=port(scene.object(link.fromId),p), b=port(scene.object(link.toId),p);
      if (depth < 12 && link.fromPort.startsWith(PipeTopology.BRANCH)) {
        Scene.Connection parent=PipeTopology.find(scene, link.fromPort.substring(PipeTopology.BRANCH.length()));
        if (parent != null && parent != link) a=nearest(route(scene,parent,p,depth+1),b[0],b[1]);
      }
      if (depth < 12 && link.toPort.startsWith(PipeTopology.BRANCH)) {
        Scene.Connection parent=PipeTopology.find(scene, link.toPort.substring(PipeTopology.BRANCH.length()));
        if (parent != null && parent != link) b=nearest(route(scene,parent,p,depth+1),a[0],a[1]);
      }
      float bottom=Math.max(a[1],b[1])+p.dp(25);
      return new float[][] {a, {a[0],bottom}, {b[0],bottom}, b};
    }
    private void text(Canvas c, Projection p, String value, float x, float y, int color) {
      paint.setColor(color);
      paint.setStyle(Paint.Style.FILL);
      paint.setTextSize(p.dp(14));
      c.drawText(value, x, y, paint);
    }
    public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
      projection = p;
      for (int i = 0; i < scene.connections.size(); i++) {
        Scene.Connection link = scene.connections.get(i);
        SceneObject a = scene.object(link.fromId), b = scene.object(link.toId);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(p.dp(selectedLink(selected, link.id) ? 8 : 5));
        paint.setColor((Boolean) a.properties.get("open") && (Boolean) b.properties.get("open")
                ? 0xff5a7eb5
                : 0xff777d8f);
        float[][] points = route(scene, link, p, 0);
        vessel.reset();
        vessel.moveTo(points[0][0], points[0][1]);
        for (int point=1; point<points.length; point++) vessel.lineTo(points[point][0], points[point][1]);
        if (selectedLink(selected, link.id))
          paint.setColor(0xff272b39);
        c.drawPath(vessel, paint);
      }
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        if (FluidsLab.isTank(o)) {
          float right = p.x(o.x + o.number("width")), bottom = p.y(o.y + o.number("height")),
                level = p.y(FluidsLab.level(scene, o));
          paint.setColor(o.typeId.equals("oil") ? 0xfff2e4b8 : 0xffcfe0f5);
          paint.setStyle(Paint.Style.FILL);
          rect.set(x, level, right, bottom);
          c.drawRect(rect, paint);
          paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff777d8f);
          paint.setStyle(Paint.Style.STROKE);
          paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 2));
          vessel.reset();
          vessel.moveTo(x, y);
          vessel.lineTo(x, bottom);
          vessel.lineTo(right, bottom);
          vessel.lineTo(right, y);
          c.drawPath(vessel, paint);
          c.drawLine(x, level, right, level, paint);
          c.drawCircle((x + right) / 2, bottom, p.dp(o.id.equals(first) ? 10 : 6), paint);
          if (scale) {
            for (int tick = 0; tick <= 10; tick++) {
              float ty = bottom - (bottom - y) * tick / 10;
              c.drawLine(x, ty, x + p.dp(tick % 5 == 0 ? 14 : 7), ty, paint);
            }
            text(c, p, "h", x + p.dp(16), level + p.dp(18), 0xff272b39);
          }
          if (values)
            text(c, p, FluidsLab.spec(o.typeId).labelUk, x, y - p.dp(10), 0xff272b39);
        } else if (FluidsLab.isBody(o)) {
          float side = (float) Math.cbrt(o.number("volume")) * p.pixelsPerMetre(), half = side / 2;
          paint.setColor(o.typeId.equals("wood") ? 0xffd9bd91
                  : o.typeId.equals("metal")     ? 0xffb9bfca
                                                 : 0xffe8eaec);
          paint.setStyle(Paint.Style.FILL);
          c.drawRect(x - half, y - half, x + half, y + half, paint);
          paint.setStyle(Paint.Style.STROKE);
          paint.setColor(o.id.equals(selected) ? 0xff5a7eb5 : 0xff777d8f);
          paint.setStrokeWidth(p.dp(2));
          c.drawRect(x - half, y - half, x + half, y + half, paint);
          if (forces) {
            SceneObject tank = FluidsLab.containingTank(scene, o);
            double g = tank == null ? 9.81 : tank.number("g"), weight = o.number("mass") * g,
                   buoyant = 0;
            if (tank != null) {
              double level = FluidsLab.level(scene, tank),
                     immersed = Math.max(0,
                         Math.min(o.y + Math.cbrt(o.number("volume")) / 2,
                             tank.y + tank.number("height"))
                             - Math.max(o.y - Math.cbrt(o.number("volume")) / 2, level));
              buoyant = tank.number("rho") * g * o.number("volume")
                  * Math.min(1, immersed / Math.cbrt(o.number("volume")));
            }
            double maximum = Math.max(weight, buoyant);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(p.dp(2));
            if (weight > 1e-12) {
              float len = (float) (weight / maximum) * p.dp(40);
              paint.setColor(0xffae9153);
              c.drawLine(x, y, x, y + len, paint);
              c.drawLine(x, y + len, x - p.dp(5), y + len - p.dp(7), paint);
              text(c, p, "mg", x - p.dp(25), y + len + p.dp(8), 0xffae9153);
            }
            if (buoyant > 1e-12) {
              float len = (float) (buoyant / maximum) * p.dp(40);
              paint.setColor(0xff5a7eb5);
              paint.setStyle(Paint.Style.STROKE);
              c.drawLine(x + p.dp(10), y, x + p.dp(10), y - len, paint);
              c.drawLine(x + p.dp(10), y - len, x + p.dp(5), y - len + p.dp(7), paint);
              text(c, p, "FА", x + p.dp(15), y - len, 0xff5a7eb5);
            }
          }
        } else if (o.typeId.equals("probe")) {
          paint.setColor(0xff777d8f);
          paint.setStyle(Paint.Style.STROKE);
          paint.setStrokeWidth(p.dp(2));
          c.drawLine(x, y - p.dp(50), x, y, paint);
          c.drawCircle(x, y - p.dp(62), p.dp(14), paint);
          c.drawLine(x, y - p.dp(62), x + p.dp(8), y - p.dp(70), paint);
          paint.setStyle(Paint.Style.FILL);
          c.drawCircle(x, y, p.dp(4), paint);
          if (values)
            text(c, p, "p", x + p.dp(18), y - p.dp(55), 0xff272b39);
        } else {
          float left = x - p.dp(55), right = x + p.dp(110), base = y + p.dp(60);
          paint.setStyle(Paint.Style.STROKE);
          paint.setStrokeWidth(p.dp(4));
          paint.setColor(0xff5a7eb5);
          vessel.reset();
          vessel.moveTo(left, y - p.dp(40));
          vessel.lineTo(left, base);
          vessel.lineTo(right, base);
          vessel.lineTo(right, y - p.dp(40));
          c.drawPath(vessel, paint);
          paint.setStrokeWidth(p.dp(7));
          float y1 = y + (float) o.number("stroke") * p.pixelsPerMetre(),
                y2 = y
              - (float) Hydrostatics.pressDisplacement(
                    o.number("stroke"), o.number("a1"), o.number("a2"))
                  * p.pixelsPerMetre();
          c.drawLine(left - p.dp(14), y1, left + p.dp(14), y1, paint);
          c.drawLine(right - p.dp(32), y2, right + p.dp(32), y2, paint);
          text(c, p, "F₁ ↓", left - p.dp(20), y1 - p.dp(12), 0xff272b39);
          text(c, p, "F₂ ↑", right - p.dp(22), y2 - p.dp(12), 0xff272b39);
          text(c, p, "A₁", left - p.dp(12), base + p.dp(22), 0xff272b39);
          text(c, p, "A₂", right - p.dp(12), base + p.dp(22), 0xff272b39);
        }
      }
    }
    private static boolean selectedLink(String selected, String id) {
      return selected != null && selected.length() == 12 + id.length()
          && selected.startsWith("@connection:") && selected.regionMatches(12, id, 0, id.length());
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      double wx = p.worldX(x), wy = p.worldY(y);
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        if (FluidsLab.isTank(o)) {
          if (wx >= o.x && wx <= o.x + o.number("width") && wy >= o.y
              && wy <= o.y + o.number("height"))
            return o.id;
        } else if (Math.hypot(p.x(o.x) - x, p.y(o.y) - y)
            < p.dp(o.typeId.equals("press") ? 90 : 30))
          return o.id;
      }
      return null;
    }
    public String hitConnection(Scene scene, Projection p, float x, float y) {
      for (int i = scene.connections.size() - 1; i >= 0; i--) {
        Scene.Connection c = scene.connections.get(i);
        float[][] points=route(scene,c,p,0);
        float[] hit=nearest(points,x,y);
        if (Math.hypot(hit[0]-x,hit[1]-y) <= p.dp(14)) return c.id;
      }
      return null;
    }
    public Handle hitHandle(Scene scene, Projection p, float x, float y) {
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        if (FluidsLab.isTank(o)
            && Math.hypot(p.x(o.x + o.number("width") / 2) - x, p.y(o.y + o.number("height")) - y)
                < p.dp(20))
          return new Handle("pipe", o.id);
      }
      return null;
    }
  }
}
