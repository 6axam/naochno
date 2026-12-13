package ua.naochno.app.physics.optics;

import android.graphics.*;
import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.*;

public final class OpticsUi implements LabUi {
  private boolean angleSnapEnabled = true;
  public void setAngleSnapEnabled(boolean enabled) { angleSnapEnabled = enabled; }
  public void setHiddenSourceBodies(Set<String> ids) { renderer.hiddenSourceBodies = new HashSet<>(ids); }
  private final Renderer renderer = new Renderer();
  private final AngleTool rotate = new AngleTool();
  public LabRenderer renderer() {
    return renderer;
  }
  public List<LabTool> tools() {
    return Collections.singletonList(rotate);
  }
  public List<DisplayOption> displayOptions() {
    return Arrays.asList(new DisplayOption("rays", "Промені", true),
        new DisplayOption("axis", "Оптичні осі", true), new DisplayOption("focus", "F та 2F", true),
        new DisplayOption("virtual", "Уявні продовження", true));
  }
  public void setDisplayOption(String id, boolean enabled) {
    if (id.equals("rays"))
      renderer.rays = enabled;
    if (id.equals("axis"))
      renderer.axis = enabled;
    if (id.equals("focus"))
      renderer.focus = enabled;
    if (id.equals("virtual"))
      renderer.virtual = enabled;
  }
  private final class AngleTool implements LabTool {
    private SceneObject selected;
    public String id() {
      return "optics-angle";
    }
    public String label() {
      return "Кут";
    }
    public boolean input(Input input, LabSession session) {
      if (input.action == Input.Action.DOWN) {
        if (input.handleId == null || !input.handleId.startsWith("angle:"))
          return false;
        selected = session.scene().object(input.handleId.substring(6));
        if (selected.locked) {
          selected = null;
          return false;
        }
        return true;
      }
      if (selected == null)
        return false;
      double angle = RotationSnap.apply(Math.atan2(input.y - selected.y, input.x - selected.x), angleSnapEnabled);
      renderer.preview = session.scene().replace(selected.transform(selected.x, selected.y, angle));
      if (input.action == Input.Action.UP) {
        session.apply(Commands.move(selected.id, selected.x, selected.y, angle));
        cancel();
      }
      return true;
    }
    public void cancel() {
      selected = null;
      renderer.preview = null;
    }
  }
  private static final class Renderer implements LabRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect visible = new Rect();
    private final Path path = new Path();
    private final DashPathEffect dashed = new DashPathEffect(new float[] {8, 6}, 0);
    boolean rays = true, axis = true, focus = true, virtual = true;
    Set<String> hiddenSourceBodies = Collections.emptySet();
    Scene preview, cached;
    String lastSelected;
    OpticsSolver.Result result;
    final Map<String, String> labels = new LinkedHashMap<>();
    final Map<String, double[][]> polygons = new LinkedHashMap<>();
    void refresh(Scene scene) {
      if (scene == cached)
        return;
      cached = scene;
      result = new OpticsSolver().trace(scene);
      labels.clear();
      polygons.clear();
      for (SceneObject o : scene.objects) {
        String label = OpticsLab.specification(o.typeId).labelUk;
        if (OpticsLab.isLens(o.typeId))
          label += String.format(Locale.ROOT, " · f=%s%.0f см",
              o.typeId.equals("diverging") ? "−" : "", o.number("focal") * 100);
        labels.put(o.id, label);
        if (o.typeId.equals("plate") || o.typeId.equals("prism") || o.typeId.equals("obstacle"))
          polygons.put(o.id, OpticsSolver.vertices(o));
      }
    }
    public void draw(Canvas c, Scene supplied, Projection p, String selected, boolean values) {
      c.getClipBounds(visible);
      lastSelected = selected;
      Scene scene = preview == null ? supplied : preview;
      refresh(scene);
      Map<String, Integer> sourceColors = new LinkedHashMap<>();
      int[] palette = {0xffc55047, 0xff589157, 0xffa55b9b, 0xffbb7b28, 0xffba6482, 0xff8b7042, 0xffbe6940, 0xff728c3b};
      for (SceneObject object : scene.objects)
        if (OpticsLab.isSource(object.typeId)) {
          int index = sourceColors.size();
          int color = palette[index % palette.length];
          sourceColors.put(object.id, color);
        }
      if (rays) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(p.dp(1.4f));
        paint.setPathEffect(null);
        for (int i = 0; i < result.segments.size(); i++) {
          OpticsSolver.Segment s = result.segments.get(i);
          Integer base = sourceColors.get(s.sourceId);
          int alpha = (int)(100 + 130 * s.intensity);
          paint.setColor(base == null ? color(s.wavelength, alpha) : Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base)));
          float x1=p.x(s.x1), y1=p.y(s.y1), x2=p.x(s.x2), y2=p.y(s.y2);
          c.drawLine(x1, y1, x2, y2, paint);
          float dx=x2-x1, dy=y2-y1, length=(float)Math.hypot(dx,dy);
          if (length > p.dp(24)) {
            float ux=dx/length, uy=dy/length, ax=x1+dx*.55f, ay=y1+dy*.55f, size=p.dp(5);
            c.drawLine(ax, ay, ax-size*ux+size*.55f*uy, ay-size*uy-size*.55f*ux, paint);
            c.drawLine(ax, ay, ax-size*ux-size*.55f*uy, ay-size*uy+size*.55f*ux, paint);
          }
        }
      }
      if (virtual) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(p.dp(1));
        paint.setColor(0xff777d8f);
        paint.setPathEffect(dashed);
        for (int i = 0; i < result.images.size(); i++) {
          OpticsSolver.Image image = result.images.get(i);
          if (!image.virtual)
            continue;
          for (int j = 0; j < result.segments.size(); j++) {
            OpticsSolver.Segment s = result.segments.get(j);
            if (s.sourceId.equals(image.objectId) && s.lastOptic != null)
              c.drawLine(p.x(s.x1), p.y(s.y1), p.x(image.x), p.y(image.y), paint);
          }
        }
        paint.setPathEffect(null);
      }
      for (int i = 0; i < scene.objects.size(); i++) {
        SceneObject o = scene.objects.get(i);
        if (hiddenSourceBodies.contains(o.id)) continue;
        String type = o.typeId;
        float x = p.x(o.x), y = p.y(o.y);
        paint.setStrokeWidth(p.dp(o.id.equals(selected) ? 3 : 2));
        paint.setColor(sourceColors.containsKey(o.id) ? sourceColors.get(o.id) : o.id.equals(selected) ? 0xff5a7eb5 : 0xff272b39);
        paint.setStyle(Paint.Style.STROKE);
        if (polygons.containsKey(o.id)) {
          double[][] vertices = polygons.get(o.id);
          path.reset();
          path.moveTo(p.x(vertices[0][0]), p.y(vertices[0][1]));
          for (int k = 1; k < vertices.length; k++)
            path.lineTo(p.x(vertices[k][0]), p.y(vertices[k][1]));
          path.close();
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(type.equals("obstacle") ? 0xff8c929b : 0x445a7eb5);
          c.drawPath(path, paint);
          paint.setStyle(Paint.Style.STROKE);
          paint.setColor(0xff5a7eb5);
          c.drawPath(path, paint);
        } else {
          c.save();
          c.translate(x, y);
          c.rotate((float) Math.toDegrees(o.angle));
          if (type.equals("flashlight") || type.equals("laser")) {
            float scale = .01f * p.pixelsPerMetre() / p.dp(36);
            c.scale(scale, scale);
          } else if (type.equals("bulb")) {
            float scale = .01f * p.pixelsPerMetre() / p.dp(36);
            c.scale(scale, scale);
          }
          if (OpticsLab.isLens(type)) {
            float h = (float) o.number("aperture") * p.pixelsPerMetre() * .5f;
            float width = Math.min(p.dp(14), Math.max(p.dp(3), h*.45f));
            path.reset();
            if (type.equals("converging")) {
              path.moveTo(0, -h); path.quadTo(width*2, 0, 0, h);
              path.quadTo(-width*2, 0, 0, -h);
            } else {
              path.moveTo(-width, -h); path.quadTo(-width*.05f, 0, -width, h);
              path.lineTo(width, h); path.quadTo(width*.05f, 0, width, -h); path.close();
            }
            paint.setStyle(Paint.Style.FILL); paint.setColor(0x445a9ed1); c.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setColor(0xff5a7eb5);
            c.drawPath(path, paint);
            if (axis) {
              paint.setPathEffect(dashed);
              paint.setColor(0xffc1c7d0);
              c.drawLine(-p.pixelsPerMetre() * 1.5f, 0, p.pixelsPerMetre() * 1.5f, 0, paint);
              paint.setPathEffect(null);
            }
            if (focus) {
              float f = (float) o.number("focal") * p.pixelsPerMetre();
              paint.setStyle(Paint.Style.FILL);
              paint.setTextSize(p.dp(12));
              paint.setColor(0xff777d8f);
              for (int sign = -1; sign <= 1; sign += 2) {
                c.drawLine(sign * f, -p.dp(12), sign * f, p.dp(12), paint);
                c.drawText("F", sign * f, p.dp(25), paint);
                c.drawLine(sign * 2 * f, -p.dp(12), sign * 2 * f, p.dp(12), paint);
                c.drawText("2F", sign * 2 * f, p.dp(25), paint);
              }
            }
          } else if (type.equals("bulb")) {
            c.drawCircle(0, 0, p.dp(18), paint);
            path.reset();
            path.moveTo(-p.dp(8), p.dp(10));
            path.lineTo(-p.dp(4), -p.dp(4));
            path.lineTo(0, p.dp(2));
            path.lineTo(p.dp(4), -p.dp(4));
            path.lineTo(p.dp(8), p.dp(10));
            c.drawPath(path, paint);
            for (int j = 0; j < 3; j++)
              c.drawLine(-p.dp(8), p.dp(20 + j * 4), p.dp(8), p.dp(20 + j * 4), paint);
          } else if (type.equals("flashlight")) {
            path.reset();
            path.moveTo(-p.dp(35), -p.dp(8));
            path.lineTo(-p.dp(13), -p.dp(8));
            path.lineTo(0, -p.dp(18));
            path.lineTo(0, p.dp(18));
            path.lineTo(-p.dp(13), p.dp(8));
            path.lineTo(-p.dp(35), p.dp(8));
            path.close();
            c.drawPath(path, paint);
            c.drawLine(0, -p.dp(18), 0, p.dp(18), paint);
          } else if (type.equals("laser")) {
            c.drawRoundRect(-p.dp(40), -p.dp(7), 0, p.dp(7), p.dp(3), p.dp(3), paint);
            c.drawCircle(0, 0, p.dp(3), paint);
            c.drawLine(-p.dp(28), -p.dp(7), -p.dp(28), p.dp(7), paint);
          } else if (type.equals("point")) {
            c.drawCircle(0, 0, p.dp(6), paint);
          } else if (type.equals("beam")) {
            int count = Math.max(3, Math.min(9, (int)o.number("rays")));
            float width = (float)o.number("width") * p.pixelsPerMetre();
            for (int k = 0; k < count; k++) {
              float yy = width * (k / (float)(count - 1) - .5f);
              c.drawLine(-p.dp(18), yy, 0, yy, paint);
            }
          } else if (type.equals("arrow")) {
            float h = (float) o.number("height") * p.pixelsPerMetre();
            c.drawLine(0, 0, 0, -h, paint);
            c.drawLine(0, -h, -p.dp(7), -h + p.dp(10), paint);
            c.drawLine(0, -h, p.dp(7), -h + p.dp(10), paint);
          } else if (type.equals("ruler")) {
            float length = (float) o.number("length") * p.pixelsPerMetre();
            c.drawRect(0, 0, length, p.dp(15), paint);
            RulerScale.draw(c, paint, p, o.number("length"), .001, 15);
          } else if (type.equals("protractor")) {
            float radius = p.dp(70);
            c.drawArc(-radius, -radius, radius, radius, 180, 180, false, paint);
            c.drawLine(-radius, 0, radius, 0, paint);
            paint.setTextSize(p.dp(9));
            paint.setTextAlign(Paint.Align.CENTER);
            for (int degrees = 0; degrees <= 180; degrees += 10) {
              double a = Math.toRadians(degrees);
              float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
              float inner = radius - p.dp(degrees % 30 == 0 ? 9 : 5);
              c.drawLine(cos * inner, -sin * inner, cos * radius, -sin * radius, paint);
              if (degrees % 30 == 0) {
                paint.setStyle(Paint.Style.FILL);
                c.drawText(degrees + "°", cos * (radius - p.dp(19)),
                    -sin * (radius - p.dp(19)) + p.dp(degrees == 0 || degrees == 180 ? -4 : 3), paint);
                paint.setStyle(Paint.Style.STROKE);
              }
            }
            c.drawCircle(0, 0, p.dp(2), paint);
            paint.setTextAlign(Paint.Align.LEFT);
          } else {
            float h = (float) o.number("aperture") * p.pixelsPerMetre() * .5f;
            c.drawLine(0, -h, 0, h, paint);
            if (type.equals("mirror"))
              for (float yy = -h; yy < h; yy += p.dp(12))
                c.drawLine(0, yy, p.dp(7), yy - p.dp(7), paint);
            if (type.equals("interface")) {
              paint.setStyle(Paint.Style.FILL); paint.setColor(0x335a9ed1);
              c.drawRect(0, -h, p.dp(12), h, paint);
              paint.setStyle(Paint.Style.STROKE);
              paint.setPathEffect(dashed);
              paint.setColor(0xff777d8f);
              c.drawLine(-p.dp(45), 0, p.dp(45), 0, paint);
              paint.setPathEffect(null);
            }
          }
          c.restore();
        }
        if (o.id.equals(selected)) {
          paint.setColor(0xff5a7eb5);
          paint.setStyle(Paint.Style.STROKE);
          c.drawCircle(x + (float) Math.cos(o.angle) * p.dp(42),
              y + (float) Math.sin(o.angle) * p.dp(42), p.dp(8), paint);
        }
        if (values) {
          paint.setStyle(Paint.Style.FILL);
          paint.setColor(0xff272b39);
          paint.setTextSize(p.dp(14));
          double[] anchor=OpticsCaption.anchor(o,p.dp(1)/p.pixelsPerMetre());
          paint.setTextAlign(Paint.Align.CENTER);
          c.drawText(labels.get(o.id),p.x(anchor[0]),p.y(anchor[1])-p.dp(12),paint);
          paint.setTextAlign(Paint.Align.LEFT);
        }
      }
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(0xffd49c32);
      for (int i = 0; i < result.hits.size(); i++) {
        OpticsSolver.ScreenHit h = result.hits.get(i);
        c.drawCircle(p.x(h.x), p.y(h.y), p.dp(4), paint);
      }
      for (int i = 0; i < result.images.size(); i++) {
        OpticsSolver.Image image = result.images.get(i);
        paint.setColor(image.virtual ? 0xff777d8f : 0xff5a7eb5);
        paint.setTextSize(p.dp(14));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(p.dp(2));
        paint.setPathEffect(image.virtual ? dashed : null);
        float ax = p.x(image.baseX), ay = p.y(image.baseY), tx = p.x(image.x), ty = p.y(image.y);
        c.drawLine(ax, ay, tx, ty, paint);
        double angle = Math.atan2(ty - ay, tx - ax);
        c.drawLine(tx, ty, tx - p.dp(8) * (float) Math.cos(angle - .5),
            ty - p.dp(8) * (float) Math.sin(angle - .5), paint);
        c.drawLine(tx, ty, tx - p.dp(8) * (float) Math.cos(angle + .5),
            ty - p.dp(8) * (float) Math.sin(angle + .5), paint);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        label(c, image.virtual ? "Уявне зображення" : "Реальне зображення", p.x(image.x) + p.dp(8),
            p.y(image.y) - p.dp(10), p);
      }
    }
    /** Keep fixed-size captions inside the canvas and above its scale/trash HUD. */
    private void label(Canvas canvas, String text, float x, float y, Projection p) {
      if (x < visible.left - p.dp(80) || x > visible.right + p.dp(80) || y < visible.top - p.dp(80)
          || y > visible.bottom + p.dp(80))
        return;
      float left = visible.left + p.dp(12),
            right = visible.right - p.dp(12) - paint.measureText(text);
      canvas.drawText(text, Math.max(left, Math.min(right, x)),
          Math.max(visible.top + p.dp(72), Math.min(visible.bottom - p.dp(84), y)), paint);
    }
    private static int color(double wavelength, int alpha) {
      double nm = wavelength * 1e9;
      int r = nm > 580 ? 220 : 75, g = nm > 480 && nm < 600 ? 175 : 90, b = nm < 500 ? 220 : 65;
      return Color.argb(alpha, r, g, b);
    }
    public String hitTest(Scene scene, Projection p, float x, float y) {
      for (int i = scene.objects.size() - 1; i >= 0; i--) {
        SceneObject o = scene.objects.get(i);
        double dx = p.worldX(x) - o.x, dy = p.worldY(y) - o.y,
               localX = dx * Math.cos(o.angle) + dy * Math.sin(o.angle),
               localY = -dx * Math.sin(o.angle) + dy * Math.cos(o.angle);
        double tolerance = p.dp(24) / p.pixelsPerMetre();
        double h = o.properties.containsKey("aperture") ? o.number("aperture") / 2 : .15;
        double halfWidth = (o.typeId.equals("plate") || o.typeId.equals("prism") || o.typeId.equals("obstacle"))
            ? o.number("width") / 2
            : tolerance;
        if (o.typeId.equals("protractor")) {
          double radius = p.dp(70) / p.pixelsPerMetre();
          if (localY <= tolerance && Math.hypot(localX, localY) <= radius + tolerance)
            return o.id;
        } else if (o.typeId.equals("ruler")) {
          if (localX >= -tolerance && localX <= o.number("length") + tolerance
              && Math.abs(localY) < tolerance)
            return o.id;
        } else if (o.typeId.equals("arrow")) {
          if (Math.abs(localX) < tolerance && localY >= -o.number("height") - tolerance
              && localY <= tolerance)
            return o.id;
        } else if (o.typeId.equals("laser") || o.typeId.equals("flashlight")) {
          if (localX >= -.012 - tolerance && localX <= tolerance
              && Math.abs(localY) < Math.max(.005, tolerance))
            return o.id;
        } else if (Math.abs(localX) < Math.max(halfWidth, tolerance)
            && Math.abs(localY) < Math.max(h, tolerance))
          return o.id;
      }
      return null;
    }
    public Handle hitHandle(Scene scene, Projection p, float x, float y) {
      for (SceneObject o : scene.objects)
        if (!o.locked && o.id.equals(lastSelected)
            && Math.hypot(x - p.x(o.x) - Math.cos(o.angle) * p.dp(42),
                   y - p.y(o.y) - Math.sin(o.angle) * p.dp(42))
                < p.dp(15))
          return new Handle("optics-angle", "angle:" + o.id);
      return null;
    }
  }
}
