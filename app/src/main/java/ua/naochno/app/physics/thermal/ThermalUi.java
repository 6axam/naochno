package ua.naochno.app.physics.thermal;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.TextView;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;
public final class ThermalUi implements LabUi {
  private final Renderer renderer = new Renderer();
  private final List<LabTool> tools = Arrays.asList(new VolumeTool(), new HeatTool());
  public LabRenderer renderer() {
    return renderer;
  }
  public List<LabTool> tools() {
    return tools;
  }
  public List<DisplayOption> displayOptions() {
    return Collections.singletonList(
        new DisplayOption("particles", "Ілюстративні частинки газу", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("particles"))
      renderer.particles = enabled;
  }
  public boolean showProperty(SceneObject o, PropertySpec p) {
    if (p.id.equals("freePiston"))
      return o.typeId.equals("piston");
    return !p.id.equals("Q") && !p.id.equals("A") && !p.id.equals("deltaU");
  }
  public List<PlotSpec> plots() {
    return Arrays.asList(new PlotSpec("pv", "Залежність тиску від об’єму", "V, м³", "p, Па", "Па"),
        new PlotSpec("pressure", "Тиск у часі", "t, с", "p, Па", "Па"),
        new PlotSpec("temperature", "Температура", "t, с", "T, К", "К"),
        new PlotSpec("heat", "Отримана теплота", "t, с", "Q, Дж", "Дж"));
  }
  public double plotXValue(LabSession s, String plotId, String objectId, double time) {
    if (plotId.equals("pv") && objectId != null) {
      SceneObject o = s.scene().object(objectId);
      if (ThermalLab.gas(o))
        return o.number("volume");
    }
    return time;
  }
  public double plotValue(LabSession s, String plotId, String objectId) {
    if (objectId == null)
      return Double.NaN;
    SceneObject o = s.scene().object(objectId);
    if (plotId.equals("pv") || plotId.equals("pressure"))
      return ThermalLab.gas(o)
          ? Thermodynamics.pressure(o.number("n"), o.number("temperature"), o.number("volume"))
          : Double.NaN;
    if (plotId.equals("temperature"))
      return o.properties.containsKey("temperature") ? o.number("temperature") : Double.NaN;
    return o.properties.containsKey("Q") ? o.number("Q") : Double.NaN;
  }
  public View inspectorSection(Context c, LabSession session, SceneObject o, Runnable changed) {
    TextView t = new TextView(c);
    t.setText(
        "pV = nRT · ΔU = Q − A\nQ > 0: теплота в газ. A > 0: робота газу.\nРедагування T,V,n задає "
        + "новий початковий стан.\nЧастинки ілюстративні; механіка поршня не обчислюється.");
    t.setTextSize(14);
    t.setTextColor(0xff777d8f);
    return t;
  }
  private final class VolumeTool implements LabTool {
    private String target;
    private double bottom;
    public String id() {
      return "volume";
    }
    public String label() {
      return "Поршень";
    }
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        target = in.handleId;
        if (target == null)
          for (SceneObject o : session.scene().objects)
            if (o.typeId.equals("piston") && Math.abs(o.x - in.x) < .2
                && Math.abs(o.y - o.number("volume") / .04 - in.y) < .2) {
              target = o.id;
              break;
            }
        if (target == null || session.scene().object(target).locked
            || !session.scene().object(target).typeId.equals("piston"))
          return false;
        bottom = session.scene().object(target).y;
        renderer.previewId = target;
        renderer.previewVolume = session.scene().object(target).number("volume");
        return true;
      }
      if (target == null)
        return false;
      renderer.previewVolume = Math.max(.0001, Math.min(.2, (bottom - in.y) * .04));
      if (in.action == Input.Action.UP) {
        session.apply(Commands.property(
            target, ThermalLab.spec("piston").property("volume"), renderer.previewVolume));
        cancel();
      }
      return true;
    }
    public void cancel() {
      target = null;
      renderer.previewId = null;
    }
  }
  private final class HeatTool implements LabTool {
    private String first, pending;
    public String id() {
      return "heat";
    }
    public String label() {
      return "Тепловий контакт";
    }
    public boolean input(Input in, LabSession session) {
      if (in.action == Input.Action.DOWN) {
        pending = in.handleId;
        if (pending == null) {
          double best = .16;
          for (SceneObject o : session.scene().objects) {
            double distance = Math.hypot(portX(o) - in.x, portY(o) - in.y);
            if (distance < best) {
              best = distance;
              pending = o.id;
            }
          }
        }
        return true;
      }
      if (in.action == Input.Action.UP && pending != null) {
        if (first == null) {
          first = pending;
          renderer.first = first;
        } else {
          String a = first, b = pending;
          SceneObject source = session.scene().object(a), target = session.scene().object(b);
          if (!ThermalLab.canConnect(source, target)) {
            if (ThermalLab.canConnect(target, source)) {
              String swap = a;
              a = b;
              b = swap;
            } else {
              cancel();
              return true;
            }
          }
          final String from = a, to = b;
          boolean exists = false;
          for (Scene.Connection c : session.scene().connections)
            if ((c.fromId.equals(from) && c.toId.equals(to))
                || (c.fromId.equals(to) && c.toId.equals(from)))
              exists = true;
          if (!exists)
            session.apply(scene -> {
              List<Scene.Connection> links = new ArrayList<>(scene.connections);
              links.add(
                  new Scene.Connection(UUID.randomUUID().toString(), from, "heat", to, "heat"));
              return new Scene(scene.objects, links, scene.state);
            });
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
  private static double portX(SceneObject o) {
    return o.x + .22;
  }
  private static double portY(SceneObject o) {
    return ThermalLab.gas(o) ? o.y - .2 : o.y;
  }
  public static final class Renderer implements LabRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final DashPathEffect dashed = new DashPathEffect(new float[] {6, 5}, 0);
    boolean particles = true;
    String previewId, first;
    double previewVolume;
    private void text(Canvas c, Projection p, String label, float x, float y, int color) {
      paint.setColor(color);
      paint.setStyle(Paint.Style.FILL);
      paint.setTextSize(p.dp(14));
      c.drawText(label, x, y, paint);
    }
    private void outline(Canvas c, Projection p, int color, float width) {
      paint.setColor(color);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(p.dp(width));
    }
    public void draw(Canvas c, Scene scene, Projection p, String selected, boolean values) {
      for (int i = 0; i < scene.connections.size(); i++) {
        Scene.Connection link = scene.connections.get(i);
        SceneObject a = scene.object(link.fromId), b = scene.object(link.toId);
        outline(c, p, selectedLink(selected, link.id) ? 0xff272b39 : 0xffb0bac8,
            selectedLink(selected, link.id) ? 4 : 2);
        paint.setPathEffect(dashed);
        c.drawLine(p.x(portX(a)), p.y(portY(a)), p.x(portX(b)), p.y(portY(b)), paint);
        paint.setPathEffect(null);
      }
      Double tv = scene.state.get("time");
      double time = tv == null ? 0 : tv;
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        float x = p.x(o.x), y = p.y(o.y);
        int color = o.id.equals(selected) ? 0xff5a7eb5 : 0xff777d8f;
        if (ThermalLab.gas(o)) {
          double volume = o.id.equals(previewId) ? previewVolume : o.number("volume");
          float half = .125f * p.pixelsPerMetre(), top = p.y(o.y - volume / .04);
          paint.setColor(0xffe8f0fb);
          paint.setStyle(Paint.Style.FILL);
          c.drawRect(x - half, top, x + half, y, paint);
          outline(c, p, color, o.id.equals(selected) ? 3 : 2);
          path.reset();
          path.moveTo(x - half, Math.min(top - p.dp(20), y - p.dp(120)));
          path.lineTo(x - half, y);
          path.lineTo(x + half, y);
          path.lineTo(x + half, Math.min(top - p.dp(20), y - p.dp(120)));
          c.drawPath(path, paint);
          outline(c, p, color, 5);
          c.drawLine(x - half - p.dp(3), top, x + half + p.dp(3), top, paint);
          if (o.typeId.equals("piston")) {
            outline(c, p, 0xffae9153, 3);
            c.drawCircle(x + half, top, p.dp(7), paint);
            c.drawLine(x, top, x, top - p.dp(20), paint);
          }
          if (particles) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff5a7eb5);
            for (int n = 0; n < 24; n++) {
              double speed = (.4 + (n % 7) * .2) * Math.sqrt(o.number("temperature") / 300),
                     px = Math.abs(((n * .618 + time * speed * .17) % 2) - 1),
                     py = Math.abs(((n * .371 + time * speed * .21) % 2) - 1);
              c.drawCircle(x - half + p.dp(4) + (float) px * (2 * half - p.dp(8)),
                  top + p.dp(5) + (float) py * Math.max(0, y - top - p.dp(10)), p.dp(2.5f), paint);
            }
          }
          if (values)
            text(c, p, "pV = nRT", x - half - p.dp(10), y + p.dp(22), 0xff272b39);
        } else if (ThermalLab.solid(o)) {
          float half = p.dp(30);
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(o.typeId.equals("water") ? 0xffcfe0f5
                  : o.number("temperature") > 323 ? 0xffead8b6
                                                  : 0xffe8f0fb);
          c.drawRoundRect(x - half, y - half, x + half, y + half, p.dp(8), p.dp(8), paint);
          outline(c, p, color, 2);
          c.drawRoundRect(x - half, y - half, x + half, y + half, p.dp(8), p.dp(8), paint);
          if ((Boolean) o.properties.get("isolated")) {
            paint.setPathEffect(dashed);
            c.drawRect(x - half - p.dp(6), y - half - p.dp(6), x + half + p.dp(6),
                y + half + p.dp(6), paint);
            paint.setPathEffect(null);
          }
          text(c, p, "T", x - p.dp(5), y + p.dp(5), 0xff272b39);
        } else if (ThermalLab.supply(o)) {
          outline(c, p, o.typeId.equals("heater") ? 0xffae9153 : 0xff5a7eb5, 3);
          path.reset();
          path.moveTo(x - p.dp(25), y);
          for (int n = 0; n < 10; n++)
            path.lineTo(x - p.dp(25) + n * p.dp(5), y + (n % 2 == 0 ? -1 : 1) * p.dp(9));
          c.drawPath(path, paint);
          text(c, p, o.typeId.equals("heater") ? "Q +" : "Q −", x - p.dp(20), y + p.dp(28),
              0xff272b39);
        } else if (o.typeId.equals("thermometer")) {
          double temperature = 293.15;
          for (int j = 0; j < scene.connections.size(); j++) {
            Scene.Connection link = scene.connections.get(j);
            if (link.fromId.equals(o.id)) {
              SceneObject target = scene.object(link.toId);
              temperature = target.number("temperature");
              break;
            }
          }
          outline(c, p, color, 2);
          c.drawRoundRect(
              x - p.dp(5), y - p.dp(42), x + p.dp(5), y + p.dp(20), p.dp(4), p.dp(4), paint);
          c.drawCircle(x, y + p.dp(25), p.dp(9), paint);
          outline(c, p, 0xffae9153, 4);
          float level = (float) Math.max(0, Math.min(1, (temperature - 273.15) / 200));
          c.drawLine(x, y + p.dp(20), x, y + p.dp(20) - level * p.dp(58), paint);
          if (values)
            text(c, p, "T", x + p.dp(13), y, 0xff272b39);
        } else {
          outline(c, p, color, 2);
          c.drawCircle(x, y, p.dp(20), paint);
          double pressure = 101325;
          for (int j = 0; j < scene.connections.size(); j++) {
            Scene.Connection link = scene.connections.get(j);
            if (link.fromId.equals(o.id)) {
              SceneObject target = scene.object(link.toId);
              pressure = Thermodynamics.pressure(
                  target.number("n"), target.number("temperature"), target.number("volume"));
              break;
            }
          }
          double angle =
              Math.max(-1, Math.min(1, Math.log10(Math.max(1, pressure) / 1e5))) * Math.PI * .7
              - Math.PI / 2;
          c.drawLine(x, y, x + (float) Math.cos(angle) * p.dp(14),
              y + (float) Math.sin(angle) * p.dp(14), paint);
          if (values)
            text(c, p, "p", x + p.dp(24), y, 0xff272b39);
        }
        outline(c, p, o.id.equals(first) ? 0xffae9153 : 0xff5a7eb5, 2);
        c.drawCircle(p.x(portX(o)), p.y(portY(o)), p.dp(o.id.equals(first) ? 8 : 5), paint);
        if (values)
          text(c, p, ThermalLab.spec(o.typeId).labelUk, x + p.dp(20),
              y - p.dp(ThermalLab.gas(o) ? 85 : 40), 0xff272b39);
      }
      if (scene.state.containsKey("stopped"))
        text(c, p, "Досягнуто межі моделі T/V. Змініть параметри або скиньте.", p.dp(16), p.dp(85),
            0xffae9153);
    }
    private static boolean selectedLink(String selected, String id) {
      return selected != null && selected.length() == 12 + id.length()
          && selected.startsWith("@connection:") && selected.regionMatches(12, id, 0, id.length());
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        if (ThermalLab.gas(o)) {
          float top = p.y(o.y - o.number("volume") / .04);
          if (Math.abs(p.x(o.x) - x) < Math.max(p.dp(25), .125 * p.pixelsPerMetre())
              && y >= top - p.dp(15) && y <= p.y(o.y) + p.dp(15))
            return o.id;
        } else if (Math.hypot(p.x(o.x) - x, p.y(o.y) - y) < p.dp(35))
          return o.id;
      }
      return null;
    }
    public String hitConnection(Scene scene, Projection p, float x, float y) {
      for (int i = scene.connections.size() - 1; i >= 0; i--) {
        Scene.Connection c = scene.connections.get(i);
        SceneObject a = scene.object(c.fromId), b = scene.object(c.toId);
        if (LinkGeometry.contactHit(
                x, y, p.x(portX(a)), p.y(portY(a)), p.x(portX(b)), p.y(portY(b)), p.dp(24)))
          return c.id;
      }
      return null;
    }
    public Handle hitHandle(Scene scene, Projection p, float x, float y) {
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        if (o.typeId.equals("piston") && !o.locked
            && Math.hypot(p.x(o.x + .125) - x, p.y(o.y - o.number("volume") / .04) - y) < p.dp(20))
          return new Handle("volume", o.id);
        if (Math.hypot(p.x(portX(o)) - x, p.y(portY(o)) - y) < p.dp(16))
          return new Handle("heat", o.id);
      }
      return null;
    }
  }
}
