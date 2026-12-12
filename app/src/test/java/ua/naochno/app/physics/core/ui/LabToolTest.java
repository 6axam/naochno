package ua.naochno.app.physics.core.ui;

import static org.junit.Assert.*;
import org.junit.Test;

public class LabToolTest {
  @Test public void wireHandlesRequireWireToolInBothModes() {
    assertFalse(LabTool.allowsHandle("select", "circuit-wire"));
    assertFalse(LabTool.allowsHandle("pan", "circuits:circuit-wire"));
    assertFalse(LabTool.allowsHandle("unified:attach", "circuits:circuit-wire"));
    assertTrue(LabTool.allowsHandle("circuit-wire", "circuit-wire"));
    assertTrue(LabTool.allowsHandle("circuits:circuit-wire", "circuits:circuit-wire"));
    assertTrue(LabTool.allowsHandle("select", "unified:attach"));
    assertTrue(LabTool.allowsHandle("select", "circuits:light-angle"));
    assertFalse(LabTool.allowsHandle("circuits:circuit-wire", "circuits:light-angle"));
  }
}
