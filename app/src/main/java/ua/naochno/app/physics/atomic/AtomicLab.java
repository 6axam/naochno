package ua.naochno.app.physics.atomic;
import java.util.*;
import ua.naochno.app.physics.core.*;
public final class AtomicLab implements PhysicsLab {
  public static final String ID = "atomic";
  private static PropertySpec p(String id, String label, String unit, double lo, double hi,
      double def, double step, double factor) {
    return new PropertySpec(id, label, unit, lo, hi, def, step, factor, true);
  }
  private static ObjectSpec spec(String id, String name, String category, String symbol,
      String description, List<PropertySpec> properties, boolean rotation) {
    EnumSet<ObjectSpec.Capability> caps = EnumSet.of(
        ObjectSpec.Capability.MOVE, ObjectSpec.Capability.DUPLICATE, ObjectSpec.Capability.LOCK);
    if (rotation)
      caps.add(ObjectSpec.Capability.ROTATE);
    return new ObjectSpec(id, name, category, symbol, description,
        "атом квант photon фотоелемент спектр", properties, caps);
  }
  public static final ObjectSpec LIGHT =
      spec("monochromatic", "Монохроматичне світло", "Джерела", "λ", "Пучок у напрямку стрілки",
          Arrays.asList(p("wavelength", "Довжина хвилі", "нм", 100e-9, 1500e-9, 500e-9, 10e-9, 1e9),
              p("intensity", "Інтенсивність", "Вт/м²", 0, 1000, 100, 10, 1)),
          true);
  public static final ObjectSpec PLATE = spec("metal-plate", "Металева пластина / фотоелемент",
      "Зразки", "e⁻", "Освітлення пучком; ідеальна фотопровідність",
      Arrays.asList(p("work", "Робота виходу", "еВ", .1 * AtomicModel.E, 10 * AtomicModel.E,
                        2 * AtomicModel.E, .1 * AtomicModel.E, 1 / AtomicModel.E),
          p("voltage", "Запиральна напруга", "В", 0, 10, 0, .1, 1)),
      false);
  public static final ObjectSpec HYDROGEN =
      spec("hydrogen", "Атом водню", "Зразки", "H", "Енергетичні рівні та переходи",
          Arrays.asList(p("from", "Початковий рівень n", "", 1, 8, 3, 1, 1),
              p("to", "Кінцевий рівень n", "", 1, 8, 2, 1, 1)),
          false);
  public static final ObjectSpec SPECTROSCOPE = spec("spectroscope", "Спектроскоп", "Прилади", "λ",
      "Спектр найближчого атома водню", Collections.emptyList(), false);
  public static final ObjectSpec DETECTOR = spec("photo-detector", "Детектор електронів", "Прилади",
      "I", "Покази найближчого фотоелемента", Collections.emptyList(), false);
  public static final ObjectSpec LEVELS = spec("energy-levels", "Енергетичні рівні", "Схеми", "E",
      "Діаграма найближчого атома водню", Collections.emptyList(), false);
  private static final List<ObjectSpec> CATALOG = Collections.unmodifiableList(
      Arrays.asList(LIGHT, PLATE, HYDROGEN, SPECTROSCOPE, DETECTOR, LEVELS));
  public String id() {
    return ID;
  }
  public String title() {
    return "Атоми та фотоелектричний ефект";
  }
  public String description() {
    return "Фотоелемент, енергія фотона та спектр водню";
  }
  public List<ObjectSpec> catalog() {
    return CATALOG;
  }
  public String help() {
    return "Фотоефект: Kmax=hf−A, Uз=Kmax/e. Інтенсивність змінює ідеальну густину струму, а не "
           + "Kmax. Пучок джерела спрямований стрілкою; пластина має бути попереду нього у смузі "
           + "±15 см. Для кількох джерел вибирається найближче, а не вигадана суміш частот. Струм "
           + "— ідеальна межа: один електрон на фотон, без втрат і розподілу енергій. Точки "
           + "електронів умовні, не реальні траєкторії. Водень: Eₙ=−13,6/n² еВ, λ=hc/|ΔE|. Хмара "
           + "не є класичною орбітою; спектроскоп та діаграма показують найближчий атом. Дві "
           + "щілини й дослід Резерфорда не реалізовані у цьому MVP.";
  }
  public static ObjectSpec type(String type) {
    for (ObjectSpec s : CATALOG)
      if (s.typeId.equals(type))
        return s;
    throw new IllegalArgumentException("Невідомий атомний об’єкт");
  }
  private SceneObject o(String id, ObjectSpec spec, double x, double y) {
    return new SceneObject(id, spec.typeId, x, y, 0, false, spec.defaults());
  }
  private Scene photo() {
    return Scene.empty()
        .add(o("light", LIGHT, .35, .75))
        .add(o("plate", PLATE, 1.35, .75))
        .add(o("meter", DETECTOR, 2.25, .75));
  }
  public List<Preset> presets() {
    return Arrays.asList(
        new Preset("threshold", "Червона межа фотоефекту", "Знайти поріг емісії",
            Arrays.asList("Виміряйте Kmax за λ=500 нм і A=2 еВ.", "Збільшуйте λ до 650 нм.",
                "Порівняйте наявність фотоелектронів."),
            "Енергія 500 нм ≈2,48 еВ; Kmax≈0,48 еВ. Понад ≈620 нм емісії немає.", photo()),
        new Preset("spectrum", "Спектр водню", "Пов’язати рівні з довжиною хвилі",
            Arrays.asList("Оберіть перехід n=3 → 2.", "Виміряйте довжину хвилі спектральної лінії.",
                "Порівняйте з переходом n=4 → 2."),
            "3 → 2 дає близько 656 нм; більша різниця енергій дає коротшу хвилю.",
            Scene.empty()
                .add(o("hydrogen", HYDROGEN, .6, .8))
                .add(o("spectrum", SPECTROSCOPE, 1.5, .75))
                .add(o("levels", LEVELS, 2.4, .75))),
        new Preset("intensity", "Інтенсивність та енергія",
            "Відрізнити кількість фотонів від їх енергії",
            Arrays.asList("Виміряйте енергію фотоелектронів.", "Подвойте інтенсивність світла.",
                "Збільшуйте запиральну напругу до припинення струму."),
            "Ідеальна густина струму подвоюється, Kmax і запиральна напруга не змінюються.",
            photo()));
  }
  public LabSession createSession() {
    return new Session();
  }
  public static SceneObject nearest(Scene s, SceneObject target, String type) {
    SceneObject found = null;
    double best = Double.MAX_VALUE;
    for (SceneObject o : s.objects) {
      if (o.typeId.equals(type)) {
        double r = Math.hypot(o.x - target.x, o.y - target.y);
        if (r < best) {
          best = r;
          found = o;
        }
      }
    }
    return found;
  }
  public static SceneObject lightFor(Scene s, SceneObject plate) {
    SceneObject found = null;
    double best = Double.MAX_VALUE;
    for (SceneObject light : s.objects) {
      if (!light.typeId.equals("monochromatic"))
        continue;
      double dx = plate.x - light.x, dy = plate.y - light.y,
             along = dx * Math.cos(light.angle) + dy * Math.sin(light.angle),
             across = -dx * Math.sin(light.angle) + dy * Math.cos(light.angle);
      if (along >= 0 && Math.abs(across) <= .15 && along < best) {
        best = along;
        found = light;
      }
    }
    return found;
  }
  public static final class Session extends BaseLabSession {
    protected void validate(Scene s) {
      if (!s.connections.isEmpty() || !s.state.isEmpty() || s.objects.size() > 24)
        throw new IllegalArgumentException("Не більш як 24 елементи установки; без зв’язків");
      for (SceneObject o : s.objects) {
        ObjectSpec spec = type(o.typeId);
        if (o.properties.size() != spec.properties.size())
          throw new IllegalArgumentException("Властивості");
        for (PropertySpec p : spec.properties) p.validate(o.properties.get(p.id));
        if (o.typeId.equals("hydrogen")) {
          if (o.number("from") != Math.rint(o.number("from"))
              || o.number("to") != Math.rint(o.number("to")) || o.number("from") == o.number("to"))
            throw new IllegalArgumentException("Різні цілі рівні");
        }
      }
    }
    public List<Measurement> measurements(String id) {
      SceneObject o = scene().object(id);
      List<Measurement> result = new ArrayList<>();
      if (o.typeId.equals("monochromatic")) {
        result.add(new Measurement("Енергія фотона",
            AtomicModel.photonEnergy(o.number("wavelength")) / AtomicModel.E, "еВ"));
        return result;
      }
      if (o.typeId.equals("hydrogen") || o.typeId.equals("spectroscope")
          || o.typeId.equals("energy-levels")) {
        SceneObject h = o.typeId.equals("hydrogen") ? o : nearest(scene(), o, "hydrogen");
        if (h == null)
          return result;
        int from = (int) h.number("from"), to = (int) h.number("to");
        result.add(new Measurement(
            "Різниця енергій", AtomicModel.transitionEnergy(from, to) / AtomicModel.E, "еВ"));
        result.add(new Measurement(
            "Довжина хвилі", AtomicModel.transitionWavelength(from, to) * 1e9, "нм"));
        return result;
      }
      SceneObject plate = o.typeId.equals("metal-plate") ? o : nearest(scene(), o, "metal-plate");
      if (plate == null)
        return result;
      SceneObject light = lightFor(scene(), plate);
      result.add(new Measurement("Освітлено", light == null ? 0 : 1, "0/1"));
      if (light == null)
        return result;
      double lambda = light.number("wavelength"), work = plate.number("work");
      result.add(
          new Measurement("Kmax", AtomicModel.kineticEnergy(lambda, work) / AtomicModel.E, "еВ"));
      result.add(new Measurement(
          "Запиральна напруга Uз", AtomicModel.stoppingPotential(lambda, work), "В"));
      result.add(new Measurement("Ідеальна густина струму",
          AtomicModel.idealCurrentDensity(
              lambda, light.number("intensity"), work, plate.number("voltage")),
          "А/м²"));
      result.add(new Measurement("Червона межа", AtomicModel.H * AtomicModel.C / work * 1e9, "нм"));
      return result;
    }
  }
}
