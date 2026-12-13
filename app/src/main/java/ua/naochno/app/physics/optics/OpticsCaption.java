package ua.naochno.app.physics.optics;
import ua.naochno.app.physics.core.SceneObject;
/** Top centre of the visible object, independent of the direction of its rays. */
public final class OpticsCaption {
  private OpticsCaption() {}
  public static double[] anchor(SceneObject o,double metresPerDp) {
    double left=0,right=0,top=0,bottom=0;
    String type=o.typeId;
    if(o.properties.containsKey("aperture")) {
      top=-o.number("aperture")/2;bottom=-top;
      if(o.properties.containsKey("width")){left=-o.number("width")/2;right=-left;}
      else if(OpticsLab.isLens(type)){right=Math.min(14*metresPerDp,Math.max(3*metresPerDp,bottom*.45));left=-right;}
      else if(type.equals("interface"))right=12*metresPerDp;
      else if(type.equals("mirror"))right=7*metresPerDp;
    } else if(type.equals("ruler")){right=o.number("length");bottom=15*metresPerDp;}
    else if(type.equals("arrow")){left=-7*metresPerDp;right=-left;top=-o.number("height");}
    else if(type.equals("protractor")){left=-70*metresPerDp;right=-left;top=left;}
    else if(type.equals("beam")){left=-18*metresPerDp;top=-o.number("width")/2;bottom=-top;}
    else if(type.equals("point")){right=bottom=6*metresPerDp;left=top=-right;}
    else {left=-.01;right=.003;top=-.005;bottom=.005;}
    double minX=Double.POSITIVE_INFINITY,maxX=-Double.POSITIVE_INFINITY,minY=Double.POSITIVE_INFINITY;
    double cos=Math.cos(o.angle),sin=Math.sin(o.angle);
    for(double x:new double[]{left,right})for(double y:new double[]{top,bottom}) {
      double wx=o.x+x*cos-y*sin,wy=o.y+x*sin+y*cos;
      minX=Math.min(minX,wx);maxX=Math.max(maxX,wx);minY=Math.min(minY,wy);
    }
    return new double[]{(minX+maxX)/2,minY};
  }
}
