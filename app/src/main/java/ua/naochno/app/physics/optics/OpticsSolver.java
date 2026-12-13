package ua.naochno.app.physics.optics;

import java.util.*;
import ua.naochno.app.physics.core.*;

/** Bounded 2D geometric ray tracing. Thin lenses are paraxial; refraction uses Snell's law. */
public final class OpticsSolver {
  public static final int MAX_RAYS = 256, MAX_INTERACTIONS = 20;
  private static final double EPS = 1e-7;
  public static final class Segment {
    public final double x1, y1, x2, y2, wavelength, intensity;
    public final String sourceId, lastOptic, hitObject;
    Segment(double a, double b, double c, double d, double wavelength, double intensity,
        String source, String last, String hit) {
      x1 = a;
      y1 = b;
      x2 = c;
      y2 = d;
      this.wavelength = wavelength;
      this.intensity = intensity;
      sourceId = source;
      lastOptic = last;
      hitObject = hit;
    }
  }
  public static final class ScreenHit {
    public final String id;
    public final double x, y;
    ScreenHit(String id, double x, double y) {
      this.id = id;
      this.x = x;
      this.y = y;
    }
  }
  public static final class Image {
    public final String objectId;
    public final double x, y, baseX, baseY;
    public final boolean virtual;
    Image(String id, double x, double y, double baseX, double baseY, boolean virtual) {
      objectId = id;
      this.x = x;
      this.y = y;
      this.baseX = baseX;
      this.baseY = baseY;
      this.virtual = virtual;
    }
  }
  public static final class Result {
    public final List<Segment> segments = new ArrayList<>();
    public final List<ScreenHit> hits = new ArrayList<>();
    public final List<Image> images = new ArrayList<>();
    public int rays;
  }
  private static final class Hit {
    SceneObject object;
    double distance, nx, ny;
    Hit(SceneObject o, double d, double nx, double ny) {
      object = o;
      distance = d;
      this.nx = nx;
      this.ny = ny;
    }
  }
  public static double[] reflect(double dx, double dy, double nx, double ny) {
    double dot = dx * nx + dy * ny;
    return new double[] {dx - 2 * dot * nx, dy - 2 * dot * ny};
  }
  /** Returns null for total internal reflection; normal may have either sign. */
  public static double[] refract(double dx, double dy, double nx, double ny, double n1, double n2) {
    double dot = dx * nx + dy * ny;
    if (dot > 0) {
      nx = -nx;
      ny = -ny;
      dot = -dot;
    }
    double ratio = n1 / n2, cos = -dot, k = 1 - ratio * ratio * (1 - cos * cos);
    if (k < 0)
      return null;
    return new double[] {ratio * dx + (ratio * cos - Math.sqrt(k)) * nx,
        ratio * dy + (ratio * cos - Math.sqrt(k)) * ny};
  }
  public static double[] thinLensImage(double f, double u, double h) {
    if (Math.abs(u - f) < 1e-12)
      return null;
    double v = f * u / (u - f);
    return new double[] {v, -v / u * h};
  }
  public static double refractiveIndex(SceneObject o, double wavelength) {
    double n = o.number("index");
    if (o.typeId.equals("prism")) {
      double um = wavelength * 1e6;
      return n + .004 * (1 / (um * um) - 1 / (.55 * .55));
    }
    return n;
  }
  public Result trace(Scene scene) {
    Result result = new Result();
    Map<String, List<Segment>> terminal = new LinkedHashMap<>();
    for (SceneObject source : scene.objects) {
      String type = source.typeId;
      if (!OpticsLab.isSource(type) && !type.equals("arrow"))
        continue;
      if (OpticsLab.isSource(type) && !(Boolean) source.properties.get("enabled"))
        continue;
      int count = type.equals("arrow") ? 6 : (int) source.number("rays");
      double brightness = type.equals("arrow") ? 1 : source.number("brightness"),
             wavelength = type.equals("arrow") ? 550e-9 : source.number("wavelength");
      for (int i = 0; i < count && result.rays < MAX_RAYS; i++) {
        double angle = source.angle, sx = source.x, sy = source.y;
        if (type.equals("bulb") || type.equals("point"))
          angle += 2 * Math.PI * i / count;
        else if (type.equals("flashlight"))
          angle += ((double) i / Math.max(1, count - 1) - .5) * source.number("spread");
        else if (type.equals("laser"))
          angle += ((double) i / Math.max(1, count - 1) - .5) * .003;
        else if (type.equals("beam")) {
          double offset = ((double) i / Math.max(1, count - 1) - .5) * source.number("width");
          sx -= Math.sin(angle) * offset;
          sy += Math.cos(angle) * offset;
        } else if (type.equals("arrow")) {
          if (i < 3) {
            sx += source.number("height") * Math.sin(source.angle);
            sy -= source.number("height") * Math.cos(source.angle);
          }
          SceneObject lens = null;
          double dist = Double.POSITIVE_INFINITY;
          for (SceneObject candidate : scene.objects)
            if (OpticsLab.isLens(candidate.typeId)) {
              double ahead = (candidate.x - source.x) * Math.cos(source.angle)
                  + (candidate.y - source.y) * Math.sin(source.angle);
              if (ahead > 0 && ahead < dist) {
                lens = candidate;
                dist = ahead;
              }
            }
          if (lens == null)
            continue;
          double offset = (i % 3 - 1) * lens.number("aperture") * .2,
                 targetX = lens.x - offset * Math.sin(lens.angle),
                 targetY = lens.y + offset * Math.cos(lens.angle);
          angle = Math.atan2(targetY - sy, targetX - sx);
        }
        result.rays++;
        String raySource = type.equals("arrow") && i >= 3 ? source.id + ":base" : source.id;
        Segment last = traceRay(scene, result, raySource, sx, sy, Math.cos(angle), Math.sin(angle),
            wavelength, brightness);
        if (type.equals("arrow") && last != null) {
          if (!terminal.containsKey(raySource))
            terminal.put(raySource, new ArrayList<>());
          terminal.get(raySource).add(last);
        }
      }
    }
    for (Map.Entry<String, List<Segment>> e : terminal.entrySet()) {
      if (e.getKey().endsWith(":base"))
        continue;
      double[] tip = intersectionOfBundle(e.getValue()),
               base = intersectionOfBundle(terminal.get(e.getKey() + ":base"));
      if (tip != null && base != null && tip[2] == base[2])
        result.images.add(new Image(e.getKey(), tip[0], tip[1], base[0], base[1], tip[2] > 0));
    }
    return result;
  }
  private static double[] intersectionOfBundle(List<Segment> rays) {
    if (rays == null || rays.size() < 2)
      return null;
    Segment a = rays.get(0), b = rays.get(1);
    if (a.lastOptic == null || !a.lastOptic.equals(b.lastOptic))
      return null;
    double adx = a.x2 - a.x1, ady = a.y2 - a.y1, bdx = b.x2 - b.x1, bdy = b.y2 - b.y1,
           cross = adx * bdy - ady * bdx;
    if (Math.abs(cross) < 1e-12)
      return null;
    double px = b.x1 - a.x1, py = b.y1 - a.y1, t = (px * bdy - py * bdx) / cross,
           u = (px * ady - py * adx) / cross;
    boolean virtual = t < 0 && u < 0;
    if (!virtual && (t < 0 || u < 0 || t > 1.000001 || u > 1.000001))
      return null;
    double x = a.x1 + t * adx, y = a.y1 + t * ady;
    return Numbers.finite(x) && Numbers.finite(y) ? new double[] {x, y, virtual ? 1 : 0} : null;
  }
  private Segment traceRay(Scene scene, Result result, String source, double x, double y, double dx,
      double dy, double wavelength, double intensity) {
    String lastOptic = null;
    Segment last = null;
    for (int bounce = 0; bounce < MAX_INTERACTIONS; bounce++) {
      Hit nearest = null;
      for (SceneObject o : scene.objects) {
        Hit hit = intersection(o, x, y, dx, dy);
        if (hit != null && (nearest == null || hit.distance < nearest.distance))
          nearest = hit;
      }
      double distance = nearest == null ? 8 : nearest.distance;
      double endX = x + dx * distance, endY = y + dy * distance;
      last = new Segment(x, y, endX, endY, wavelength, intensity, source, lastOptic,
          nearest == null ? null : nearest.object.id);
      result.segments.add(last);
      if (nearest == null)
        break;
      SceneObject o = nearest.object;
      String type = o.typeId;
      if (type.equals("screen") || type.equals("obstacle")) {
        if (type.equals("screen"))
          result.hits.add(new ScreenHit(o.id, endX, endY));
        break;
      }
      double[] direction;
      if (type.equals("mirror"))
        direction = reflect(dx, dy, nearest.nx, nearest.ny);
      else if (OpticsLab.isLens(type)) {
        double nx = Math.cos(o.angle), ny = Math.sin(o.angle), tx = -ny, ty = nx,
               normal = dx * nx + dy * ny;
        if (Math.abs(normal) < 1e-6)
          break;
        double offset = (endX - o.x) * tx + (endY - o.y) * ty;
        double f = o.number("focal") * (type.equals("diverging") ? -1 : 1),
               slope = (dx * tx + dy * ty) / Math.abs(normal) - offset / f;
        double sign = normal > 0 ? 1 : -1, scale = 1 / Math.sqrt(1 + slope * slope);
        direction =
            new double[] {scale * (sign * nx + slope * tx), scale * (sign * ny + slope * ty)};
        lastOptic = o.id;
      } else {
        double n = refractiveIndex(o, wavelength), n1, n2;
        if (type.equals("interface")) {
          double forward = dx * Math.cos(o.angle) + dy * Math.sin(o.angle);
          n1 = forward > 0 ? 1 : n;
          n2 = forward > 0 ? n : 1;
        } else {
          boolean inside = inside(o, x, y);
          n1 = inside ? n : 1;
          n2 = inside ? 1 : n;
        }
        direction = refract(dx, dy, nearest.nx, nearest.ny, n1, n2);
        if (direction == null)
          direction = reflect(dx, dy, nearest.nx, nearest.ny);
      }
      dx = direction[0];
      dy = direction[1];
      x = endX + dx * EPS;
      y = endY + dy * EPS;
    }
    return last;
  }
  private Hit intersection(SceneObject o, double x, double y, double dx, double dy) {
    String type = o.typeId;
    if (!OpticsLab.isSurface(type))
      return null;
    if (type.equals("plate") || type.equals("prism") || type.equals("obstacle")) {
      double[][] vertices = vertices(o);
      Hit nearest = null;
      for (int i = 0; i < vertices.length; i++) {
        double[] a = vertices[i], b = vertices[(i + 1) % vertices.length];
        double ex = b[0] - a[0], ey = b[1] - a[1], den = dx * ey - dy * ex;
        if (Math.abs(den) < 1e-12)
          continue;
        double ax = a[0] - x, ay = a[1] - y, t = (ax * ey - ay * ex) / den,
               u = (ax * dy - ay * dx) / den;
        if (t > EPS && u >= 0 && u <= 1 && (nearest == null || t < nearest.distance)) {
          double len = Math.hypot(ex, ey);
          nearest = new Hit(o, t, -ey / len, ex / len);
        }
      }
      return nearest;
    }
    double nx = Math.cos(o.angle), ny = Math.sin(o.angle), den = dx * nx + dy * ny;
    if (Math.abs(den) < 1e-12)
      return null;
    double t = ((o.x - x) * nx + (o.y - y) * ny) / den;
    if (t <= EPS)
      return null;
    double along = (x + dx * t - o.x) * (-ny) + (y + dy * t - o.y) * nx;
    return Math.abs(along) <= o.number("aperture") * .5 ? new Hit(o, t, nx, ny) : null;
  }
  public static double[][] vertices(SceneObject o) {
    double h = o.number("aperture"), w = o.number("width");
    double[][] local = o.typeId.equals("prism")
        ? new double[][] {{-w / 2, h / 2}, {0, -h / 2}, {w / 2, h / 2}}
        : new double[][] {{-w / 2, -h / 2}, {w / 2, -h / 2}, {w / 2, h / 2}, {-w / 2, h / 2}};
    for (double[] v : local) {
      double x = v[0], y = v[1];
      v[0] = o.x + x * Math.cos(o.angle) - y * Math.sin(o.angle);
      v[1] = o.y + x * Math.sin(o.angle) + y * Math.cos(o.angle);
    }
    return local;
  }
  static boolean inside(SceneObject o, double x, double y) {
    double[][] v = vertices(o);
    boolean inside = false;
    for (int i = 0, j = v.length - 1; i < v.length; j = i++) {
      if ((v[i][1] > y) != (v[j][1] > y)
          && x < (v[j][0] - v[i][0]) * (y - v[i][1]) / (v[j][1] - v[i][1]) + v[i][0])
        inside = !inside;
    }
    return inside;
  }
}
