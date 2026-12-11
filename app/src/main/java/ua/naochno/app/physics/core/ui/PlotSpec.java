package ua.naochno.app.physics.core.ui;
public final class PlotSpec {
  public final String id, title, xLabel, yLabel, unit;
  public PlotSpec(String id, String title, String xLabel, String yLabel, String unit) {
    this.id = id;
    this.title = title;
    this.xLabel = xLabel;
    this.yLabel = yLabel;
    this.unit = unit;
  }
}
