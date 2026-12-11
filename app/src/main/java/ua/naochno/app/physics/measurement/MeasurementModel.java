package ua.naochno.app.physics.measurement;
import java.util.*;
import ua.naochno.app.physics.core.*;
/**
 * Geometrical instrument eligibility, quantized seeded readings and a stated conservative error.
 */
public final class MeasurementModel {
  public static final double CYLINDER_AREA = .001, CAPACITY = 1e-4;
  private MeasurementModel() {}
  public static boolean sample(SceneObject o) {
    return o.typeId.equals("block") || o.typeId.equals("sphere") || o.typeId.equals("irregular")
        || o.typeId.equals("liquid");
  }
  public static double length(SceneObject o) {
    return o.typeId.equals("sphere") ? 2 * o.number("radius") : o.number("length");
  }
  public static double height(SceneObject o) {
    return o.typeId.equals("sphere") ? 2 * o.number("radius")
        : o.typeId.equals("block")   ? o.number("width")
                                     : .025;
  }
  // These normalized vertices are shared with the native renderer, so fitting and drawing agree.
  private static final double[] IRREGULAR_X = {-.5, -.3, .1, .45, .5, 0, -.4};
  private static final double[] IRREGULAR_Y = {0, -.5, -.35, -.4, .2, .5, .3};
  static final int IRREGULAR_VERTICES = 7;
  static double irregularX(int vertex) {
    return IRREGULAR_X[vertex];
  }
  static double irregularY(int vertex) {
    return IRREGULAR_Y[vertex];
  }
  public static final class Bounds {
    public final double minX, maxX, minY, maxY;
    private Bounds(double minX, double maxX, double minY, double maxY) {
      this.minX = minX;
      this.maxX = maxX;
      this.minY = minY;
      this.maxY = maxY;
    }
  }
  /** World-axis bounds of the complete shape as drawn, including specimen rotation. */
  public static Bounds bounds(SceneObject sample) {
    if (sample.typeId.equals("sphere")) {
      double radius = sample.number("radius");
      return new Bounds(sample.x - radius, sample.x + radius, sample.y - radius, sample.y + radius);
    }
    double length = length(sample), height = height(sample), cos = Math.cos(sample.angle),
           sin = Math.sin(sample.angle);
    double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY,
           minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
    boolean irregular = sample.typeId.equals("irregular");
    int vertices = irregular ? IRREGULAR_VERTICES : 4;
    for (int i = 0; i < vertices; i++) {
      double localX = (irregular ? irregularX(i) : ((i & 1) == 0 ? -.5 : .5)) * length;
      double localY = (irregular ? irregularY(i) : ((i & 2) == 0 ? -.5 : .5)) * height;
      double x = sample.x + localX * cos - localY * sin, y = sample.y + localX * sin + localY * cos;
      minX = Math.min(minX, x);
      maxX = Math.max(maxX, x);
      minY = Math.min(minY, y);
      maxY = Math.max(maxY, y);
    }
    return new Bounds(minX, maxX, minY, maxY);
  }
  public static double volume(SceneObject o) {
    if (o.typeId.equals("block"))
      return o.number("length") * o.number("width") * o.number("depth");
    if (o.typeId.equals("sphere"))
      return 4 * Math.PI * Math.pow(o.number("radius"), 3) / 3;
    return o.number("volume");
  }
  public static double density(double mass, double volume) {
    if (!Numbers.finite(mass) || mass < 0 || !Numbers.finite(volume) || volume <= 0)
      throw new IllegalArgumentException("Потрібен додатний об’єм та невід’ємна маса");
    return mass / volume;
  }
  public static double round(double value, double division) {
    if (!Numbers.finite(value) || !Numbers.finite(division) || division <= 0)
      throw new IllegalArgumentException("Ціна поділки має бути додатною");
    return Math.floor(value / division + .5 + 1e-10) * division;
  }
  public static double noise(int seed, int index) {
    long z = (seed * 0x9e3779b97f4a7c15L) + (index + 1L) * 0xbf58476d1ce4e5b9L;
    z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
    z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
    z ^= z >>> 31;
    return 2 * ((z >>> 11) * 0x1.0p-53) - 1;
  }
  public static double along(SceneObject instrument, SceneObject sample) {
    double dx = sample.x - instrument.x, dy = sample.y - instrument.y;
    return dx * Math.cos(instrument.angle) + dy * Math.sin(instrument.angle);
  }
  public static double across(SceneObject instrument, SceneObject sample) {
    double dx = sample.x - instrument.x, dy = sample.y - instrument.y;
    return -dx * Math.sin(instrument.angle) + dy * Math.cos(instrument.angle);
  }
  private static boolean aligned(SceneObject a, SceneObject b) {
    return Math.abs(Math.sin(a.angle - b.angle)) < Math.sin(Math.PI / 36);
  }
  public static final class Reading {
    public final boolean valid;
    public final String sampleId, quantity, message;
    public final double value, uncertainty, initial, finalValue;
    Reading(boolean valid, String sample, String quantity, double value, double uncertainty,
        double initial, double finalValue, String message) {
      this.valid = valid;
      sampleId = sample;
      this.quantity = quantity;
      this.value = value;
      this.uncertainty = uncertainty;
      this.initial = initial;
      this.finalValue = finalValue;
      this.message = message;
    }
  }
  private static Reading missing(String message) {
    return new Reading(false, null, "", 0, 0, 0, 0, message);
  }
  public static Reading read(Scene s, SceneObject instrument) {
    if (sample(instrument))
      return missing("Оберіть прилад");
    String type = instrument.typeId,
           quantity = type.equals("balance") ? "mass"
        : type.equals("cylinder")            ? "volume"
                                             : "length";
    double division = instrument.number("division"), error = instrument.number("error");
    Double saved = s.state.get("reads/" + instrument.id);
    int count = saved == null ? 0 : saved.intValue(), seed = (int) instrument.number("seed");
    SceneObject target = null;
    double trueValue = 0;
    for (SceneObject o : s.objects) {
      if (!sample(o))
        continue;
      boolean eligible = false;
      if (type.equals("ruler") || type.equals("caliper")) {
        double start = along(instrument, o) - length(o) / 2,
               end = along(instrument, o) + length(o) / 2;
        if (!o.typeId.equals("liquid") && aligned(instrument, o)
            && Math.abs(across(instrument, o)) <= .028) {
          if (type.equals("ruler"))
            eligible = start >= -.0001 && end <= instrument.number("range") + .0001;
          else
            eligible = Math.abs(start) <= division / 2
                && Math.abs(end - instrument.number("opening")) <= division / 2;
        }
      } else if (type.equals("balance"))
        eligible =
            Math.abs(o.x - instrument.x) <= .045 && Math.abs(o.y - (instrument.y - .025)) <= .012;
      else if (type.equals("cylinder")) {
        double after = instrument.number("base-volume") + volume(o);
        double waterTop = instrument.y - after / CYLINDER_AREA;
        Bounds bounds = bounds(o);
        // A centre inside the vessel does not imply that the whole rotated body fits in it.
        double tolerance = 1e-10;
        eligible = bounds.minX >= instrument.x - .025 - tolerance
            && bounds.maxX <= instrument.x + .025 + tolerance
            && bounds.maxY <= instrument.y + tolerance
            && bounds.minY >= Math.max(waterTop, instrument.y - .1) - tolerance
            && after <= CAPACITY + 1e-12;
      }
      if (eligible) {
        if (target != null)
          return missing("Для запису розмістіть лише один зразок біля приладу");
        target = o;
      }
    }
    if (target == null)
      return missing(type.equals("ruler")
              ? "Прикладіть лінійку паралельно тілу: обидва кінці мають бути над шкалою"
              : type.equals("caliper") ? "Сумістіть ліву губку з тілом і закрийте праву до контакту"
              : type.equals("balance")
              ? "Помістіть один зразок на шальку"
              : "Повністю занурте один зразок; об’єм має вміщуватися у мензурці");
    double perturbation = error * noise(seed, count * 2);
    if (type.equals("balance"))
      trueValue = target.number("mass");
    else if (type.equals("cylinder"))
      trueValue = volume(target);
    else
      trueValue = type.equals("caliper") ? instrument.number("opening") : length(target);
    if (type.equals("ruler")) {
      double start = along(instrument, target) - length(target) / 2,
             end = along(instrument, target) + length(target) / 2;
      double initial = round(start + error * noise(seed, count * 2 + 1), division),
             after = round(end + perturbation, division);
      return new Reading(true, target.id, quantity, after - initial, division + 2 * error, initial,
          after, "ℓ = відлік кінця − відлік початку");
    }
    if (type.equals("cylinder")) {
      double initial = round(
                 instrument.number("base-volume") + error * noise(seed, count * 2 + 1), division),
             after = round(instrument.number("base-volume") + trueValue + perturbation, division);
      return new Reading(true, target.id, quantity, after - initial, division + 2 * error, initial,
          after, "V = Vпісля − Vдо");
    }
    double value = round(Math.max(0, trueValue + perturbation), division);
    return new Reading(true, target.id, quantity, value, division / 2 + error, 0, value,
        "Округлений відлік; похибка ±(ціна поділки/2 + межа шуму)");
  }
  public static double minimumJaw(Scene s, SceneObject caliper) {
    double min = .001;
    for (SceneObject o : s.objects)
      if (sample(o) && !o.typeId.equals("liquid") && aligned(caliper, o)
          && Math.abs(across(caliper, o)) < .028
          && Math.abs(along(caliper, o) - length(o) / 2) < .003)
        min = Math.max(min, along(caliper, o) + length(o) / 2);
    return min;
  }
  public static SceneCommand record(String instrumentId) {
    return s -> {
      SceneObject instrument = s.object(instrumentId);
      if (instrument.locked)
        throw new IllegalArgumentException("Прилад заблоковано");
      Reading r = read(s, instrument);
      if (!r.valid)
        throw new IllegalArgumentException(r.message);
      if (r.quantity.equals("volume") && r.value <= 0)
        throw new IllegalArgumentException(
            "Різниця об’ємів має бути додатною; зменште ціну поділки/шум");
      int n = 0;
      for (Scene.Connection link : s.connections)
        if (link.fromId.equals(r.sampleId) && link.fromPort.equals(r.quantity))
          n++;
      if (n >= 20 || s.connections.size() >= 100)
        throw new IllegalArgumentException("До 20 повторів одного виду та до 100 записів у сцені");
      String id = UUID.randomUUID().toString();
      List<Scene.Connection> links = new ArrayList<>(s.connections);
      links.add(new Scene.Connection(id, r.sampleId, r.quantity, instrumentId, "reading"));
      Map<String, Double> state = new LinkedHashMap<>(s.state);
      state.put(id + "/value", r.value);
      state.put(id + "/config",
          (double) Objects.hash(s.object(r.sampleId).typeId, s.object(r.sampleId).properties));
      state.put(id + "/uncertainty", r.uncertainty);
      Double count = state.get("reads/" + instrumentId);
      state.put("reads/" + instrumentId, count == null ? 1 : count + 1);
      state.put("seed/" + instrumentId, instrument.number("seed"));
      return new Scene(s.objects, links, state);
    };
  }
  public static SceneCommand clear(String sampleId) {
    return s -> {
      List<Scene.Connection> links = new ArrayList<>();
      Map<String, Double> state = new LinkedHashMap<>(s.state);
      for (Scene.Connection link : s.connections) {
        if (!link.fromId.equals(sampleId))
          links.add(link);
        else {
          state.remove(link.id + "/value");
          state.remove(link.id + "/config");
          state.remove(link.id + "/uncertainty");
        }
      }
      return new Scene(s.objects, links, state);
    };
  }
  public static final class Summary {
    public final int count;
    public final double mean, absolute, relative;
    Summary(int count, double mean, double absolute) {
      this.count = count;
      this.mean = mean;
      this.absolute = absolute;
      relative = mean == 0 ? 0 : Math.abs(absolute / mean) * 100;
    }
  }
  public static Summary summary(Scene s, String sampleId, String quantity) {
    double sum = 0, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY, uncertainty = 0;
    int count = 0;
    for (Scene.Connection link : s.connections)
      if (link.fromId.equals(sampleId) && link.fromPort.equals(quantity)) {
        Double v = s.state.get(link.id + "/value"), u = s.state.get(link.id + "/uncertainty");
        if (v == null || u == null)
          continue;
        count++;
        sum += v;
        min = Math.min(min, v);
        max = Math.max(max, v);
        uncertainty = Math.max(uncertainty, u);
      }
    return new Summary(count, count == 0 ? 0 : sum / count,
        count == 0 ? 0 : Math.max(uncertainty, (max - min) / 2));
  }
}
