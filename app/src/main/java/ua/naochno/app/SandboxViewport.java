package ua.naochno.app;

public final class SandboxViewport {
    private static final float MIN_SCALE = 0.5f;
    private static final float MAX_SCALE = 3f;

    private float scale = 1f;
    private float panX;
    private float panY;

    private static boolean finite(float value) { return !Float.isNaN(value) && !Float.isInfinite(value); }

    public float getScale() {
        return scale;
    }

    public float getPanX() {
        return panX;
    }

    public float getPanY() {
        return panY;
    }

    public float screenToWorldX(float x) {
        return (x - panX) / scale;
    }

    public float screenToWorldY(float y) {
        return (y - panY) / scale;
    }

    public float worldToScreenX(float x) {
        return x * scale + panX;
    }

    public float worldToScreenY(float y) {
        return y * scale + panY;
    }

    public void panBy(float dx, float dy) {
        if (!finite(dx) || !finite(dy)) return;
        panX += dx;
        panY += dy;
    }

    public void zoomAround(float factor, float focusX, float focusY) {
        if (!(factor > 0f) || !finite(factor) || !finite(focusX) || !finite(focusY)) {
            return;
        }
        float newScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * factor));
        if (newScale == scale) {
            return;
        }
        float worldX = screenToWorldX(focusX);
        float worldY = screenToWorldY(focusY);
        scale = newScale;
        panX = focusX - worldX * scale;
        panY = focusY - worldY * scale;
    }

    public void reset() {
        scale = 1f;
        panX = 0f;
        panY = 0f;
    }
}
