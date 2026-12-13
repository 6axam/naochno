package ua.naochno.app.physics.optics;
import java.util.*;
import ua.naochno.app.physics.core.*;
public final class OpticsLab implements PhysicsLab {
  private static PropertySpec n(String id, String label, String unit, double min, double max,
      double def, double step, double factor) {
    return new PropertySpec(id, label, unit, min, max, def, step, factor, true);
  }
  private static ObjectSpec spec(
      String id, String label, String cat, String symbol, String info, PropertySpec... props) {
    return new ObjectSpec(id, label, cat, symbol, info, id + " світло промінь оптика",
        Arrays.asList(props), EnumSet.allOf(ObjectSpec.Capability.class));
  }
  private static PropertySpec[] source() { return source(15); }
  private static PropertySpec[] source(int rays) {
    return new PropertySpec[] {new PropertySpec("enabled", "Увімкнено", true),
        n("rays", "Кількість променів", "", 3, 64, rays, 1, 1),
        n("brightness", "Відносна яскравість", "", .1, 1, .7, .1, 1),
        n("wavelength", "Довжина хвилі", "нм", 380e-9, 750e-9, 550e-9, 10e-9, 1e9),
        n("spread", "Кут пучка", "°", .01, Math.PI / 2, .45, .05, 180 / Math.PI),
        n("width", "Ширина пучка", "см", .005, 1, .03, .005, 100)};
  }
  public static final List<ObjectSpec> OBJECTS = Collections.unmodifiableList(Arrays.asList(
      spec("bulb", "Лампа", "Джерела світла", "☼", "Промені розходяться від нитки", source()),
      spec("point", "Точкове джерело", "Джерела світла", "•", "Випромінювання в усіх напрямках",
          source()),
      spec("flashlight", "Ліхтарик", "Джерела світла", "◁", "Джерело спрямованого конуса світла.", source(3)),
      spec("laser", "Лазер", "Джерела світла", "→", "Вузький пучок", source()),
      spec("beam", "Паралельний пучок", "Джерела світла", "⇉", "Паралельні промені різної висоти",
          source(5)),
      spec("arrow", "Предмет-стрілка", "Предмети", "↑", "Предмет для побудови зображення",
          n("height", "Висота", "см", .005, 1, .03, .005, 100)),
      spec("converging", "Збиральна лінза", "Лінзи", "↕", "Тонка параксіальна лінза",
          n("focal", "Фокусна відстань", "см", .01, 2, .03, .01, 100),
          n("aperture", "Апертура", "см", .005, 2, .03, .005, 100)),
      spec("diverging", "Розсіювальна лінза", "Лінзи", "⋈", "Тонка лінза з від’ємним f",
          n("focal", "Модуль фокусної відстані", "см", .01, 2, .03, .01, 100),
          n("aperture", "Апертура", "см", .005, 2, .03, .005, 100)),
      spec("mirror", "Плоске дзеркало", "Дзеркала", "╱", "Кут відбиття дорівнює куту падіння",
          n("aperture", "Розмір", "см", .005, 2, .03, .005, 100)),
      spec("interface", "Заломлювальна поверхня", "Середовища", "n",
          "Межа повітря і прозорого середовища. Змінює напрям променя за законом Снелліуса; показник заломлення можна налаштувати.",
          n("index", "Показник заломлення", "", 1, 2.5, 1.5, .05, 1),
          n("aperture", "Розмір", "см", .005, 4, .03, .005, 100)),
      spec("plate", "Скляна пластина", "Середовища", "▱", "Дві межі та бічне зміщення",
          n("index", "Показник заломлення", "", 1, 2.5, 1.5, .05, 1),
          n("aperture", "Висота", "см", .005, 2, .03, .005, 100),
          n("width", "Товщина", "см", .001, 1, .015, .005, 100)),
      spec("prism", "Призма", "Середовища", "△", "Спрощена дисперсія Коші",
          n("index", "n за 550 нм", "", 1, 2.5, 1.5, .05, 1),
          n("aperture", "Висота", "см", .005, 2, .03, .005, 100),
          n("width", "Основа", "см", .005, 2, .03, .005, 100)),
      spec("screen", "Матовий екран", "Прилади", "│", "Показує лише фізичні попадання",
          n("aperture", "Висота", "см", .005, 3, .03, .005, 100)),
      spec("obstacle", "Непрозора перешкода", "Предмети", "▮", "Зупиняє промінь",
          n("aperture", "Висота", "см", .005, 3, .03, .005, 100),
          n("width", "Товщина", "см", .001, 1, .005, .001, 100)),
      spec("ruler", "Лінійка", "Прилади", "↔", "Масштабована довжина",
          n("length", "Довжина", "см", .005, 2, .03, .005, 100)),
      spec("protractor", "Транспортир", "Прилади", "∠", "Відлік кутів від нормалі")));
  public static boolean isSource(String type) {
    return type.equals("bulb") || type.equals("point") || type.equals("flashlight")
        || type.equals("laser") || type.equals("beam");
  }
  public static boolean isLens(String type) {
    return type.equals("converging") || type.equals("diverging");
  }
  public static boolean isSurface(String type) {
    return isLens(type) || type.equals("mirror") || type.equals("interface") || type.equals("plate")
        || type.equals("prism") || type.equals("screen") || type.equals("obstacle");
  }
  public static ObjectSpec specification(String id) {
    for (ObjectSpec s : OBJECTS)
      if (s.typeId.equals(id))
        return s;
    throw new IllegalArgumentException("Невідомий оптичний об’єкт");
  }
  public static SceneObject object(String id, String type, double x, double y) {
    return new SceneObject(id, type, x, y, 0, false, specification(type).defaults());
  }
  public String id() {
    return "optics";
  }
  public String title() {
    return "Оптичний стіл";
  }
  public String description() {
    return "Лампи, лазери, лінзи, дзеркала та заломлення";
  }
  public String help() {
    return "Геометрична оптика 2D: найближчі перетини, відбиття, закон Снелліуса і повне внутрішнє "
        + "відбиття. Лінзи тонкі, параксіальні; великі кути неточні. Стрілка — окремий предмет: "
        + "зображення знайдене перетином вихідних променів, уявне — продовженням назад. Лампа "
        + "розсіює світло, ліхтарик дає конус, лазер — вузький пучок. Екран зупиняє лише "
        + "промені, що потрапили на нього. Призма: навчальна модель "
        + "n(λ)=n550+0,004(1/λ²−1/0,55²), λ у мкм. Яскравість і колір умовні; фотометрія, "
        + "дифракція, криві дзеркала та перекриття оптичних середовищ не моделюються. До 256 "
        + "променів і 20 взаємодій на промінь.";
  }
  public List<ObjectSpec> catalog() {
    return OBJECTS;
  }
  private Preset p(
      String id, String title, String goal, String step1, String step2, String expected, Scene s) {
    return new Preset(id, title, goal, Arrays.asList(step1, step2), expected, s);
  }
  public List<Preset> presets() {
    Scene lens = Scene.empty()
                     .add(object("lamp", "bulb", .25, 1.1))
                     .add(object("object", "arrow", .5, .85))
                     .add(object("lens", "converging", 1.5, .85).property("focal", .5))
                     .add(object("screen", "screen", 2.5, .85));
    Scene mirror = Scene.empty()
                       .add(object("lamp", "flashlight", .4, .85))
                       .add(object("mirror", "mirror", 1.5, .85).transform(1.5, .85, -Math.PI / 4));
    Scene snell = Scene.empty()
                      .add(object("laser", "laser", .4, .5).transform(.4, .5, Math.PI / 6))
                      .add(object("glass", "interface", 1.4, 1));
    Scene diverging = Scene.empty()
                          .add(object("object", "arrow", .5, .85))
                          .add(object("lens", "diverging", 1.5, .85).property("focal", .5));
    Scene telescope = Scene.empty()
                          .add(object("beam", "beam", .35, .85))
                          .add(object("objective", "converging", 1.2, .85).property("focal", .6))
                          .add(object("eyepiece", "converging", 2.1, .85).property("focal", .3));
    return Arrays.asList(
        p("lamp-lens", "Лампа та збиральна лінза", "Дослідити зображення при u=2f",
            "Перемістіть стрілку або змініть f.", "Порівняйте зображення з предметом.",
            "При u=2f зображення перевернуте, v=2f, однакового розміру.", lens),
        p("mirror", "Ліхтарик і плоске дзеркало", "Перевірити відбиття", "Поверніть дзеркало.",
            "Порівняйте кути відносно нормалі.", "Кут відбиття дорівнює куту падіння.", mirror),
        p("snell", "Лазер на межі повітря та скла", "Дослідити заломлення", "Змініть показник n.",
            "Поверніть лазер і порівняйте напрямки.", "Для 30° та n=1,5: кут заломлення ≈19,47°.",
            snell),
        p("diverging", "Розсіювальна лінза", "Знайти уявне зображення", "Перемістіть предмет.",
            "Порівняйте пунктирні продовження променів.", "Зображення уявне, пряме та зменшене.",
            diverging),
        p("telescope", "Телескоп", "Порівняти паралельні вхідний і вихідний пучки",
            "Змініть відстань між лінзами.", "Поверніть її до f1+f2=90 см.",
            "За відстані f1+f2 вихідний пучок знову паралельний (параксіально).", telescope));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    private Scene solved;
    private OpticsSolver.Result result;
    public OpticsSolver.Result result() {
      if (solved != scene()) {
        result = new OpticsSolver().trace(scene());
        solved = scene();
      }
      return result;
    }
    protected void validate(Scene s) {
      if (s.objects.size() > 50 || !s.connections.isEmpty())
        throw new IllegalArgumentException("До 50 оптичних об’єктів; проводи не застосовуються");
      for (SceneObject o : s.objects) {
        ObjectSpec spec = specification(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Невідомі параметри");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
      }
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      List<Measurement> m = new ArrayList<>();
      if (o.typeId.equals("screen")) {
        int hits = 0;
        for (OpticsSolver.ScreenHit h : result().hits)
          if (h.id.equals(id))
            hits++;
        m.add(new Measurement("Попадання променів", hits, ""));
      }
      if (isSurface(o.typeId) && !o.typeId.equals("plate") && !o.typeId.equals("prism")) {
        List<OpticsSolver.Segment> segments = result().segments;
        for (int i = 0; i < segments.size(); i++) {
          OpticsSolver.Segment ray = segments.get(i);
          if (!id.equals(ray.hitObject))
            continue;
          double dx = ray.x2 - ray.x1, dy = ray.y2 - ray.y1, len = Math.hypot(dx, dy);
          double cos = Math.abs((dx * Math.cos(o.angle) + dy * Math.sin(o.angle)) / len);
          m.add(new Measurement(
              "Кут падіння до нормалі", Math.toDegrees(Math.acos(Math.min(1, cos))), "°"));
          if (i + 1 < segments.size()) {
            OpticsSolver.Segment out = segments.get(i + 1);
            if (out.sourceId.equals(ray.sourceId)
                && Math.hypot(out.x1 - ray.x2, out.y1 - ray.y2) < 1e-5) {
              dx = out.x2 - out.x1;
              dy = out.y2 - out.y1;
              len = Math.hypot(dx, dy);
              cos = Math.abs((dx * Math.cos(o.angle) + dy * Math.sin(o.angle)) / len);
              m.add(new Measurement(
                  "Кут виходу до нормалі", Math.toDegrees(Math.acos(Math.min(1, cos))), "°"));
            }
          }
          break;
        }
      }
      for (OpticsSolver.Image image : result().images)
        if (image.objectId.equals(id)) {
          m.add(new Measurement(
              image.virtual ? "x уявного зображення" : "x реального зображення", image.x, "м"));
          m.add(new Measurement("y зображення", image.y, "м"));
        }
      return m;
    }
  }
}
