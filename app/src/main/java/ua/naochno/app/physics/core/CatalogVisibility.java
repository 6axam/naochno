package ua.naochno.app.physics.core;

/** Hide duplicate choices without removing support for older scenes. */
public final class CatalogVisibility {
  private CatalogVisibility() {}
  public static boolean visible(String labId, String type) {
    return !(type.equals("optics:bulb") || (labId.equals("optics") && type.equals("bulb"))
        || type.equals("mechanics:bar") || type.equals("mechanics:weight")
        || (labId.equals("mechanics") && (type.equals("bar") || type.equals("weight"))));
  }
}
