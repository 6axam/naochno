package ua.naochno.app.physics.thermal;

import java.util.*;
import ua.naochno.app.physics.core.*;
public final class ThermalLab implements PhysicsLab {
  private static PropertySpec p(
      String id, String label, String unit, double min, double max, double value, double step) {
    return new PropertySpec(id, label, unit, min, max, value, step, 1, true);
  }
  private static PropertySpec reading(String id, String label) {
    return new PropertySpec(id, label, "Дж", -1e12, 1e12, 0, 1, 1, false);
  }
  private static ObjectSpec gas(String type, String label) {
    return new ObjectSpec(type, label, "Посудини", "pV",
        "Ідеальний газ у посудині; рухомий поршень для циліндра",
        "газ температура об’єм тиск поршень ідеальний",
        Arrays.asList(p("n", "Кількість речовини", "моль", .01, 10, 1, .1),
            p("temperature", "Температура", "К", 1, 5000, 300, 10),
            new PropertySpec("volume", "Об’єм газу", "л", .0001, .2, .024, .001, 1000, true),
            p("cv", "Молярна теплоємність Cv", "Дж/(моль·К)", 1, 100, 1.5 * Thermodynamics.R, 1),
            p("pressureExternal", "Зовнішній тиск", "Па", 100, 1e7, 103930.7827, 1000),
            new PropertySpec("freePiston", "Вільний поршень (рівновага)", false),
            new PropertySpec("thermostat", "Термостат: T стала", false),
            reading("Q", "Теплота Q (у газ +)"), reading("A", "Робота A (газ виконує +)"),
            reading("deltaU", "Зміна внутрішньої енергії")),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  private static ObjectSpec solid(String type, String label, double c) {
    return new ObjectSpec(type, label, "Речовини", "T",
        "Тіло з рівномірною температурою, без фазових переходів",
        "теплоємність вода калориметр тіло",
        Arrays.asList(p("mass", "Маса", "кг", .01, 100, 1, .1),
            p("specificHeat", "Питома теплоємність", "Дж/(кг·К)", 10, 10000, c, 100),
            p("temperature", "Температура", "К", type.equals("water") ? 273.15 : 1,
                type.equals("water") ? 373.15 : 5000, 293.15, 5),
            p("conductance", "Теплова провідність контакту", "Вт/К", 0, 10000, 100, 10),
            new PropertySpec("isolated", "Термоізоляція", false),
            reading("Q", "Отримана теплота Q")),
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.LOCK));
  }
  public static final List<ObjectSpec> CATALOG = Collections.unmodifiableList(Arrays.asList(
      gas("vessel", "Закрита посудина з газом"), gas("piston", "Циліндр із поршнем"),
      solid("solid", "Теплоємне тіло", 1000), solid("water", "Вода без фазових переходів", 4200),
      new ObjectSpec("heater", "Нагрівач", "Теплообмін", "Q+",
          "З’єднайте з газом або теплоємним тілом", "потужність нагрівання теплота",
          Collections.singletonList(p("power", "Потужність", "Вт", 0, 10000, 100, 10)),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
              ObjectSpec.Capability.LOCK)),
      new ObjectSpec("cooler", "Охолоджувач", "Теплообмін", "Q−",
          "Відбирає теплоту з під’єднаного тіла", "потужність охолодження",
          Collections.singletonList(p("power", "Потужність (відбір −)", "Вт", -10000, 0, -100, 10)),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
              ObjectSpec.Capability.LOCK)),
      new ObjectSpec("thermometer", "Термометр", "Прилади", "T", "Під’єднайте до газу чи тіла",
          "термометр температура", Collections.emptyList(),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
              ObjectSpec.Capability.LOCK)),
      new ObjectSpec("manometer", "Манометр", "Прилади", "p", "Під’єднайте до ідеального газу",
          "манометр тиск", Collections.emptyList(),
          EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
              ObjectSpec.Capability.LOCK))));
  public static ObjectSpec spec(String id) {
    for (int catalogIndex = 0; catalogIndex < CATALOG.size(); catalogIndex++) {
      ObjectSpec s = CATALOG.get(catalogIndex);
      if (s.typeId.equals(id))
        return s;
    }
    throw new IllegalArgumentException("Невідомий тепловий об’єкт");
  }
  public static boolean gas(SceneObject o) {
    return o.typeId.equals("vessel") || o.typeId.equals("piston");
  }
  public static boolean solid(SceneObject o) {
    return o.typeId.equals("solid") || o.typeId.equals("water");
  }
  public static boolean supply(SceneObject o) {
    return o.typeId.equals("heater") || o.typeId.equals("cooler");
  }
  public static boolean canConnect(SceneObject a, SceneObject b) {
    if (a.id.equals(b.id))
      return false;
    if (solid(a) && solid(b))
      return true;
    if (supply(a) || a.typeId.equals("thermometer"))
      return gas(b) || solid(b);
    if (a.typeId.equals("manometer"))
      return gas(b);
    return false;
  }
  public static SceneObject object(String type, String id, double x, double y, Object... props) {
    Map<String, Object> p = spec(type).defaults();
    for (int i = 0; i < props.length; i += 2) p.put((String) props[i], props[i + 1]);
    return new SceneObject(id, type, x, y, 0, false, p);
  }
  public String id() {
    return "thermal";
  }
  public String title() {
    return "Термодинаміка";
  }
  public String description() {
    return "Ідеальний газ, поршень, нагрівання й тепловий баланс";
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public String help() {
    return "pV=nRT, ΔU=Q−A. Q>0 — теплота в газ; A>0 — робота газу. Нагрівач і охолоджувач треба "
        + "з’єднати з тілом. Для жорсткої посудини A=0, Q=nCvΔT. Вільний поршень обчислює "
        + "кінцеву рівновагу за сталого зовнішнього тиску; його інерція не моделюється. "
        + "Термостат тримає T: сумарна теплота газу компенсує роботу, надлишок потужності "
        + "відводиться до термостата. Ручне редагування T,V,n задає новий початковий стан та "
        + "обнуляє Q,A,ΔU. Частинки — лише ілюстрація, не кількісна молекулярна динаміка. "
        + "Теплові тіла однорідні; контакт G дає точний двотільний теплообмін без втрат. Вода "
        + "має сталу навчальну c=4200; замерзання, кипіння, лід і дифузія не моделюються. "
        + "Температура зберігається в К; інспектор дозволяє °C.";
  }
  private Preset preset(String id, String title, String goal, String expected, Scene scene) {
    return new Preset(id, title, goal,
        Arrays.asList("Змініть один параметр у властивостях.",
            "Запустіть дослід або пересуньте ручку поршня.",
            "Порівняйте покази й графіки з формулою."),
        expected, scene);
  }
  public List<Preset> presets() {
    return Arrays.asList(
        preset("boyle", "Закон Бойля—Маріотта", "Перевірити pV=const за сталої T",
            "За T=300 К подвоєння V зменшує p удвічі.",
            new Scene(Arrays.asList(object("piston", "gas", .65, 1.0, "thermostat", true),
                          object("manometer", "gauge", 1.1, .6),
                          object("thermometer", "thermometer", .25, .7)),
                Arrays.asList(new Scene.Connection("pressure", "gauge", "probe", "gas", "probe"),
                    new Scene.Connection("temperature", "thermometer", "probe", "gas", "probe")),
                Collections.emptyMap())),
        preset("isochoric", "Ізохорне нагрівання", "Перевірити Q=nCvΔT та A=0",
            "За незмінного V тиск пропорційний абсолютній T.",
            new Scene(Arrays.asList(object("vessel", "gas", .65, 1.0),
                          object("heater", "heater", .65, 1.2),
                          object("thermometer", "thermometer", .25, .7)),
                Arrays.asList(new Scene.Connection("heat", "heater", "heat", "gas", "heat"),
                    new Scene.Connection("thermometer", "thermometer", "probe", "gas", "probe")),
                Collections.emptyMap())),
        preset("equilibrium", "Теплова рівновага", "Порівняти температури двох тіл без втрат",
            "За однакових теплоємностей 20°C і 80°C дають 50°C.",
            new Scene(
                Arrays.asList(
                    object("solid", "cold", .55, .75, "temperature", 293.15, "conductance", 1000.0),
                    object("solid", "hot", 1.2, .75, "temperature", 353.15, "conductance", 1000.0)),
                Collections.singletonList(
                    new Scene.Connection("thermal", "cold", "heat", "hot", "heat")),
                Collections.emptyMap())));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene scene) {
      if (scene.objects.size() > 40)
        throw new IllegalArgumentException("До 40 теплових об’єктів");
      for (SceneObject o : scene.objects) {
        ObjectSpec s = spec(o.typeId);
        if (o.properties.size() != s.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : s.properties) p.validate(o.properties.get(p.id));
        if (o.typeId.equals("vessel") && (Boolean) o.properties.get("freePiston"))
          throw new IllegalArgumentException("Вільний поршень доступний лише для циліндра");
      }
      Set<String> edges = new HashSet<>();
      for (Scene.Connection c : scene.connections) {
        SceneObject a = scene.object(c.fromId), b = scene.object(c.toId);
        String key = a.id.compareTo(b.id) < 0 ? a.id + "/" + b.id : b.id + "/" + a.id;
        if (!canConnect(a, b) || !edges.add(key))
          throw new IllegalArgumentException("Несумісний або повторний тепловий зв’язок");
      }
    }
    protected void onSceneChanged(Scene previous, Scene current) {
      List<SceneObject> objects = new ArrayList<>(current.objects);
      boolean modified = current.state.containsKey("stopped");
      for (int i = 0; i < objects.size(); i++) {
        SceneObject now = objects.get(i), before = null;
        for (SceneObject old : previous.objects)
          if (old.id.equals(now.id)) {
            before = old;
            break;
          }
        if (before == null || !now.properties.containsKey("temperature"))
          continue;
        boolean reset = now.number("temperature") != before.number("temperature");
        if (gas(now))
          reset |= now.number("volume") != before.number("volume")
              || now.number("n") != before.number("n") || now.number("cv") != before.number("cv");
        if (solid(now))
          reset |= now.number("mass") != before.number("mass")
              || now.number("specificHeat") != before.number("specificHeat");
        if (reset && now.number("Q") == before.number("Q")) {
          SceneObject clean = now.property("Q", 0.0);
          if (gas(now))
            clean = clean.property("A", 0.0).property("deltaU", 0.0);
          objects.set(i, clean);
          modified = true;
        }
      }
      if (modified) {
        Map<String, Double> state = new LinkedHashMap<>(current.state);
        state.remove("stopped");
        publish(new Scene(objects, current.connections, state));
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
      List<SceneObject> next = new ArrayList<>(scene.objects);
      try {
        for (int i = 0; i < next.size(); i++) {
          SceneObject o = next.get(i);
          if (!gas(o) && !solid(o))
            continue;
          double power = 0;
          for (Scene.Connection c : scene.connections)
            if (c.toId.equals(o.id)) {
              SceneObject source = scene.object(c.fromId);
              if (supply(source))
                power += source.number("power");
            }
          if (solid(o)) {
            if ((Boolean) o.properties.get("isolated"))
              continue;
            double q = power * dt,
                   t = o.number("temperature") + q / (o.number("mass") * o.number("specificHeat"));
            next.set(i, o.property("temperature", t).property("Q", o.number("Q") + q));
          } else {
            Thermodynamics.GasStep result =
                Thermodynamics.heatGas(o.number("n"), o.number("temperature"), o.number("volume"),
                    o.number("cv"), power, dt, (Boolean) o.properties.get("freePiston"),
                    (Boolean) o.properties.get("thermostat"), o.number("pressureExternal"));
            next.set(i,
                o.property("temperature", result.temperature)
                    .property("volume", result.volume)
                    .property("Q", o.number("Q") + result.heat)
                    .property("A", o.number("A") + result.work)
                    .property("deltaU", o.number("deltaU") + result.deltaU));
          }
        }
        for (Scene.Connection c : scene.connections) {
          int ai = index(next, c.fromId), bi = index(next, c.toId);
          SceneObject a = next.get(ai), b = next.get(bi);
          if (!solid(a) || !solid(b) || (Boolean) a.properties.get("isolated")
              || (Boolean) b.properties.get("isolated"))
            continue;
          double ca = a.number("mass") * a.number("specificHeat"),
                 cb = b.number("mass") * b.number("specificHeat"),
                 g = Math.min(a.number("conductance"), b.number("conductance")),
                 q = Thermodynamics.exchangedHeat(
                     ca, a.number("temperature"), cb, b.number("temperature"), g, dt);
          next.set(ai,
              a.property("temperature", a.number("temperature") + q / ca)
                  .property("Q", a.number("Q") + q));
          next.set(bi,
              b.property("temperature", b.number("temperature") - q / cb)
                  .property("Q", b.number("Q") - q));
        }
        Map<String, Double> state = new LinkedHashMap<>(scene.state);
        Double time = state.get("time");
        state.put("time", (time == null ? 0 : time) + dt);
        publish(new Scene(next, scene.connections, state));
      } catch (IllegalArgumentException ex) {
        Map<String, Double> state = new LinkedHashMap<>(scene.state);
        state.put("stopped", 1.0);
        publish(new Scene(scene.objects, scene.connections, state));
      }
    }
    private int index(List<SceneObject> objects, String id) {
      for (int i = 0; i < objects.size(); i++)
        if (objects.get(i).id.equals(id))
          return i;
      throw new IllegalArgumentException("Object");
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      if (gas(o))
        return Arrays.asList(
            new Measurement("Тиск p",
                Thermodynamics.pressure(o.number("n"), o.number("temperature"), o.number("volume")),
                "Па"),
            new Measurement("Температура", o.number("temperature"), "К"),
            new Measurement("Теплота Q", o.number("Q"), "Дж"),
            new Measurement("Робота A", o.number("A"), "Дж"),
            new Measurement("ΔU", o.number("deltaU"), "Дж"),
            new Measurement(
                "Залишок ΔU−Q+A", o.number("deltaU") - o.number("Q") + o.number("A"), "Дж"));
      if (solid(o))
        return Arrays.asList(new Measurement("Температура", o.number("temperature"), "К"),
            new Measurement("Температура", o.number("temperature") - 273.15, "°C"),
            new Measurement("Теплота Q", o.number("Q"), "Дж"));
      if (supply(o))
        return Collections.singletonList(new Measurement("Потужність", o.number("power"), "Вт"));
      for (Scene.Connection c : scene().connections)
        if (c.fromId.equals(o.id)) {
          SceneObject target = scene().object(c.toId);
          return Collections.singletonList(
              new Measurement(o.typeId.equals("manometer") ? "Тиск" : "Температура",
                  o.typeId.equals("manometer")
                      ? Thermodynamics.pressure(target.number("n"), target.number("temperature"),
                            target.number("volume"))
                      : target.number("temperature"),
                  o.typeId.equals("manometer") ? "Па" : "К"));
        }
      return Collections.emptyList();
    }
    public List<String> diagnostics() {
      return Collections.singletonList(scene().state.containsKey("stopped")
              ? "Досягнуто межі T або V: модель зупинено. Змініть параметри чи скиньте."
              : "Ідеальний газ та рівноважний поршень. Частинки — ілюстрація, не молекулярна "
                  + "динаміка.");
    }
  }
}
