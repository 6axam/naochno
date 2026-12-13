package ua.naochno.app.physics.circuits;

import java.util.*;
import ua.naochno.app.physics.core.*;

/** Recover wire currents from component currents using charge conservation at each pin. */
public final class WireCurrents {
  private WireCurrents() {}
  private static String pin(String id,String port) { return CircuitSolver.pin(id,port); }
  public static Map<String,Double> calculate(Scene scene, CircuitSolver.Result solved) {
    Map<String,Double> injection=new HashMap<>();
    for(SceneObject o:scene.objects) {
      CircuitSolver.Reading r=solved.readings.get(o.id);
      if(r==null || CircuitSolver.onePin(o)) continue;
      injection.put(pin(o.id,"a"),-r.current);
      injection.put(pin(o.id,"b"),r.current);
    }
    Map<String,List<Scene.Connection>> graph=new LinkedHashMap<>();
    for(Scene.Connection c:scene.connections) {
      String a=pin(c.fromId,c.fromPort),b=pin(c.toId,c.toPort);
      graph.computeIfAbsent(a,k->new ArrayList<>()).add(c);
      if(!a.equals(b)) graph.computeIfAbsent(b,k->new ArrayList<>()).add(c);
    }
    Map<String,Double> potential=new HashMap<>(); Set<String> visited=new HashSet<>();
    for(String first:graph.keySet()) {
      if(!visited.add(first)) continue;
      List<String> nodes=new ArrayList<>(); ArrayDeque<String> queue=new ArrayDeque<>(); queue.add(first);
      while(!queue.isEmpty()) {
        String node=queue.remove(); nodes.add(node);
        for(Scene.Connection c:graph.get(node)) {
          String a=pin(c.fromId,c.fromPort),b=pin(c.toId,c.toPort), other=node.equals(a)?b:a;
          if(visited.add(other)) queue.add(other);
        }
      }
      Map<String,Integer> indices=new HashMap<>(); for(int i=1;i<nodes.size();i++) indices.put(nodes.get(i),i-1);
      double[][] matrix=new double[nodes.size()-1][nodes.size()-1]; double[] rhs=new double[nodes.size()-1];
      for(int i=1;i<nodes.size();i++) rhs[i-1]=injection.getOrDefault(nodes.get(i),0d);
      for(Scene.Connection c:scene.connections) {
        String a=pin(c.fromId,c.fromPort),b=pin(c.toId,c.toPort);
        if(a.equals(b) || !nodes.contains(a) || !nodes.contains(b)) continue;
        Integer i=indices.get(a),j=indices.get(b);
        if(i!=null) matrix[i][i]++; if(j!=null) matrix[j][j]++;
        if(i!=null && j!=null) { matrix[i][j]--; matrix[j][i]--; }
      }
      double[] solution=CircuitSolver.gaussian(matrix,rhs); potential.put(first,0d);
      for(int i=1;i<nodes.size();i++) potential.put(nodes.get(i),solution==null?0:solution[i-1]);
    }
    Map<String,Double> result=new LinkedHashMap<>();
    for(Scene.Connection c:scene.connections)
      result.put(c.id,potential.getOrDefault(pin(c.fromId,c.fromPort),0d)-potential.getOrDefault(pin(c.toId,c.toPort),0d));
    return result;
  }
}
