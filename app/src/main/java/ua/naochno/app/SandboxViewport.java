package ua.naochno.app;

final class SandboxViewport {
    private static final float MIN_SCALE = 0.5f;
    private static final float MAX_SCALE = 3f;

    private float scale = 1f;
    private float panX;
    private float panY;

    float getScale() {
        return scale;
    }

    float getPanX() {
        return panX;
    }

    float getPanY() {
        return panY;
    }

    float screenToWorldX(float x) {
        return (x - panX) / scale;
    }

    float screenToWorldY(float y) {
        return (y - panY) / scale;
    }

    float worldToScreenX(float x) {
        return x * scale + panX;
    }

    float worldToScreenY(float y) {
        return y * scale + panY;
    }

    void panBy(float dx, float dy) {
        panX += dx;
        panY += dy;
    }

    void zoomAround(float factor, float focusX, float focusY) {
        if (!(factor > 0f)) {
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

    void reset() {
        scale = 1f;
        panX = 0f;
        panY = 0f;
    }
}
