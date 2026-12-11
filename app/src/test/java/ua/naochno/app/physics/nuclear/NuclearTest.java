package ua.naochno.app.physics.nuclear;
import static org.junit.Assert.*;

import org.junit.Test;
import ua.naochno.app.physics.core.*;
public class NuclearTest {
  @Test
  public void reactionExamplesConserveBothNumbersAndRejectImbalance() {
    for (int mode = 0; mode < 2; mode++) {
      ReactionScheme s = ReactionScheme.example(mode);
      assertEquals(ReactionScheme.sum(s.before, true), ReactionScheme.sum(s.after, true));
      assertEquals(ReactionScheme.sum(s.before, false), ReactionScheme.sum(s.after, false));
    }
    try {
      new ReactionScheme(new ReactionScheme.Particle[] {new ReactionScheme.Particle("H", 1, 1)},
          new ReactionScheme.Particle[] {new ReactionScheme.Particle("He", 2, 4)});
      fail("Незбалансовану схему потрібно відхилити");
    } catch (IllegalArgumentException expected) {
      // The invalid scheme is rejected.
    }
  }
  @Test
  public void meansAndStableProbability() {
    assertEquals(500, DecayModel.expected(1000, 10, 10), 1e-10);
    assertEquals(250, DecayModel.expected(1000, 10, 20), 1e-10);
    assertEquals(.5, DecayModel.probability(10, 10), 1e-15);
    assertTrue(DecayModel.probability(1e12, 1e-10) > 0);
  }
  @Test
  public void randomEnsemblesReproducibleAndStatisticallyPlausible() {
    DecayModel.Rng a = new DecayModel.Rng(123), b = new DecayModel.Rng(123);
    int na = 10000, nb = 10000;
    for (int i = 0; i < 120; i++) {
      na = DecayModel.survivors(na, 1, 1.0 / 120, a);
      nb = DecayModel.survivors(nb, 1, 1.0 / 120, b);
    }
    assertEquals(na, nb);
    assertEquals(a.state(), b.state());
    assertEquals(5000, na, 250);
    for (int i = 0; i < 100; i++) {
      na = DecayModel.survivors(na, 1, .5, a);
      assertTrue(na >= 0);
    }
    assertEquals(0, na);
  }
  @Test
  public void shownSchemesConserveChargeAndNucleonNumber() {
    int[] alpha = DecayModel.daughter(84, 126, 0);
    assertEquals(84, alpha[0] + 2);
    assertEquals(210, alpha[1] + 4);
    int[] beta = DecayModel.daughter(6, 8, 1);
    assertEquals(6, beta[0] - 1);
    assertEquals(14, beta[1]);
    int[] gamma = DecayModel.daughter(27, 33, 2);
    assertArrayEquals(new int[] {27, 60}, gamma);
  }
  @Test
  public void seededSessionResetEditAndSnapshotContinuation() {
    NuclearLab lab = new NuclearLab();
    LabSession a = lab.createSession();
    a.open(lab.presets().get(0).scene);
    for (int i = 0; i < 100; i++) a.step(1.0 / 120);
    Scene snapshot = a.snapshot();
    LabSession b = lab.createSession();
    b.open(snapshot);
    for (int i = 0; i < 100; i++) {
      a.step(1.0 / 120);
      b.step(1.0 / 120);
    }
    assertEquals(a.scene().state, b.scene().state);
    a.reset();
    assertEquals(1000, NuclearLab.alive(a.scene(), a.scene().object("sample")));
    assertEquals(0, NuclearLab.age(a.scene(), a.scene().object("sample")), 0);
    a.apply(Commands.property("sample", NuclearLab.CO.property("count"), 100));
    assertEquals(100, NuclearLab.alive(a.scene(), a.scene().object("sample")));
    for (Preset p : lab.presets()) {
      LabSession s = lab.createSession();
      s.open(p.scene);
      for (SceneObject o : s.scene().objects)
        for (Measurement m : s.measurements(o.id)) assertTrue(Numbers.finite(m.value));
    }
  }
  @Test
  public void onlyDecayEnsemblesEnableTimeControls() {
    NuclearLab lab = new NuclearLab();
    LabSession session = lab.createSession();
    assertFalse(session.timeDependent());
    session.open(lab.presets().get(2).scene);
    assertFalse(session.timeDependent());
    Scene staticScene = session.snapshot();
    session.step(.01);
    assertSame(staticScene, session.scene());
    session.apply(
        Commands.add(new SceneObject("sample", "co60", 1, .5, 0, false, NuclearLab.CO.defaults())));
    assertTrue(session.timeDependent());
    session.step(.01);
    assertTrue(NuclearLab.age(session.scene(), session.scene().object("sample")) > 0);
    session.apply(Commands.remove("sample"));
    assertFalse(session.timeDependent());
    session.undo();
    assertTrue(session.timeDependent());
    session.reset();
    assertFalse(session.timeDependent());
  }
}
