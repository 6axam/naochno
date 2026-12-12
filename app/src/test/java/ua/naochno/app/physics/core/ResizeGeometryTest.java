package ua.naochno.app.physics.core;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.mechanics.MechanicsLab;
import ua.naochno.app.physics.optics.OpticsLab;
import ua.naochno.app.physics.fluids.FluidsLab;
import ua.naochno.app.physics.unified.ScenePartition;

public class ResizeGeometryTest {
  @Test public void handlesResizeSupportedDimensionsWithoutMovingObject() {
    SceneObject cube=ScenePartition.qualify("mechanics",MechanicsLab.object("block","cube",1,2));
    ResizeGeometry.Handle right=ResizeGeometry.handles(cube,"unified").get(1);
    assertEquals("radius",right.property);
    double value=right.value(cube.number("radius"),right.x+.01,right.y,MechanicsLab.spec("block").property("radius"));
    SceneObject bigger=cube.property("radius",value);
    assertEquals(.025,bigger.number("radius"),1e-9); assertEquals(cube.x,bigger.x,0); assertEquals(cube.y,bigger.y,0);
    SceneObject lens=ScenePartition.qualify("optics",OpticsLab.object("lens","converging",0,0).transform(0,0,Math.PI/2));
    ResizeGeometry.Handle upper=ResizeGeometry.handles(lens,"unified").get(0);
    assertEquals(.05,upper.value(.03,upper.x+.01,upper.y,OpticsLab.specification("converging").property("aperture")),1e-9);
    SceneObject wood=ScenePartition.qualify("fluids",FluidsLab.object("wood","wood",0,0).property("volume",.000001));
    ResizeGeometry.Handle edge=ResizeGeometry.handles(wood,"unified").get(1);
    assertEquals(.000008,edge.value(.000001,edge.x+.005,edge.y,FluidsLab.spec("wood").property("volume")),1e-12);
    assertTrue(ResizeGeometry.handles(cube.lock(true),"unified").isEmpty());
  }
}
