package ua.naochno.app.physics.measurement;
import java.util.*;
import ua.naochno.app.physics.core.*;
public final class MeasurementLab implements PhysicsLab {
  public static final String ID = "measurement";
  private static PropertySpec p(String id, String label, String unit, double lo, double hi,
      double def, double step, double factor) {
    return new PropertySpec(id, label, unit, lo, hi, def, step, factor, true);
  }
  private static List<PropertySpec> instrument(
      double division, double error, String unit, double factor) {
    return new ArrayList<>(Arrays.asList(p("division", "Ціна поділки", unit, division / 10,
                                             division * 10, division, division, factor),
        p("error", "Межа умовної випадкової похибки", unit, 0, error, error / 2, error / 10,
            factor),
        p("seed", "Seed", "", 1, 1000000, 12345, 1, 1)));
  }
  private static ObjectSpec instrument(String id, String name, String symbol, String purpose,
      List<PropertySpec> props, boolean rotate) {
    EnumSet<ObjectSpec.Capability> caps = EnumSet.of(
        ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE, ObjectSpec.Capability.LOCK);
    if (rotate)
      caps.add(ObjectSpec.Capability.ROTATE);
    return new ObjectSpec(
        id, name, "Прилади", symbol, purpose, "вимірювання instrument", props, caps);
  }
  private static ObjectSpec ruler() {
    List<PropertySpec> p = instrument(.001, .002, "мм", 1000);
    p.add(p("range", "Довжина шкали", "см", .1, .3, .2, .01, 100));
    return instrument("ruler", "Лінійка", "ℓ", "Прикладіть паралельно до тіла", p, true);
  }
  private static ObjectSpec caliper() {
    List<PropertySpec> p = instrument(.0001, .0002, "мм", 1000);
    p.add(p("opening", "Розкриття губок", "мм", .001, .2, .08, .0001, 1000));
    return instrument(
        "caliper", "Штангенциркуль", "ℓ", "Перемістіть губку до контакту з тілом", p, true);
  }
  private static ObjectSpec cylinder() {
    List<PropertySpec> p = instrument(1e-6, 2e-6, "мл", 1e6);
    p.add(p("base-volume", "Початковий об’єм води", "мл", 10e-6, 75e-6, 50e-6, 5e-6, 1e6));
    return instrument(
        "cylinder", "Мензурка", "V", "Повне занурення: Vтіла = Vпісля − Vдо", p, false);
  }
  public static final ObjectSpec RULER = ruler(), CALIPER = caliper(), CYLINDER = cylinder(),
                                 BALANCE = instrument("balance", "Терези", "m",
                                     "Помістіть тіло на шальку; тара обнулена",
                                     instrument(.001, .002, "г", 1000), false);
  private static ObjectSpec sample(String id, String name, List<PropertySpec> props) {
    return new ObjectSpec(id, name, "Зразки", "□", "Внутрішні значення приховані до «Перевірити»",
        "тіло густина зразок", props,
        EnumSet.of(ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE,
            ObjectSpec.Capability.ROTATE, ObjectSpec.Capability.LOCK));
  }
  private static PropertySpec mass() {
    return p("mass", "Внутрішня маса", "г", .001, .5, .05, .001, 1000);
  }
  public static final ObjectSpec BLOCK = sample("block", "Брусок",
      Arrays.asList(p("length", "Внутрішня довжина", "мм", .005, .15, .08, .001, 1000),
          p("width", "Внутрішня ширина", "мм", .005, .05, .025, .001, 1000),
          p("depth", "Внутрішня товщина", "мм", .001, .05, .0125, .001, 1000), mass()));
  public static final ObjectSpec SPHERE = sample("sphere", "Куля",
      Arrays.asList(p("radius", "Внутрішній радіус", "мм", .005, .025, .015, .001, 1000), mass()));
  public static final ObjectSpec IRREGULAR = sample("irregular", "Нерегулярне тіло",
      Arrays.asList(p("length", "Габарит для вимірювання", "мм", .01, .1, .03, .001, 1000),
          p("volume", "Внутрішній об’єм", "мл", 1e-6, 50e-6, 25e-6, 1e-6, 1e6), mass()));
  public static final ObjectSpec LIQUID = sample("liquid", "Рідина",
      Arrays.asList(p("length", "Габарит тари", "мм", .01, .05, .03, .001, 1000),
          p("volume", "Внутрішній об’єм", "мл", 1e-6, 50e-6, 25e-6, 1e-6, 1e6), mass()));
  private static final List<ObjectSpec> CATALOG = Collections.unmodifiableList(
      Arrays.asList(RULER, CALIPER, CYLINDER, BALANCE, BLOCK, SPHERE, IRREGULAR, LIQUID));
  public String id() {
    return ID;
  }
  public String title() {
    return "Вимірювання та похибки";
  }
  public String description() {
    return "Лінійка, губки, терези, витіснений об’єм і густина";
  }
  public double metresPerWorldUnit() {
    return .1;
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public String help() {
    return "Прикладіть лінійку паралельно тілу, з обома кінцями над шкалою. Губки штангенциркуля "
        + "сумістіть із кінцями тіла; праву губку можна тягнути. На терези помістіть тіло над "
        + "шалькою. У мензурку занурте тіло повністю; V=Vпісля−Vдо, місткість 100 мл. Запис "
        + "вимірювання створює рядок таблиці та зв’язок із приладом. Дані зберігаються після "
        + "перенесення тіла до іншого приладу; виберіть тіло для густини ρ=m/V. Внутрішні точні "
        + "значення приховані до «Перевірити». Випадкова похибка обмежена заданою межею й "
        + "відтворюється seed. Метод: середнє арифметичне, Δ=max(піврозмах, ціна поділки/2+межа "
        + "шуму); для різниці двох відліків — ціна поділки+дві межі шуму. Відносна Δ/|середнє|. "
        + "Рідина — умовна порція без тари, що додає свій об’єм у мензурку. Мензурка калібрована "
        + "площею 0,001 м²; тіло тримається зануреним, плавання й меніск "
        + "не моделюються. Секундомір і термометр не ввімкнені без окремих моделей.";
  }
  public static ObjectSpec type(String id) {
    for (int i = 0; i < CATALOG.size(); i++)
      if (CATALOG.get(i).typeId.equals(id))
        return CATALOG.get(i);
    throw new IllegalArgumentException("Невідомий вимірювальний об’єкт");
  }
  private static SceneObject o(String id, ObjectSpec spec, double x, double y) {
    Map<String, Object> props = spec.defaults();
    if (!spec.category.equals("Зразки"))
      props.put("error", 0.0);
    return new SceneObject(id, spec.typeId, x, y, 0, false, props);
  }
  public List<Preset> presets() {
    return Arrays.asList(
        new Preset("division", "Ціна поділки", "Порівняти грубу та точну шкали",
            Arrays.asList("Запишіть довжину бруска лінійкою.", "Змініть ціну поділки та повторіть.",
                "Скористайтеся «Перевірити» для порівняння з внутрішньою довжиною."),
            "Менша ціна поділки зменшує межу інструментальної похибки.",
            Scene.empty().add(o("body", BLOCK, .08, .08)).add(o("ruler", RULER, .02, .1))),
        new Preset("displacement", "Об’єм нерегулярного тіла",
            "Визначити об’єм через різницю рівнів",
            Arrays.asList("Оберіть мензурку з повністю зануреним тілом.",
                "Порівняйте Vдо=50 мл та Vпісля=75 мл.", "Запишіть різницю об’ємів."),
            "25 мл = 25 см³ = 0,000025 м³.",
            Scene.empty()
                .add(o("cylinder", CYLINDER, .15, .13))
                .add(o("body", IRREGULAR, .15, .1125))),
        new Preset("density", "Визначення густини", "Поєднати виміряні масу та об’єм",
            Arrays.asList("Запишіть масу тіла на терезах.",
                "Перенесіть тіло до мензурки: x≈18 см, y≈11,25 см; запишіть об’єм.",
                "Оберіть тіло й порівняйте обчислену густину з «Перевірити»."),
            "50 г / 25 см³ = 2000 кг/м³; густина ґрунтується на відліках, а не прихованій "
                + "відповіді.",
            Scene.empty()
                .add(o("balance", BALANCE, .07, .105))
                .add(o("body", IRREGULAR, .07, .08))
                .add(o("cylinder", CYLINDER, .18, .13))),
        new Preset("repeats", "Повторні вимірювання", "Оцінити середнє й похибку",
            Arrays.asList("Оберіть терези та задайте межу випадкової похибки 2 г.",
                "Запишіть 5–10 вимірювань із тим самим seed.",
                "Оберіть тіло й порівняйте середнє, піврозмах та відносну похибку."),
            "Розкид не розкриває точну масу; Δ — зазначена консервативна навчальна оцінка.",
            Scene.empty().add(o("balance", BALANCE, .1, .105)).add(o("body", BLOCK, .1, .08))));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene s) {
      if (s.objects.size() > 24 || s.connections.size() > 100)
        throw new IllegalArgumentException("До 24 об’єктів і 100 вимірювань");
      for (SceneObject o : s.objects) {
        if (o.id.contains("/"))
          throw new IllegalArgumentException("Неприпустимий ID");
        ObjectSpec spec = type(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
        if (!MeasurementModel.sample(o) && o.number("seed") != Math.rint(o.number("seed")))
          throw new IllegalArgumentException("Цілий seed");
      }
      for (Scene.Connection link : s.connections) {
        SceneObject sample = s.object(link.fromId), instrument = s.object(link.toId);
        if (!MeasurementModel.sample(sample) || MeasurementModel.sample(instrument)
            || !(link.fromPort.equals("mass") || link.fromPort.equals("volume")
                || link.fromPort.equals("length"))
            || !link.toPort.equals("reading"))
          throw new IllegalArgumentException("Неприпустимий запис вимірювання");
        if (!s.state.containsKey(link.id + "/value")
            || !s.state.containsKey(link.id + "/uncertainty")
            || !s.state.containsKey(link.id + "/config"))
          throw new IllegalArgumentException("Запис без даних");
        double value = s.state.get(link.id + "/value"),
               uncertainty = s.state.get(link.id + "/uncertainty");
        if (value > 1 || (value > 0 && value < 1e-12) || uncertainty > 1)
          throw new IllegalArgumentException("Запис поза діапазоном");
      }
      for (Map.Entry<String, Double> e : s.state.entrySet())
        if (!e.getKey().endsWith("/config") && e.getValue() < 0)
          throw new IllegalArgumentException("Від’ємний відлік або лічильник");
    }
    protected void onSceneChanged(Scene previous, Scene current) {
      Map<String, Double> state = new LinkedHashMap<>();
      List<Scene.Connection> links = new ArrayList<>();
      for (Scene.Connection link : current.connections) {
        Double config = current.state.get(link.id + "/config");
        SceneObject sample = current.object(link.fromId);
        if (config != null && config.intValue() == Objects.hash(sample.typeId, sample.properties)) {
          links.add(link);
          state.put(link.id + "/value", current.state.get(link.id + "/value"));
          state.put(link.id + "/uncertainty", current.state.get(link.id + "/uncertainty"));
          state.put(link.id + "/config", config);
        }
      }
      for (SceneObject o : current.objects)
        if (!MeasurementModel.sample(o)) {
          Double seed = current.state.get("seed/" + o.id),
                 count = current.state.get("reads/" + o.id);
          if (seed != null && seed == o.number("seed") && count != null) {
            state.put("reads/" + o.id, count);
            state.put("seed/" + o.id, seed);
          }
        }
      if (!state.equals(current.state) || links.size() != current.connections.size())
        publish(new Scene(current.objects, links, state));
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      List<Measurement> result = new ArrayList<>();
      if (!MeasurementModel.sample(o)) {
        MeasurementModel.Reading reading = MeasurementModel.read(scene(), o);
        if (!reading.valid)
          return result;
        double factor = reading.quantity.equals("mass") ? 1000
            : reading.quantity.equals("volume")         ? 1e6
                                                        : 1000;
        String unit = reading.quantity.equals("mass") ? "г"
            : reading.quantity.equals("volume")       ? "мл"
                                                      : "мм";
        if (reading.quantity.equals("volume")) {
          result.add(new Measurement("Відлік до", reading.initial * factor, unit));
          result.add(new Measurement("Відлік після", reading.finalValue * factor, unit));
        }
        result.add(new Measurement("Відлік", reading.value * factor, unit));
        result.add(new Measurement("Межа похибки", reading.uncertainty * factor, unit));
        return result;
      }
      for (String quantity : Arrays.asList("length", "mass", "volume")) {
        MeasurementModel.Summary summary = MeasurementModel.summary(scene(), id, quantity);
        if (summary.count == 0)
          continue;
        double factor = quantity.equals("mass") ? 1000 : quantity.equals("volume") ? 1e6 : 1000;
        String unit = quantity.equals("mass") ? "г" : quantity.equals("volume") ? "мл" : "мм";
        result.add(new Measurement("Середнє " + quantity, summary.mean * factor, unit));
        result.add(
            new Measurement("Абсолютна похибка " + quantity, summary.absolute * factor, unit));
        if (summary.mean != 0)
          result.add(new Measurement("Відносна похибка " + quantity, summary.relative, "%"));
      }
      MeasurementModel.Summary mass = MeasurementModel.summary(scene(), id, "mass"),
                               volume = MeasurementModel.summary(scene(), id, "volume");
      if (mass.count > 0 && volume.count > 0 && volume.mean > 0) {
        double density = MeasurementModel.density(mass.mean, volume.mean);
        result.add(new Measurement("Густина з відліків", density, "кг/м³"));
        if (mass.mean > 0)
          result.add(new Measurement("Оцінка похибки густини",
              density * (mass.absolute / mass.mean + volume.absolute / volume.mean), "кг/м³"));
      }
      return result;
    }
  }
}
