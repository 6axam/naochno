package ua.naochno.app.physics.circuits;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class WireCurrentsTest {
  @Test public void seriesCurrentFollowsActualWiringAndOpenSwitchStopsFlow() {
    Scene s=Scene.empty().add(CircuitsLab.object("battery","source",0,0).property("internal",0))
        .add(CircuitsLab.object("switch","switch",.1,0))
        .add(CircuitsLab.object("lamp","lamp",.2,0));
    s=CircuitsLab.wire(s,"one","battery","a","switch","a");
    s=CircuitsLab.wire(s,"two","switch","b","lamp","a");
    s=CircuitsLab.wire(s,"three","lamp","b","battery","b");
    Map<String,Double> currents=WireCurrents.calculate(s,new CircuitSolver().solve(s));
    for(String id:new String[]{"one","two","three"}) assertEquals(9/100.01,currents.get(id),1e-8);
    s=s.replace(s.object("battery").property("voltage",-9));
    for(double value:WireCurrents.calculate(s,new CircuitSolver().solve(s)).values()) assertEquals(-9/100.01,value,1e-8);
    s=s.replace(s.object("switch").property("closed",false));
    for(double value:WireCurrents.calculate(s,new CircuitSolver().solve(s)).values()) assertEquals(0,value,1e-10);
  }
  @Test public void branchingAndParallelWiresConserveCurrent() {
    Scene s=Scene.empty().add(CircuitsLab.object("battery","source",0,0).property("internal",0))
        .add(CircuitsLab.object("junction","junction",0,0))
        .add(CircuitsLab.object("r1","resistor",0,0))
        .add(CircuitsLab.object("r2","resistor",0,0).property("resistance",200));
    s=CircuitsLab.wire(s,"trunk","battery","a","junction","a");
    s=CircuitsLab.wire(s,"branch1","junction","a","r1","a");
    s=CircuitsLab.wire(s,"branch2","junction","a","r2","a");
    s=CircuitsLab.wire(s,"back1","r1","b","battery","b");
    s=CircuitsLab.wire(s,"back2","r2","b","battery","b");
    Map<String,Double> currents=WireCurrents.calculate(s,new CircuitSolver().solve(s));
    assertEquals(.135,currents.get("trunk"),1e-9);
    assertEquals(.09,currents.get("branch1"),1e-9); assertEquals(.045,currents.get("branch2"),1e-9);
    s=CircuitsLab.wire(s,"parallel","battery","a","junction","a");
    currents=WireCurrents.calculate(s,new CircuitSolver().solve(s));
    assertEquals(.0675,currents.get("trunk"),1e-9); assertEquals(.0675,currents.get("parallel"),1e-9);
  }
}
