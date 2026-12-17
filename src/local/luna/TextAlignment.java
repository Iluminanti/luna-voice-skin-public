package local.luna;

/** Position the visible glyph edge, independent of the font's side bearings. */
final class TextAlignment {
    private TextAlignment() { }
    static float origin(float edge, int inkLeft, int inkRight, boolean right) {
        return edge - (right ? inkRight : inkLeft);
    }
    static float baseline(float top, int inkTop) { return top - inkTop; }
}
