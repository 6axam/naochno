package ua.naochno.app.physics.unified;

import java.util.*;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.circuits.CircuitsLab;
import ua.naochno.app.physics.optics.OpticsLab;
import ua.naochno.app.physics.mechanics.MechanicsLab;
import ua.naochno.app.physics.fluids.FluidsLab;
import ua.naochno.app.physics.electrostatics.ElectrostaticsLab;
import ua.naochno.app.physics.magnetism.MagnetismLab;
import ua.naochno.app.physics.thermal.ThermalLab;
import ua.naochno.app.physics.waves.WaveLab;
import ua.naochno.app.physics.gravity.GravityLab;
import ua.naochno.app.physics.atomic.AtomicLab;
import ua.naochno.app.physics.nuclear.NuclearLab;
import ua.naochno.app.physics.relativity.RelativityLab;
import ua.naochno.app.physics.measurement.MeasurementLab;
import ua.naochno.app.physics.measurement.SpringMeasurementLab;

/** A single catalogue whose type names are scoped to the original model. */
public final class UnifiedLab implements PhysicsLab {
  private static final List<PhysicsLab> MODULES = Collections.unmodifiableList(Arrays.asList(
      new CircuitsLab(), new OpticsLab(), new MechanicsLab(), new FluidsLab(),
      new ElectrostaticsLab(), new MagnetismLab(), new ThermalLab(), new WaveLab(),
      new GravityLab(), new AtomicLab(), new NuclearLab(), new RelativityLab(),
      new MeasurementLab(), new SpringMeasurementLab()));
  private final List<ObjectSpec> catalog = new ArrayList<>();
  private final List<Preset> presets = new ArrayList<>();
  public static List<PhysicsLab> modules() { return MODULES; }
  public static PhysicsLab module(String id) {
    for (PhysicsLab lab : MODULES) if (lab.id().equals(id)) return lab;
    throw new IllegalArgumentException("Невідома лабораторія: " + id);
  }
  public UnifiedLab() {
    Scene demo = Scene.empty()
        .add(ScenePartition.qualify("circuits", CircuitsLab.object("battery", "source", .25, .8)
            .transform(.25, .8, Math.PI / 2)))
        .add(ScenePartition.qualify("circuits", CircuitsLab.object("lamp", "lamp", .75, .8)))
        .add(ScenePartition.qualify("optics", OpticsLab.object("prism", "prism", 1.4, .8)))
        .add(ScenePartition.qualify("optics", OpticsLab.object("lens", "converging", 2.05, .8)))
        .add(ScenePartition.qualify("optics", OpticsLab.object("screen", "screen", 2.65, .8)))
        .add(ScenePartition.qualify("mechanics", MechanicsLab.object("spring", "spring", 2.05, .3)));
    demo = CircuitsLab.wire(demo, "wire-1", "battery", "a", "lamp", "a");
    demo = CircuitsLab.wire(demo, "wire-2", "battery", "b", "lamp", "b");
    List<Scene.Connection> links = new ArrayList<>(demo.connections);
    links.add(new Scene.Connection("lens-spring", "spring", "anchor", "lens", "centre"));
    demo = new Scene(demo.objects, links, demo.state);
    presets.add(new Preset("shared-light", "Лампа, призма та лінза на пружині",
        "Поєднати електрику, світло та рух", Arrays.asList(
            "Змініть напругу джерела та спостерігайте світло лампи.",
            "Запустіть рух і простежте, як лінза змінює хід променів."),
        "Замкнене коло живить лампу; призма заломлює її світло, а лінза коливається.", demo));
    for (PhysicsLab lab : MODULES) {
      for (ObjectSpec spec : lab.catalog())
        catalog.add(new ObjectSpec(ScenePartition.type(lab.id(), spec.typeId), spec.labelUk,
            lab.title() + " · " + spec.category, spec.symbol, spec.description, spec.synonyms,
            spec.properties, spec.capabilities));
      for (Preset preset : lab.presets()) {
        Scene scene = ScenePartition.replace(Scene.empty(), lab.id(), preset.scene);
        presets.add(new Preset(lab.id() + ":" + preset.id, lab.title() + " · " + preset.title,
            preset.goal, preset.steps, preset.expected, scene));
      }
    }
  }
  public String id() { return "unified"; }
  public String title() { return "Фізична пісочниця"; }
  public String description() { return "Спільний простір для фізичних дослідів"; }
  public String help() {
    return "Обирайте прилади різних розділів у каталозі. Поверніть об’єкт двома пальцями "
        + "з прив’язкою до 45°; розведення пальців на порожньому полі змінює масштаб. "
        + "Проводами створюйте електричні кола: сині точки 1 і 2 на лампі — її контакти; "
        + "лампа в колі випромінює світло, яке проходить крізь оптичні прилади. "
        + "Механічні кріплення дозволяють рухати інші об’єкти разом із тілом або пружиною. "
        + "Для підвішеного приладу використовується маса 1 кг, без обертальної динаміки; "
        + "жорстко закріплений прилад не додає масу тілу. Яскравість лампи умовна. "
        + "Кожна модель має власні навчальні обмеження.";
  }
  public List<ObjectSpec> catalog() { return Collections.unmodifiableList(catalog); }
  public List<Preset> presets() { return Collections.unmodifiableList(presets); }
  public SceneObject createObject(ObjectSpec qualified, String id, double x, double y) {
    int split = qualified.typeId.indexOf(':');
    PhysicsLab lab = module(qualified.typeId.substring(0, split));
    String type = qualified.typeId.substring(split + 1);
    for (ObjectSpec spec : lab.catalog())
      if (spec.typeId.equals(type)) return ScenePartition.qualify(lab.id(), lab.createObject(spec, id, x, y));
    throw new IllegalArgumentException("Невідомий об’єкт");
  }
  public LabSession createSession() { return new UnifiedSession(); }
}
