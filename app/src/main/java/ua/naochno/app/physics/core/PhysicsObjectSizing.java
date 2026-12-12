package ua.naochno.app.physics.core;

/** Sizes for newly placed lab objects; saved scenes and preset dimensions are preserved. */
public final class PhysicsObjectSizing {
  private PhysicsObjectSizing() {}
  public static SceneObject forNewObject(String labId, SceneObject object) {
    String type = object.typeId;
    int colon = type.indexOf(':');
    String group = colon < 0 ? labId : type.substring(0, colon);
    String nativeType = colon < 0 ? type : type.substring(colon + 1);
    if (group.equals("mechanics")) {
      if (nativeType.equals("spring")) return object.property("rest", .03);
      if (nativeType.equals("floor") || nativeType.equals("wall") || nativeType.equals("incline"))
        return object.property("length", .03);
    }
    if (group.equals("fluids")) {
      if (object.properties.containsKey("rho"))
        return object.property("width", .03).property("height", .03)
            .property("depth", .03).property("volume", .0000135);
      if (nativeType.equals("wood") || nativeType.equals("metal") || nativeType.equals("shell"))
        return object.property("mass", object.number("mass") * .001).property("volume", .000001);
    }
    if (group.equals("electrostatics")) {
      if (nativeType.equals("plates")) return object.property("separation", .01).property("height", .03);
      if (nativeType.equals("ruler")) return object.property("length", .03);
    }
    if (group.equals("magnetism")) {
      if (object.properties.containsKey("radius")) object = object.property("radius", .015);
      if (nativeType.equals("solenoid")) object = object.property("length", .03);
    }
    if (group.equals("waves") && nativeType.equals("string"))
      return object.property("length", .03).property("amplitude", .005);
    return object;
  }
}
