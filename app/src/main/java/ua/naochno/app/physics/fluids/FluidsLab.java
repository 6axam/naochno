package ua.naochno.app.physics.fluids;

import java.util.*;
import ua.naochno.app.physics.core.*;

public final class FluidsLab implements PhysicsLab {
  private static PropertySpec p(String id, String label, String unit, double min, double max,
      double def, double step, double factor) {
    return new PropertySpec(id, label, unit, min, max, def, step, factor, true);
  }
  private static ObjectSpec tank(String id, String label, String category, double density) {
    return new ObjectSpec(id, label, category, "h", "Прямокутна відкрита посудина з рідиною",
        "стакан циліндр резервуар вода олія гліцерин",
        Arrays.asList(p("width", "Ширина", "м", .005, 2, .7, .005, 1),
            p("height", "Висота", "м", .005, 2, .9, .005, 1),
            p("depth", "Глибина посудини", "м", .005, 1, .1, .005, 1),
            p("volume", "Об’єм рідини", "л", 0, 1, .025, .001, 1000),
            p("rho", "Густина рідини", "кг/м³", 100, 20000, density, 10, 1),
            p("g", "Прискорення g", "м/с²", 0, 20, 9.81, .1, 1),
            p("p0", "Зовнішній тиск", "Па", 0, 200000, 101325, 1000, 1),
            new PropertySpec("open", "Кран відкрито", true)),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  private static ObjectSpec body(String id, String label, double mass) {
    return new ObjectSpec(id, label, "Тіла", "m", "Занурюване кубічне тіло",
        "дерево метал порожнисте плавання архімед",
        Arrays.asList(p("mass", "Маса", "кг", .0001, 100, mass, .001, 1),
            p("volume", "Об’єм тіла", "л", .000001, .02, .001, .0001, 1000),
            new PropertySpec("released", "Відпустити до рівноваги", false)),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  public static final List<ObjectSpec> CATALOG = Collections.unmodifiableList(Arrays.asList(
      tank("tank", "Резервуар", "Посудини", 1000), tank("water", "Вода в посудині", "Рідини", 1000),
      tank("oil", "Умовна олія в посудині", "Рідини", 900),
      tank("glycerin", "Гліцерин у посудині", "Рідини", 1261.3), body("wood", "Дерев’яне тіло", .5),
      body("metal", "Металеве тіло", 7.8), body("shell", "Порожнисте тіло", .2),
      new ObjectSpec("probe", "Манометр-щуп", "Прилади", "p", "Перетягніть щуп на потрібну глибину",
          "тиск глибина манометр", Collections.emptyList(),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
              ObjectSpec.Capability.LOCK)),
      new ObjectSpec("press", "Гідравлічний прес", "Гідравліка", "F",
          "Ідеальний прес: однаковий тиск під поршнями", "паскаль поршень площа сила",
          Arrays.asList(p("a1", "Площа A1", "см²", .0001, .1, .001, .0001, 10000),
              p("a2", "Площа A2", "см²", .0001, .1, .01, .0001, 10000),
              p("f1", "Сила F1", "Н", 0, 10000, 10, 1, 1),
              p("stroke", "Хід поршня 1", "см", 0, .2, .05, .01, 100)),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
              ObjectSpec.Capability.LOCK))));
  public static ObjectSpec spec(String id) {
    for (int catalogIndex = 0; catalogIndex < CATALOG.size(); catalogIndex++) {
      ObjectSpec s = CATALOG.get(catalogIndex);
      if (s.typeId.equals(id))
        return s;
    }
    throw new IllegalArgumentException("Невідомий тип");
  }
  public static boolean isTank(SceneObject o) {
    return o.properties.containsKey("rho");
  }
  public static boolean isBody(SceneObject o) {
    return o.typeId.equals("wood") || o.typeId.equals("metal") || o.typeId.equals("shell");
  }
  public static SceneObject object(String type, String id, double x, double y, Object... props) {
    Map<String, Object> values = spec(type).defaults();
    for (int i = 0; i < props.length; i += 2) values.put((String) props[i], props[i + 1]);
    return new SceneObject(id, type, x, y, 0, false, values);
  }
  public static Hydrostatics.Tank tank(SceneObject o) {
    return new Hydrostatics.Tank(o.x, o.y, o.number("width"), o.number("height"), o.number("depth"),
        o.number("volume"), o.number("rho"), o.number("g"));
  }
  public static Hydrostatics.Body body(SceneObject o) {
    return new Hydrostatics.Body(o.x, o.y, o.number("mass"), o.number("volume"));
  }
  public static List<Hydrostatics.Body> bodies(Scene scene) {
    List<Hydrostatics.Body> bodies = new ArrayList<>();
    for (SceneObject o : scene.objects)
      if (isBody(o))
        bodies.add(body(o));
    return bodies;
  }
  public static double level(Scene scene, SceneObject tank) {
    double lo = tank.y, hi = tank.y + tank.number("height"), bottom = hi,
           area = tank.number("width") * tank.number("depth");
    for (int iteration = 0; iteration < 64; iteration++) {
      double middle = (lo + hi) / 2, displaced = 0;
      for (int index = 0; index < scene.objects.size(); index++) {
        SceneObject b = scene.objects.get(index);
        if (isBody(b) && b.x >= tank.x && b.x <= tank.x + tank.number("width")) {
          double side = Math.cbrt(b.number("volume"));
          double h =
              Math.max(0, Math.min(b.y + side / 2, bottom) - Math.max(b.y - side / 2, middle));
          displaced += b.number("volume") * Math.min(1, h / side);
        }
      }
      if (area * (bottom - middle) - displaced > tank.number("volume"))
        lo = middle;
      else
        hi = middle;
    }
    return (lo + hi) / 2;
  }
  public static SceneObject containingTank(Scene scene, SceneObject object) {
    for (int tankIndex = 0; tankIndex < scene.objects.size(); tankIndex++) {
      SceneObject t = scene.objects.get(tankIndex);
      if (isTank(t) && object.x >= t.x && object.x <= t.x + t.number("width")
          && object.y <= t.y + t.number("height") + .1 && object.y >= t.y - .5)
        return t;
    }
    return null;
  }
  public String id() {
    return "fluids";
  }
  public String title() {
    return "Рідини та гідравліка";
  }
  public String description() {
    return "Тиск на глибині, плавучість, сполучені посудини й прес";
  }
  public String help() {
    return "p = p₀ + ρgh; FА = ρgVзанур. Прямокутні посудини й кубічні тіла, без CFD та "
        + "поверхневого натягу. Рух відпущеного тіла — умовна релаксація до аналітичної "
        + "рівноваги, а не розрахунок швидкості плавання. З’єднайте два нижні порти посудин з "
        + "однаковими ρ, g та зовнішнім тиском p₀; крани керують зв’язком. Спільний рівень "
          + "враховує витіснення "
        + "зануреними тілами. За g=0 об’єми не перерозподіляються, оскільки немає єдиного "
        + "гідростатичного рівня. Для преса F₂/F₁=A₂/A₁, A₁s₁=A₂s₂. Вода: "
        + "навчальне округлення 1000 кг/м³; олія: умовне 900; гліцерин: 1261,3 при 20°C "
        + "(PubChem CID 753, https://pubchem.ncbi.nlm.nih.gov/compound/Glycerol). Густини "
        + "сталі, нагрівання не моделюється. Перелив і багатошарові рідини не моделюються — "
        + "зменшіть об’єм або збільште посудину.";
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  private Preset preset(String id, String title, String expected, Scene scene) {
    return new Preset(id, title, "Дослідіть залежність, змінюючи один параметр",
        Arrays.asList("Змініть густину, глибину або площу у властивостях.",
            "Виміряйте покази приладу та порівняйте з формулою.",
            "Скиньте сцену й повторіть порівняння."),
        expected, scene);
  }
  public List<Preset> presets() {
    return Arrays.asList(
        preset("archimedes", "Закон Архімеда",
            "Тіло густиною 500 кг/м³ у воді занурене на 50%; 1 л повного занурення дає FА=9,81 Н.",
            Scene.empty()
                .add(object("tank", "tank", .3, .35))
                .add(object("wood", "body", .65, .85, "released", true))),
        preset("pressure", "Тиск на глибині",
            "За глибини 1 м у воді надлишковий тиск дорівнює 9810 Па.",
            Scene.empty()
                .add(object("tank", "tank", .3, .2, "height", 1.4, "volume", .084))
                .add(object("probe", "probe", .75, 1.4))),
        preset("communicating", "Сполучені посудини",
            "Відкриті крани вирівнюють абсолютні рівні; сумарний об’єм зберігається.",
            new Scene(Arrays.asList(object("tank", "left", .2, .3, "width", .5, "volume", .035),
                          object("tank", "right", 1.1, .3, "width", .5, "volume", .01)),
                Collections.singletonList(
                    new Scene.Connection("pipe", "left", "bottom", "right", "bottom")),
                Collections.emptyMap())),
        preset("press", "Гідравлічний прес",
            "A₂/A₁=10 → F₂/F₁=10; великий поршень рухається в 10 разів менше.",
            Scene.empty().add(object("press", "press", .5, .8))));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene scene) {
      if (scene.objects.size() > 40)
        throw new IllegalArgumentException("Не більше 40 об’єктів");
      for (SceneObject o : scene.objects) {
        ObjectSpec s = spec(o.typeId);
        if (o.properties.size() != s.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : s.properties) p.validate(o.properties.get(p.id));
        if (isTank(o))
          tank(o);
      }
      for (SceneObject t : scene.objects)
        if (isTank(t)) {
          double reserved = 0;
          for (SceneObject b : scene.objects)
            if (isBody(b) && b.x >= t.x && b.x <= t.x + t.number("width"))
              reserved += Hydrostatics.immersedVolume(body(b), t.y, t.y + t.number("height"));
          if (t.number("volume") + reserved
              > t.number("width") * t.number("height") * t.number("depth") + 1e-9)
            throw new IllegalArgumentException(
                "Залиште в посудині місце для витісненого об’єму: перелив не моделюється");
        }
      for (Scene.Connection c : scene.connections) {
        SceneObject a = scene.object(c.fromId), b = scene.object(c.toId);
        if (!isTank(a) || !isTank(b) || Math.abs(a.number("rho") - b.number("rho")) > .01)
          throw new IllegalArgumentException("Потрібні дві посудини з однаковою густиною");
        if (Math.abs(a.number("g") - b.number("g")) > 1e-9
            || Math.abs(a.number("p0") - b.number("p0")) > 1e-6)
          throw new IllegalArgumentException(
              "Сполучені посудини цієї моделі потребують однакових g та зовнішнього тиску p₀");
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
      List<SceneObject> next = new ArrayList<>(scene.objects);
      rebalance(next, scene.connections, dt * .5);
      Scene connected = new Scene(next, scene.connections, scene.state);
      for (SceneObject o : connected.objects)
        if (isBody(o) && (Boolean) o.properties.get("released") && !o.locked) {
          SceneObject t = containingTank(connected, o);
          if (t == null || t.number("g") == 0)
            continue;
          Hydrostatics.Body b = body(o);
          double surface = level(connected, t),
                 target = Hydrostatics.equilibriumY(tank(t), b, surface),
                 y = o.y + (target - o.y) * (1 - Math.exp(-3 * dt));
          replace(next, o.transform(o.x, y, o.angle));
        }
      rebalance(next, scene.connections, dt * .5);
      Map<String, Double> state = new LinkedHashMap<>(scene.state);
      Double time = state.get("time");
      state.put("time", (time == null ? 0 : time) + dt);
      publish(new Scene(next, scene.connections, state));
    }
    private void rebalance(List<SceneObject> objects, List<Scene.Connection> connections, double dt) {
      List<Hydrostatics.Body> bodies = new ArrayList<>();
      for (SceneObject o : objects)
        if (isBody(o))
          bodies.add(body(o));
      Set<String> done = new HashSet<>();
      for (SceneObject start : objects) {
        if (!isTank(start) || done.contains(start.id))
          continue;
        List<SceneObject> group = new ArrayList<>();
        group.add(start);
        done.add(start.id);
        for (int i = 0; i < group.size(); i++) {
          SceneObject current = group.get(i);
          if (!(Boolean) current.properties.get("open"))
            continue;
          for (Scene.Connection link : connections) {
            String other = link.fromId.equals(current.id) ? link.toId
                : link.toId.equals(current.id)            ? link.fromId
                                                          : null;
            if (other != null && !done.contains(other)) {
              SceneObject candidate = lookup(objects, other);
              if ((Boolean) candidate.properties.get("open")) {
                group.add(candidate);
                done.add(other);
              }
            }
          }
        }
        if (group.size() < 2 || start.number("g") == 0)
          continue;
        List<Hydrostatics.Tank> geometry = new ArrayList<>();
        for (SceneObject t : group) geometry.add(tank(t));
        double[] volumes = Hydrostatics.communicate(geometry, bodies);
        double fraction = 1 - Math.exp(-2 * dt);
        for (int i = 0; i < group.size(); i++) {
          SceneObject vessel = group.get(i);
          double current = vessel.number("volume");
          replace(objects, vessel.property("volume", current + (volumes[i] - current) * fraction));
        }
      }
    }
    private SceneObject lookup(List<SceneObject> objects, String id) {
      for (SceneObject object : objects)
        if (object.id.equals(id))
          return object;
      throw new IllegalArgumentException("Немає посудини");
    }
    private void replace(List<SceneObject> values, SceneObject next) {
      for (int i = 0; i < values.size(); i++)
        if (values.get(i).id.equals(next.id))
          values.set(i, next);
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      if (o.typeId.equals("press"))
        return Arrays.asList(
            new Measurement("Сила F₂",
                Hydrostatics.pressForce(o.number("f1"), o.number("a1"), o.number("a2")), "Н"),
            new Measurement("Хід s₂",
                Hydrostatics.pressDisplacement(o.number("stroke"), o.number("a1"), o.number("a2")),
                "м"),
            new Measurement("Тиск", o.number("f1") / o.number("a1"), "Па"));
      if (isTank(o)) {
        double level = level(scene(), o);
        return Arrays.asList(
            new Measurement("Висота стовпа", o.y + o.number("height") - level, "м"),
            new Measurement("Об’єм рідини", o.number("volume"), "м³"));
      }
      SceneObject t = containingTank(scene(), o);
      if (o.typeId.equals("probe")) {
        double depth = t == null ? 0 : Math.max(0, o.y - level(scene(), t)),
               gauge = t == null
            ? 0
            : Hydrostatics.gaugePressure(t.number("rho"), t.number("g"), depth);
        return Arrays.asList(new Measurement("Глибина", depth, "м"),
            new Measurement("Надлишковий тиск", gauge, "Па"),
            new Measurement(
                "Абсолютний тиск", gauge + (t == null ? 101325 : t.number("p0")), "Па"));
      }
      double g = t == null ? 9.81 : t.number("g"),
             immersed = t == null
          ? 0
          : Hydrostatics.immersedVolume(body(o), level(scene(), t), t.y + t.number("height"));
      return Arrays.asList(
          new Measurement("Густина тіла", o.number("mass") / o.number("volume"), "кг/м³"),
          new Measurement("Вага mg", o.number("mass") * g, "Н"),
          new Measurement("Сила Архімеда",
              t == null ? 0 : Hydrostatics.buoyancy(t.number("rho"), g, immersed), "Н"),
          new Measurement("Занурення", immersed / o.number("volume") * 100, "%"));
    }
    public List<String> diagnostics() {
      for (SceneObject o : scene().objects)
        if (isTank(o) && o.number("g") == 0)
          return Collections.singletonList("За g=0 рівні й об’єми не перерозподіляються. Тиск "
              + "p=p₀; модель вільної поверхні умовна.");
      return Collections.singletonList(
          "Гідростатика; сполучені посудини потребують однакових ρ, g і p₀. Рух тіла — умовна "
          + "релаксація. Без CFD та переливу.");
    }
  }
}
