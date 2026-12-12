package ua.naochno.app;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SandboxViewportTest {
    private static final float TOLERANCE = 0.001f;

    @Test public void expandedZoomStillPreservesFocus() {
        SandboxViewport viewport = new SandboxViewport(.05f, 20f);
        viewport.zoomAround(100f, 100f, 80f);
        assertEquals(20f, viewport.getScale(), TOLERANCE);
        assertEquals(100f, viewport.screenToWorldX(100f), TOLERANCE);
        viewport.zoomAround(.0001f, 100f, 80f);
        assertEquals(.05f, viewport.getScale(), TOLERANCE);
        assertEquals(80f, viewport.screenToWorldY(80f), TOLERANCE);
    }

    @Test
    public void mapsBetweenWorldAndScreenAfterZoomAndPan() {
        SandboxViewport viewport = new SandboxViewport();
        viewport.zoomAround(2f, 0f, 0f);
        viewport.panBy(30f, -10f);

        assertEquals(44f, viewport.worldToScreenX(7f), TOLERANCE);
        assertEquals(-18f, viewport.worldToScreenY(-4f), TOLERANCE);
        assertEquals(7f, viewport.screenToWorldX(44f), TOLERANCE);
        assertEquals(-4f, viewport.screenToWorldY(-18f), TOLERANCE);
    }

    @Test
    public void zoomKeepsWorldPointUnderFocus() {
        SandboxViewport viewport = new SandboxViewport();
        viewport.panBy(30f, -10f);

        viewport.zoomAround(1.5f, 100f, 80f);

        assertEquals(70f, viewport.screenToWorldX(100f), TOLERANCE);
        assertEquals(90f, viewport.screenToWorldY(80f), TOLERANCE);
    }

    @Test
    public void clampsZoomAndKeepsWorldPointUnderFocus() {
        SandboxViewport viewport = new SandboxViewport();

        viewport.zoomAround(10f, 100f, 80f);
        assertEquals(3f, viewport.getScale(), TOLERANCE);
        assertEquals(100f, viewport.screenToWorldX(100f), TOLERANCE);
        assertEquals(80f, viewport.screenToWorldY(80f), TOLERANCE);

        viewport.zoomAround(0.01f, 100f, 80f);
        assertEquals(0.5f, viewport.getScale(), TOLERANCE);
        assertEquals(100f, viewport.screenToWorldX(100f), TOLERANCE);
        assertEquals(80f, viewport.screenToWorldY(80f), TOLERANCE);
    }

    @Test
    public void resetRestoresIdentityTransform() {
        SandboxViewport viewport = new SandboxViewport();
        viewport.zoomAround(2f, 100f, 80f);
        viewport.panBy(30f, -10f);

        viewport.reset();

        assertEquals(1f, viewport.getScale(), TOLERANCE);
        assertEquals(0f, viewport.getPanX(), TOLERANCE);
        assertEquals(0f, viewport.getPanY(), TOLERANCE);
    }
}
