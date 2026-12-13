package ua.naochno.app.physics.core;

import java.util.*;

/** Resize handles correspond to physical dimensions used by each renderer. */
public final class ResizeGeometry {
  private ResizeGeometry() {}
  public static final class Handle {
    public final String property;
    public final double x, y, dx, dy, factor;
    Handle(String property, double x, double y, double dx, double dy, double factor) {
      this.property=property; this.x=x; this.y=y; this.dx=dx; this.dy=dy; this.factor=factor;
    }
    public double value(double original, double worldX, double worldY, PropertySpec spec) {
      double delta=((worldX-x)*dx+(worldY-y)*dy)*factor;
      double value=property.equals("volume") ? Math.pow(Math.max(0,Math.cbrt(original)+delta),3) : original+delta;
      return Math.max(spec.min, Math.min(spec.max, value));
    }
  }
  private static void pair(List<Handle> out, SceneObject o, String key, double ux, double uy, double radius, double factor) {
    for (int sign : new int[]{-1, 1})
      out.add(new Handle(key, o.x+sign*ux*radius, o.y+sign*uy*radius, sign*ux, sign*uy, factor));
  }
  public static List<Handle> handles(SceneObject o, String labId) {
    List<Handle> out=new ArrayList<>(); if(o.locked) return out;
    int colon=o.typeId.indexOf(':'); String group=colon<0?labId:o.typeId.substring(0,colon);
    String type=colon<0?o.typeId:o.typeId.substring(colon+1);
    double ux=Math.cos(o.angle), uy=Math.sin(o.angle), vx=-uy, vy=ux;
    if(group.equals("mechanics")) {
      if (type.equals("block") || type.equals("disc") || type.equals("bar") || type.equals("weight")) {
        pair(out,o,"radius",1,0,o.number("radius"),1); pair(out,o,"radius",0,1,o.number("radius"),1);
      } else if (type.equals("floor") || type.equals("wall") || type.equals("incline")) {
        double length=o.number("length"); out.add(new Handle("length",o.x+ux*length,o.y+uy*length,ux,uy,1));
      }
    } else if(group.equals("optics")) {
      if(o.properties.containsKey("aperture")) pair(out,o,"aperture",vx,vy,o.number("aperture")/2,2);
      if((type.equals("plate") || type.equals("prism") || type.equals("obstacle")) && o.properties.containsKey("width"))
        pair(out,o,"width",ux,uy,o.number("width")/2,2);
      if(type.equals("arrow")) {
        double h=o.number("height"); out.add(new Handle("height",o.x-vx*h,o.y-vy*h,-vx,-vy,1));
      }
      if(type.equals("ruler")) {
        double length=o.number("length"); out.add(new Handle("length",o.x+ux*length,o.y+uy*length,ux,uy,1));
      }
      if(type.equals("beam")) pair(out,o,"width",vx,vy,o.number("width")/2,2);
    } else if(group.equals("fluids") && o.properties.containsKey("rho")) {
      double w=o.number("width"), h=o.number("height");
      out.add(new Handle("width",o.x+w,o.y+h/2,1,0,1));
      out.add(new Handle("height",o.x+w/2,o.y+h,0,1,1));
    } else if(group.equals("fluids") && (type.equals("wood") || type.equals("metal") || type.equals("shell"))) {
      double half=Math.cbrt(o.number("volume"))/2;
      pair(out,o,"volume",1,0,half,2); pair(out,o,"volume",0,1,half,2);
    } else if(group.equals("magnetism") && (type.equals("loop") || type.equals("pickup") || type.equals("solenoid"))) {
      pair(out,o,"radius",vx,vy,o.number("radius"),1);
      if(type.equals("solenoid")) pair(out,o,"length",ux,uy,o.number("length")/2,2);
    } else if((group.equals("electrostatics") && type.equals("ruler")) || (group.equals("waves") && type.equals("string"))) {
      double length=o.number("length");
      if(group.equals("waves")) { ux=1; uy=0; }
      out.add(new Handle("length",o.x+ux*length,o.y+uy*length,ux,uy,1));
    } else if(group.equals("electrostatics") && type.equals("plates")) {
      pair(out,o,"height",vx,vy,o.number("height")/2,2);
      pair(out,o,"separation",ux,uy,o.number("separation")/2,2);
    }
    return out;
  }
}
