package ua.naochno.app.physics.gravity;

import java.util.*;
import ua.naochno.app.physics.core.*;
public final class GravityLab implements PhysicsLab {
  private static PropertySpec p(
      String id, String name, String unit, double min, double max, double value, double step) {
    return new PropertySpec(id, name, unit, min, max, value, step, 1, true);
  }
  private static ObjectSpec body(String id, String label, double mass, double radius) {
    return new ObjectSpec(id, label, "Небесні тіла", "G",
        "Гравітаційна точкова маса зі скінченним радіусом зіткнення",
        "зоря планета супутник орбіта тіло",
        Arrays.asList(p("mass", "Маса", "кг", 1, 1e32, mass, mass * .1),
            p("radius", "Радіус зіткнення", "м", 1, 1e11, radius, radius * .1),
            p("vx", "Швидкість vx", "м/с", -1e8, 1e8, 0, 100),
            p("vy", "Швидкість vy (вниз +)", "м/с", -1e8, 1e8, 0, 100),
            new PropertySpec("fixed", "Закріпити до світу (наближення)", false)),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  public static final List<ObjectSpec> CATALOG = Collections.unmodifiableList(Arrays.asList(
      body("star", "Зоря", 1.98847e30, 6.957e8), body("planet", "Планета", 5.9722e24, 6.371e6),
      body("satellite", "Супутник", 7.342e22, 1.7374e6), body("body", "Довільне тіло", 1000, 1000),
      new ObjectSpec("clock", "Масштаб часу", "Прилади", "t",
          "Кількість фізичних секунд за секунду екрана", "час прискорення",
          Collections.singletonList(p("scale", "Прискорення часу", "с/с", 1, 1e7, 86400, 3600)),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.LOCK))));
  public static boolean isBody(SceneObject o) {
    return !o.typeId.equals("clock");
  }
  public static ObjectSpec spec(String id) {
    for (int catalogIndex = 0; catalogIndex < CATALOG.size(); catalogIndex++) {
      ObjectSpec s = CATALOG.get(catalogIndex);
      if (s.typeId.equals(id))
        return s;
    }
    throw new IllegalArgumentException("Тип небесного тіла");
  }
  public static SceneObject object(String type, String id, double x, double y, Object... props) {
    Map<String, Object> p = spec(type).defaults();
    for (int i = 0; i < props.length; i += 2) p.put((String) props[i], props[i + 1]);
    return new SceneObject(id, type, x, y, 0, false, p);
  }
  public String id() {
    return "gravity";
  }
  public String title() {
    return "Гравітація та орбіти";
  }
  public String description() {
    return "N-body модель Ньютона, кругові й еліптичні орбіти";
  }
  public double metresPerWorldUnit() {
    return 1e9;
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public String help() {
    return "F = Gm₁m₂/r², G = 6,67430·10⁻¹¹ м³/(кг·с²). Координати, радіуси, швидкості та маси "
        + "зберігаються у SI; початковий масштаб 10⁹ м на одиницю поля. Диски візуально "
        + "збільшено — їхній намальований радіус не задає зіткнення. Метод velocity Verlet з "
        + "обмеженим підкроком; максимум 24 маси. «Швидкість» задає стрілку: 10⁸ м стрілки = "
        + "1000 м/с. Редагуйте прискорення часу через прилад «Масштаб часу» (типово 86400 с/с). "
        + "Під час контакту фізичних радіусів модель зупиняється; перемістіть тіла або скиньте "
        + "сцену. За надмірного кроку зменшіть масштаб часу. Закріплена маса — навчальне "
        + "наближення, імпульс такої системи не зберігається. Вектор g показує напрям із "
        + "нормованою довжиною; модуль наведено в інспекторі, довгі v скорочено. Без "
        + "релятивістських ефектів, "
        + "припливів та затмень.";
  }
  private Preset preset(String id, String title, String goal, String expected, Scene scene) {
    return new Preset(id, title, goal,
        Arrays.asList("Змініть початкову швидкість або масу.",
            "Увімкніть траєкторію та запустіть рух.",
            "Порівняйте радіус, швидкість і енергію на графіках."),
        expected, scene);
  }
  private Scene orbit(double factor, boolean moon) {
    double m = 5.9722e24, small = moon ? 7.342e22 : 1000, r = 3.844e8,
           v = NBodySolver.circularSpeed(m + small, r), cx = 1e9, cy = 6e8;
    return Scene.empty()
        .add(object(
            "planet", "earth", cx, cy, "vy", moon ? -v * small / (m + small) : 0.0, "fixed", !moon))
        .add(object(moon ? "satellite" : "body", "orbiter", cx + r, cy, "vy",
            v * factor * (moon ? m / (m + small) : 1)))
        .add(object("clock", "clock", 1e8, 1e8));
  }
  public List<Preset> presets() {
    return Arrays.asList(
        preset("circular", "Кругова орбіта", "Порівняти рух зі швидкістю √(GM/r)",
            "За кругової швидкості r майже сталий, період T≈2π√(r³/GM).", orbit(1, false)),
        preset("elliptic", "Еліптична орбіта", "Зменшити швидкість у початковій точці",
            "За 0,8 кругової швидкості орбіта стає еліптичною; понад √2 кругової — втеча.",
            orbit(.8, false)),
        preset("earth-moon", "Земля—Місяць", "Побачити рух обох тіл навколо центра мас",
            "Місяць і Земля рухаються навколо спільного центра мас; імпульс системи зберігається.",
            orbit(1, true)));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static List<NBodySolver.Body> model(Scene scene) {
    List<NBodySolver.Body> result = new ArrayList<>();
    for (SceneObject o : scene.objects)
      if (isBody(o))
        result.add(new NBodySolver.Body(o.id, o.number("mass"), o.number("radius"), o.x, o.y,
            o.number("vx"), o.number("vy"), (Boolean) o.properties.get("fixed")));
    return result;
  }
  public static double timeScale(Scene scene) {
    for (SceneObject o : scene.objects)
      if (o.typeId.equals("clock"))
        return o.number("scale");
    return 86400;
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene scene) {
      int bodies = 0, clocks = 0;
      for (SceneObject o : scene.objects) {
        ObjectSpec spec = spec(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
        if (isBody(o))
          bodies++;
        else
          clocks++;
      }
      if (bodies > 24 || clocks > 1 || !scene.connections.isEmpty())
        throw new IllegalArgumentException(
            "Максимум 24 маси та один масштаб часу; зв’язки не застосовуються");
    }
    protected void onSceneChanged(Scene previous, Scene current) {
      if (current.state.containsKey("stopped")) {
        Map<String, Double> state = new LinkedHashMap<>(current.state);
        state.remove("stopped");
        publish(new Scene(current.objects, current.connections, state));
      }
    }
    public boolean timeDependent() {
      return true;
    }
    public void step(double dt) {
      super.step(dt);
      if (dt > .1)
        throw new IllegalArgumentException("dt");
      Scene scene = scene();
      if (scene.state.containsKey("stopped"))
        return;
      List<NBodySolver.Body> bodies = model(scene);
      double seconds = dt * timeScale(scene);
      NBodySolver.Result result = NBodySolver.step(bodies, seconds);
      Map<String, Double> state = new LinkedHashMap<>(scene.state);
      if (result != NBodySolver.Result.OK) {
        state.put("stopped", result == NBodySolver.Result.COLLISION ? 1.0 : 2.0);
        publish(new Scene(scene.objects, scene.connections, state));
        return;
      }
      List<SceneObject> next = new ArrayList<>();
      for (SceneObject o : scene.objects) {
        if (!isBody(o)) {
          next.add(o);
          continue;
        }
        NBodySolver.Body b = null;
        for (NBodySolver.Body candidate : bodies)
          if (candidate.id.equals(o.id)) {
            b = candidate;
            break;
          }
        Map<String, Object> p = new LinkedHashMap<>(o.properties);
        p.put("vx", b.vx);
        p.put("vy", b.vy);
        next.add(new SceneObject(o.id, o.typeId, b.x, b.y, o.angle, o.locked, p));
      }
      Double time = state.get("time");
      state.put("time", (time == null ? 0 : time) + seconds);
      publish(new Scene(next, scene.connections, state));
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      Double t = scene().state.get("time");
      if (!isBody(o))
        return Arrays.asList(new Measurement("Фізичний час", t == null ? 0 : t, "с"),
            new Measurement("Масштаб часу", timeScale(scene()), "с/с"));
      double nearest = Double.POSITIVE_INFINITY, gx = 0, gy = 0;
      for (SceneObject other : scene().objects)
        if (isBody(other) && !other.id.equals(o.id)) {
          double dx = other.x - o.x, dy = other.y - o.y, r = Math.hypot(dx, dy);
          nearest = Math.min(nearest, r);
          if (r > 0) {
            double factor = NBodySolver.G * other.number("mass") / (r * r * r);
            gx += dx * factor;
            gy += dy * factor;
          }
        }
      return Arrays.asList(new Measurement("Фізичний час", t == null ? 0 : t, "с"),
          new Measurement("Швидкість", Math.hypot(o.number("vx"), o.number("vy")), "м/с"),
          new Measurement("Відстань до найближчого", Numbers.finite(nearest) ? nearest : 0, "м"),
          new Measurement("Прискорення g", Math.hypot(gx, gy), "м/с²"),
          new Measurement("Повна енергія системи", NBodySolver.energy(model(scene())), "Дж"));
    }
    public List<String> diagnostics() {
      Double stop = scene().state.get("stopped");
      if (stop != null)
        return Collections.singletonList(stop == 1
                ? "Зіткнення фізичних радіусів: модель зупинено."
                : "Завеликий крок: зменшіть прискорення часу, модель зупинено.");
      return Collections.singletonList(
          "Видимі радіуси умовні; фізичні радіуси задає інспектор. Newton/Verlet, до 24 мас.");
    }
  }
}
