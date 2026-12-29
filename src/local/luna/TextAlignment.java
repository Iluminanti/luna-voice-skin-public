package local.luna;

/** Position the visible glyph edge, independent of the font's side bearings. */
final class TextAlignment {
    private TextAlignment() { }
    // Antonio Regular, 2048 units/em. Ů reaches 2275 units above the
    // baseline and the comma drops 344 below. Keep this envelope fixed
    // across a turn, even when the visible text contains no accents.
    static int lineHeight(float size) { return Math.max(1, (int) Math.ceil(size * 1.4f)); }
    static int lineBaseline(float size) {
        return Math.round((lineHeight(size) + size * (2275 - 344) / 2048f) / 2);
    }

    static float dockGap(float available, int questionHeight, int answerHeight) {
        return Math.max(0, (available - questionHeight - answerHeight) / 3f);
    }

    static int viewport(int available, int row) {
        return available < row ? available : available / row * row;
    }

    static float origin(float edge, int inkLeft, int inkRight, boolean right) {
        return edge - (right ? inkRight : inkLeft);
    }
    static float baseline(float top, int inkTop) { return top - inkTop; }
}
