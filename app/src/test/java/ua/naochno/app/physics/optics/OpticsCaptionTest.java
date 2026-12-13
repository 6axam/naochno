package ua.naochno.app.physics.optics;
import static org.junit.Assert.*;
import org.junit.Test;
import ua.naochno.app.physics.core.SceneObject;
public class OpticsCaptionTest {
  @Test public void captionsFollowObjectTopForSourcesAndRotatedSurfaces() {
    SceneObject point=OpticsLab.object("point","point",.1,.2);
    assertTrue(OpticsCaption.anchor(point,.0005)[1]<point.y);
    SceneObject lens=OpticsLab.object("lens","converging",.1,.2).property("aperture",.1);
    double[] anchor=OpticsCaption.anchor(lens,.0005);
    assertEquals(.1,anchor[0],1e-12);assertEquals(.15,anchor[1],1e-12);
    SceneObject obstacle=OpticsLab.object("block","obstacle",.1,.2).property("width",.04).property("aperture",.1).transform(.1,.2,Math.PI/2);
    assertEquals(.18,OpticsCaption.anchor(obstacle,.0005)[1],1e-12);
    SceneObject ruler=OpticsLab.object("ruler","ruler",0,0).property("length",.1);
    assertEquals(.05,OpticsCaption.anchor(ruler,.0005)[0],1e-12);
  }
}
