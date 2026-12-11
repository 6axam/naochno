package ua.naochno.app.physics.core.ui;
/** Only module-supported overlays are advertised to the host. */
public final class DisplayOption {
  public final String id, label;
  public final boolean defaultEnabled;
  public DisplayOption(String id, String label, boolean defaultEnabled) {
    this.id = id;
    this.label = label;
    this.defaultEnabled = defaultEnabled;
  }
}
