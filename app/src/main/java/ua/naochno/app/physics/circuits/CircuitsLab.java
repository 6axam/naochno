package ua.naochno.app.physics.circuits;

import java.util.*;
import ua.naochno.app.physics.core.*;

public final class CircuitsLab implements PhysicsLab {
  private static PropertySpec number(
      String id, String label, String unit, double min, double max, double def, double step) {
    return new PropertySpec(id, label, unit, min, max, def, step, 1, true);
  }
  private static ObjectSpec spec(String id, String label, String category, String symbol,
      String description, PropertySpec... properties) {
    return new ObjectSpec(id, label, category, symbol, description, id + " електрика коло струм",
        Arrays.asList(properties), EnumSet.allOf(ObjectSpec.Capability.class));
  }
  public static final List<ObjectSpec> OBJECTS = Collections.unmodifiableList(Arrays.asList(
      spec("source", "Джерело DC", "Джерела", "U", "Постійна напруга та внутрішній опір",
          number("voltage", "Напруга", "В", -48, 48, 9, 1),
          number("internal", "Внутрішній опір", "Ом", 0, 1000, .1, .1)),
      spec("resistor", "Резистор", "Пасивні", "R", "Лінійний опір",
          number("resistance", "Опір", "Ом", .001, 1e8, 100, 10)),
      spec("rheostat", "Реостат", "Пасивні", "R↗", "Регульований лінійний опір",
          number("resistance", "Опір", "Ом", .001, 1e8, 100, 10)),
      spec("capacitor", "Конденсатор", "Пасивні", "C", "У режимі DC — розімкнена гілка",
          number("resistance", "Опір витоку DC", "Ом", 1e6, 1e12, 1e12, 1e6)),
      spec("inductor", "Котушка DC", "Пасивні", "L",
          "DC: лише опір обмотки, без перехідного процесу",
          number("resistance", "Опір обмотки", "Ом", .001, 1e6, 1, 1)),
      spec("switch", "Ключ", "Комутація", "S", "Замкнути або розімкнути гілку",
          number("resistance", "Опір контакту", "Ом", .001, 100, .01, .01),
          new PropertySpec("closed", "Замкнено", true)),
      spec("lamp", "Лампа", "Навантаження", "⊗", "Стале R; світіння за обчисленою потужністю",
          number("resistance", "Сталий опір", "Ом", .1, 1e6, 100, 10)),
      spec("laser", "Лазер з живленням", "Джерела світла", "→", "Випромінює вузький пучок, коли через нього тече струм.",
          number("resistance", "Сталий опір", "Ом", .1, 1e6, 100, 10)),
      spec("flashlight", "Ліхтарик з живленням", "Джерела світла", "◁", "Випромінює конус світла, коли через нього тече струм.",
          number("resistance", "Сталий опір", "Ом", .1, 1e6, 100, 10)),
      spec("ammeter", "Амперметр", "Прилади", "A", "Вмикати послідовно; скінченний власний опір",
          number("resistance", "Власний опір", "Ом", .001, 1000, .01, .01)),
      spec("voltmeter", "Вольтметр", "Прилади", "V", "Вмикати паралельно; скінченний вхідний опір",
          number("resistance", "Вхідний опір", "Ом", 1e3, 1e10, 1e7, 1e6)),
      spec("junction", "Вузол", "З’єднання", "●", "Електричне з’єднання лише через явні проводи"),
      spec("ground", "Земля", "З’єднання", "⏚", "Відлік потенціалу підмережі")));
  public static ObjectSpec specification(String id) {
    for (ObjectSpec s : OBJECTS)
      if (s.typeId.equals(id))
        return s;
    throw new IllegalArgumentException("Невідомий компонент");
  }
  public static SceneObject object(String id, String type, double x, double y) {
    return new SceneObject(id, type, x, y, 0, false, specification(type).defaults());
  }
  public static Scene wire(Scene scene, String id, String a, String ap, String b, String bp) {
    List<Scene.Connection> links = new ArrayList<>(scene.connections);
    links.add(new Scene.Connection(id, a, ap, b, bp));
    return new Scene(scene.objects, links, scene.state);
  }
  public String id() {
    return "circuits";
  }
  public String title() {
    return "Електричні кола";
  }
  public String description() {
    return "Конструктор DC-схем, закон Ома та вимірювання U/I/P";
  }
  public String help() {
    return "Точки показують рух зарядів під час запуску досліду; напрям і видимість змінюються в меню «Ще → Показати». "
        + "Провід: торкніться двох виводів або перетягніть від одного до іншого. "
        + "На лампі сині точки 1 і 2 — два контакти; під’єднайте обидва до кола. Порожні taps "
        + "задають кути маршруту. Перетин без вузла не з’єднує кола. Інструмент «Вузол» створює "
        + "T-з’єднання на сегменті. Поворот 90° — у властивостях. Амперметр вмикайте "
        + "послідовно, вольтметр паралельно. MNA DC; кожна незалежна мережа має власний нуль. "
        + "Лампа має сталий опір. C розімкнений у DC; L має лише опір обмотки. AC, перехідні "
        + "процеси, діоди, транзистори та осцилограф не моделюються.";
  }
  public List<ObjectSpec> catalog() {
    return OBJECTS;
  }
  private Scene basic() {
    Scene s = Scene.empty()
                  .add(object("U1", "source", .6, .9)
                          .transform(.6, .9, Math.PI / 2)
                          .property("internal", 0))
                  .add(object("R1", "resistor", 1.9, .9).transform(1.9, .9, Math.PI / 2));
    return wire(wire(s, "w1", "U1", "a", "R1", "a"), "w2", "U1", "b", "R1", "b");
  }
  public List<Preset> presets() {
    Scene ohm = basic(),
          series = Scene.empty()
                       .add(object("U1", "source", .5, .85)
                               .transform(.5, .85, Math.PI / 2)
                               .property("internal", 0))
                       .add(object("R1", "resistor", 1.5, .55))
                       .add(object("R2", "resistor", 2.5, .85)
                               .transform(2.5, .85, Math.PI / 2)
                               .property("resistance", 200));
    series = wire(wire(wire(series, "w1", "U1", "a", "R1", "a"), "w2", "R1", "b", "R2", "a"), "w3",
        "R2", "b", "U1", "b");
    Scene parallel = basic().add(object("R2", "resistor", 2.8, .9).transform(2.8, .9, Math.PI / 2));
    parallel = wire(wire(parallel, "w3", "R1", "a", "R2", "a"), "w4", "R1", "b", "R2", "b");
    Scene shorted = Scene.empty().add(object("U1", "source", 1, .8).property("internal", 1));
    shorted = wire(shorted, "short", "U1", "a", "U1", "b");
    return Arrays.asList(
        preset("ohm", "Закон Ома", "Виміряти I за U=9 В та R=100 Ом", "Змініть опір на 200 Ом.",
            "Порівняйте силу струму.", "I=U/R: 90 мА → 45 мА.", ohm),
        preset("series", "Послідовне з’єднання", "Порівняти струм у двох резисторах",
            "Виміряйте струми R1 та R2.", "Змініть один опір.",
            "9 В/(100+200) Ом = 30 мА в обох гілках.", series),
        preset("parallel", "Паралельне з’єднання", "Перевірити суму струмів",
            "Порівняйте струм джерела й гілок.", "Змініть R2.",
            "За 100/100 Ом: кожна гілка 90 мА; джерело 180 мА.", parallel),
        preset("short", "Коротке замикання", "Побачити роль внутрішнього опору",
            "Виміряйте струм джерела.", "Змініть внутрішній опір на 2 Ом.",
            "При 9 В і 1 Ом струм 9 А; при 2 Ом — 4,5 А.", shorted),
        preset("divider", "Подільник напруги", "Порівняти падіння напруги",
            "Виміряйте U на R1 та R2.", "Змініть R2 до 100 Ом.",
            "Для 100/200 Ом напруги 3 В і 6 В; для однакових — по 4,5 В.", series));
  }
  private Preset preset(String id, String title, String goal, String step1, String step2,
      String expected, Scene scene) {
    return new Preset(id, title, goal, Arrays.asList(step1, step2), expected, scene);
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    public boolean timeDependent() { return true; }
    private Scene solved;
    private CircuitSolver.Result result;
    public CircuitSolver.Result result() {
      if (solved != scene()) {
        result = new CircuitSolver().solve(scene());
        solved = scene();
      }
      return result;
    }
    protected void validate(Scene scene) {
      if (scene.objects.size() > 60)
        throw new IllegalArgumentException("Максимум 60 компонентів DC");
      for (SceneObject o : scene.objects) {
        ObjectSpec s = specification(o.typeId);
        if (o.properties.size() != s.properties.size())
          throw new IllegalArgumentException("Невідомі параметри");
        for (PropertySpec p : s.properties) p.validate(o.properties.get(p.id));
      }
      for (Scene.Connection c : scene.connections) {
        validPin(scene.object(c.fromId), c.fromPort);
        validPin(scene.object(c.toId), c.toPort);
      }
    }
    private void validPin(SceneObject o, String p) {
      if (!p.equals("a") && (!p.equals("b") || CircuitSolver.onePin(o)))
        throw new IllegalArgumentException("Невідомий вивід");
    }
    public List<Measurement> measurements(String id) {
      CircuitSolver.Reading r = result().readings.get(id);
      if (r == null)
        return Collections.emptyList();
      return Arrays.asList(new Measurement("U", r.voltage, "В"),
          new Measurement("I (a → b)", r.current, "А"), new Measurement("P", r.power, "Вт"));
    }
    public List<String> diagnostics() {
      return result().diagnostics;
    }
  }
}
