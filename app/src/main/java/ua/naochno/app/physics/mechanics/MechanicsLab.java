package ua.naochno.app.physics.mechanics;

import java.util.*;
import ua.naochno.app.physics.core.*;

public final class MechanicsLab implements PhysicsLab {
  private static PropertySpec p(
      String id, String label, String unit, double min, double max, double def, double step) {
    return new PropertySpec(id, label, unit, min, max, def, step, 1, true);
  }
  private static ObjectSpec body(String id, String label, String symbol) {
    return new ObjectSpec(id, label, "Тіла", symbol, "Тіло з масою, швидкістю та силою",
        "маса рух куля куб брусок вантаж body",
        Arrays.asList(p("mass", "Маса", "кг", .1, 100, 1, .1),
            p("radius", "Радіус контакту", "м", .005, .4, .015, .005),
            p("vx", "Швидкість vx", "м/с", -1000000, 1000000, 0, .1),
            p("vy", "Швидкість vy (вниз +)", "м/с", -1000000, 1000000, 0, .1),
            p("fx", "Сила Fx", "Н", -500, 500, 0, 1),
            p("fy", "Сила Fy (вниз +)", "Н", -500, 500, 0, 1),
            p("g", "Прискорення тяжіння", "м/с²", 0, 20, 9.81, .1),
            p("friction", "Тертя μ", "", 0, 1, .2, .05),
            p("restitution", "Відновлення e", "", 0, 1, .5, .05)),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  private static ObjectSpec surface(String id, String label, double angle) {
    return new ObjectSpec(id, label, "Поверхні", "N", "Опорний відрізок; вільний бік над поверхнею",
        "підлога стіна нахил площина",
        Arrays.asList(p("length", "Довжина", "м", .005, 10, 2, .005),
            p("friction", "Тертя μ", "", 0, 1, .2, .05)),
        EnumSet.allOf(ObjectSpec.Capability.class));
  }
  public static final List<ObjectSpec> CATALOG = Collections.unmodifiableList(
      Arrays.asList(body("block", "Куб", "m"), body("disc", "Диск", "●"),
          body("bar", "Брусок", "m"), body("weight", "Вантаж", "m"), surface("floor", "Підлога", 0),
          surface("incline", "Похила площина", -.35), surface("wall", "Стіна", Math.PI / 2),
          new ObjectSpec("spring", "Пружина", "З’єднання", "k",
              "Закріплена пружина: з’єднайте з тілом", "гук пружність spring",
              Arrays.asList(p("k", "Жорсткість", "Н/м", 1, 1000, 50, 5),
                  p("rest", "Природна довжина", "м", .005, 3, .5, .005),
                  p("damping", "Демпфування", "кг/с", 0, 20, .5, .1)),
              EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
                  ObjectSpec.Capability.LOCK))));
  public static ObjectSpec spec(String type) {
    for (int catalogIndex = 0; catalogIndex < CATALOG.size(); catalogIndex++) {
      ObjectSpec s = CATALOG.get(catalogIndex);
      if (s.typeId.equals(type))
        return s;
    }
    throw new IllegalArgumentException("Невідомий тип тіла");
  }
  public String id() {
    return "mechanics";
  }
  public String title() {
    return "Механіка";
  }
  public String description() {
    return "Рух, сили, опори, пружини та зіткнення простих тіл";
  }
  public String help() {
    return "F = ma; mg спрямована вниз. Диски мають круглі контакти; куби й бруски використовують "
        + "позначений радіус контакту (поступальна модель, без обертальної динаміки). Додайте "
        + "опору перед падінням. «З’єднати» прив’язує пружину до тіла двома торканнями. "
        + "«Швидкість» задає стрілку початкової v, «Сила» — силу на центр мас. Нитки, шарніри, "
        + "шківи й важелі не входять у цю модель. Пружини ідеальні лінійні. Сила тяжіння й "
        + "тертя задаються для кожного тіла.";
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public static SceneObject object(String type, String id, double x, double y, Object... props) {
    ObjectSpec spec = spec(type);
    Map<String, Object> p = spec.defaults();
    for (int i = 0; i < props.length; i += 2) p.put((String) props[i], props[i + 1]);
    double angle = type.equals("incline") ? -.35 : type.equals("wall") ? Math.PI / 2 : 0;
    return new SceneObject(id, type, x, y, angle, false, p);
  }
  public SceneObject createObject(ObjectSpec type, String id, double x, double y) {
    return object(type.typeId, id, x, y);
  }
  private Preset preset(String id, String title, String goal, String expected, Scene scene) {
    return new Preset(id, title, goal,
        Arrays.asList("Відкрийте властивості та змініть параметр.",
            "Запустіть дослід і виміряйте швидкість та енергію.",
            "Скиньте сцену й порівняйте результати."),
        expected, scene);
  }
  public List<Preset> presets() {
    return Arrays.asList(
        preset("fall", "Вільне падіння", "Порівняти рух без опору повітря",
            "За 1 с шлях ≈4,905 м; для спостереження великого шляху віддаляйте камеру.",
            Scene.empty().add(object("disc", "body", .6, .45, "restitution", 0.0))),
        preset("incline", "Похила площина", "Порівняти рух із тертям і без нього",
            "Уздовж гладкої площини a = g·sin(α).",
            Scene.empty()
                .add(object("incline", "plane", .25, 1.1, "length", 1.7))
                .add(object(
                    "block", "body", 1.4, .5, "radius", .1, "friction", 0.0, "restitution", 0.0))),
        preset("hooke", "Закон Гука", "Порівняти видовження та силу пружини",
            "Fпруж = −k·Δℓ; за більшої k період менший.",
            new Scene(Arrays.asList(object("spring", "anchor", .4, .3),
                          object("weight", "body", .4, 1.0, "g", 0.0)),
                Collections.singletonList(
                    new Scene.Connection("spring-body", "anchor", "anchor", "body", "centre")),
                Collections.emptyMap())),
        preset("collision", "Зіткнення", "Перевірити передачу швидкості однакових мас",
            "За e=1 однакові маси обмінюються швидкостями.",
            Scene.empty()
                .add(object("disc", "a", .45, .8, "vx", 1.0, "g", 0.0, "restitution", 1.0))
                .add(object("disc", "b", 1.25, .8, "g", 0.0, "restitution", 1.0))));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene scene) {
      if (scene.objects.size() > 64)
        throw new IllegalArgumentException("Не більше 64 об’єктів");
      for (SceneObject o : scene.objects) {
        ObjectSpec s = spec(o.typeId);
        if (o.properties.size() != s.properties.size())
          throw new IllegalArgumentException("Невідомі властивості");
        for (PropertySpec p : s.properties) p.validate(o.properties.get(p.id));
      }
      for (Scene.Connection c : scene.connections)
        if (!scene.object(c.fromId).typeId.equals("spring") || !isBody(scene.object(c.toId)))
          throw new IllegalArgumentException("Пружину треба з’єднати з тілом");
    }
    public boolean timeDependent() {
      return true;
    }
    public void step(double dt) {
      super.step(dt);
      if (dt > .1)
        throw new IllegalArgumentException("dt");
      Scene scene = scene();
      List<MechanicsSolver.Body> bodies = new ArrayList<>();
      List<MechanicsSolver.Plane> planes = new ArrayList<>();
      List<MechanicsSolver.Spring> springs = new ArrayList<>();
      for (SceneObject o : scene.objects) {
        if (isBody(o)) {
          MechanicsSolver.Body b =
              new MechanicsSolver.Body(o.id, o.x, o.y, o.number("mass"), o.number("radius"));
          b.vx = o.number("vx");
          b.vy = o.number("vy");
          b.fx = o.number("fx");
          b.fy = o.number("fy");
          b.g = o.number("g");
          b.friction = o.number("friction");
          b.restitution = o.number("restitution");
          b.fixed = o.locked;
          bodies.add(b);
        } else if (!o.typeId.equals("spring"))
          planes.add(new MechanicsSolver.Plane(
              o.x, o.y, o.number("length"), o.angle, o.number("friction")));
      }
      for (Scene.Connection c : scene.connections) {
        SceneObject s = scene.object(c.fromId);
        springs.add(new MechanicsSolver.Spring(
            c.toId, s.x, s.y, s.number("k"), s.number("rest"), s.number("damping")));
      }
      MechanicsSolver.step(bodies, planes, springs, dt);
      List<SceneObject> next = new ArrayList<>(scene.objects);
      for (MechanicsSolver.Body b : bodies) {
        SceneObject o = scene.object(b.id);
        Map<String, Object> p = new LinkedHashMap<>(o.properties);
        p.put("vx", b.vx);
        p.put("vy", b.vy);
        SceneObject moved = new SceneObject(o.id, o.typeId, b.x, b.y, o.angle, o.locked, p);
        for (int i = 0; i < next.size(); i++)
          if (next.get(i).id.equals(o.id))
            next.set(i, moved);
      }
      Map<String, Double> state = new LinkedHashMap<>(scene.state);
      state.put("time", time() + dt);
      publish(new Scene(next, scene.connections, state));
    }
    public double time() {
      Double t = scene().state.get("time");
      return t == null ? 0 : t;
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      if (!isBody(o))
        return Collections.singletonList(new Measurement("Час", time(), "с"));
      double v = Math.hypot(o.number("vx"), o.number("vy"));
      return Arrays.asList(new Measurement("Час", time(), "с"), new Measurement("x", o.x, "м"),
          new Measurement("y (вниз +)", o.y, "м"), new Measurement("Швидкість", v, "м/с"),
          new Measurement("Енергія Ek", .5 * o.number("mass") * v * v, "Дж"),
          new Measurement("Вага mg", o.number("mass") * o.number("g"), "Н"),
          new Measurement("Задана Fx", o.number("fx"), "Н"));
    }
    public List<String> diagnostics() {
      return Collections.singletonList(
          "Круглі контакти; поступальна динаміка, без обертання та опору повітря.");
    }
  }
  public static boolean isBody(SceneObject o) {
    return o.typeId.equals("block") || o.typeId.equals("disc") || o.typeId.equals("bar")
        || o.typeId.equals("weight");
  }
}
