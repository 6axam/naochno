package ua.naochno.app.physics.lessons;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.*;
import ua.naochno.app.physics.core.ui.SceneJson;
import ua.naochno.app.physics.unified.*;
import ua.naochno.app.physics.optics.OpticsSolver;
public class LightLessonTest {
  @Test public void everySlideOpensAndTextSurvivesSaving() throws Exception {
    for(int i=0;i<LightLesson.TITLES.length;i++) {
      Scene scene=CanvasContent.note(LightLesson.scene(i),"lesson",LightLesson.TEXT[i],.01,-.05);
      Scene restored=SceneJson.decode("unified",SceneJson.encode("unified",scene));
      new UnifiedSession().open(restored);
      assertEquals(LightLesson.TEXT[i],CanvasContent.text(restored,"lesson"));
      assertEquals(Collections.singletonList("lesson"),CanvasContent.notes(restored));
    }
  }
  @Test public void obstacleHasPhysicalThicknessAndOlderSavesRemainReadable() throws Exception {
    Scene s=LightLesson.scene(1); SceneObject obstacle=s.object("obstacle");
    assertEquals(.005,obstacle.number("width"),1e-12);
    assertTrue(ResizeGeometry.handles(obstacle,"unified").stream().anyMatch(h->h.property.equals("width")));
    org.json.JSONObject json=new org.json.JSONObject(SceneJson.encode("unified",s));
    org.json.JSONArray objects=json.getJSONArray("objects");
    for(int i=0;i<objects.length();i++) if(objects.getJSONObject(i).getString("id").equals("obstacle"))objects.getJSONObject(i).getJSONObject("properties").remove("width");
    Scene restored=SceneJson.decode("unified",json.toString());new UnifiedSession().open(restored);
    assertEquals(.005,restored.object("obstacle").number("width"),1e-12);
  }
  @Test public void editingRayEndpointsPreservesOtherRaysAndSurvivesSave() throws Exception {
    Scene scene=CanvasContent.ray(Scene.empty(),-.06,0,0,0);
    scene=CanvasContent.ray(scene,0,0,0,.04);
    assertEquals(0,CanvasContent.hitRay(scene,-.03,.001,.005));
    scene=CanvasContent.editRay(scene,0,new double[]{-.08,0,0,0});
    Scene restored=SceneJson.decode("unified",SceneJson.encode("unified",scene));
    assertArrayEquals(new double[]{-.08,0,0,0},CanvasContent.rays(restored).get(0),1e-12);
    assertArrayEquals(new double[]{0,0,0,.04},CanvasContent.rays(restored).get(1),1e-12);
    assertTrue(LightLesson.catalogType("optics:mirror"));assertFalse(LightLesson.catalogType("circuits:lamp"));
  }
  @Test public void lensAndRefractionAnswersAgreeWithOpticalSolver() {
    for(int kind:new int[]{3,4,5}) {
      int slide=LightLesson.TASK_START+kind;
      List<double[]> answer=LightLesson.answer(slide);double[] incoming=answer.get(0),outgoing=answer.get(1);
      Scene scene=ScenePartition.extract(LightLesson.scene(slide),"optics");
      SceneObject source=ua.naochno.app.physics.optics.OpticsLab.object("source","laser",incoming[0],incoming[1]);
      source=source.transform(source.x,source.y,Math.atan2(incoming[3]-incoming[1],incoming[2]-incoming[0]));
      scene=scene.replace(source);
      boolean agrees=false;
      for(OpticsSolver.Segment ray:new OpticsSolver().trace(scene).segments) {
        if(Math.hypot(ray.x1-outgoing[0],ray.y1-outgoing[1])>.0001)continue;
        double dx=ray.x2-ray.x1,dy=ray.y2-ray.y1;
        double distance=Math.abs((outgoing[2]-ray.x1)*dy-(outgoing[3]-ray.y1)*dx)/Math.hypot(dx,dy);
        if(distance<.0001 && (outgoing[2]-ray.x1)*dx+(outgoing[3]-ray.y1)*dy>0)agrees=true;
      }
      assertTrue("task "+kind,agrees);
    }
  }
  @Test public void everyExampleHasTaskAtEndWithToolsAndCheckableAnswer() throws Exception {
    assertEquals(LightLesson.EXAMPLE_COUNT,LightLesson.TITLES.length-LightLesson.TASK_START);
    for(int i=0;i<LightLesson.TITLES.length;i++) {
      assertEquals(i>=LightLesson.TASK_START,LightLesson.isTask(i));
      if(!LightLesson.isTask(i))continue;
      assertTrue(LightLesson.TEXT[i].contains("Інструменти:"));
      assertTrue(LightLesson.TEXT[i].contains("Перевірити"));
      Scene scene=LightLesson.scene(i);
      assertFalse(CanvasContent.matches(CanvasContent.rays(scene),LightLesson.answer(i),.008));
      for(double[] ray:LightLesson.answer(i))scene=CanvasContent.ray(scene,ray[0],ray[1],ray[2],ray[3]);
      Scene restored=SceneJson.decode("unified",SceneJson.encode("unified",scene));
      new UnifiedSession().open(restored);
      assertTrue(CanvasContent.matches(CanvasContent.rays(restored),LightLesson.answer(i),.008));
      for(SceneObject object:scene.objects)assertTrue(object.locked);
    }
  }
  @Test public void answerMatchesReflectionAndLearnerMustDrawBothRays() {
    Scene task=LightLesson.scene(LightLesson.TASK_START+2);
    assertTrue(task.object("mirror").locked);
    assertFalse(CanvasContent.matches(CanvasContent.rays(task),LightLesson.answer(LightLesson.TASK_START+2),.008));
    for(double[] ray:LightLesson.answer(LightLesson.TASK_START+2))task=CanvasContent.ray(task,ray[0],ray[1],ray[2],ray[3]);
    assertTrue(CanvasContent.matches(CanvasContent.rays(task),LightLesson.answer(LightLesson.TASK_START+2),.008));
    assertFalse(CanvasContent.matches(Arrays.asList(new double[]{.02,.04,.10,.04},new double[]{.10,.04,.18,.04}),LightLesson.answer(LightLesson.TASK_START+2),.008));
    Scene active=LightLesson.scene(2);
    OpticsSolver.Result result=new OpticsSolver().trace(ScenePartition.extract(active,"optics"));
    boolean downward=false;
    for(OpticsSolver.Segment ray:result.segments)if(Math.abs(ray.x1)<.001 && Math.abs(ray.y1)<.001 && ray.y2>ray.y1 && Math.abs(ray.x2-ray.x1)<.05) downward=true;
    assertTrue(downward);
  }
}
