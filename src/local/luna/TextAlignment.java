package local.luna;

/** Position the visible glyph edge, independent of the font's side bearings. */
final class TextAlignment {
    private TextAlignment() { }
    // Antonio Regular, 2048 units/em. Ů reaches 2275 units above the
    // baseline and the comma drops 344 below. Keep this envelope fixed
    // across a turn, even when the visible text contains no accents.
    static int lineHeight(float size) { return Math.max(1, (int) Math.ceil(size * 1.4f)); }
    static int fullLineHeight(float size) {
        // Integer baselines need enough whole pixels on both sides.
        int ink = (int) Math.ceil(2275 * size / 2048f) + (int) Math.ceil(344 * size / 2048f);
        return Math.max(ink, (int) Math.ceil(size * 1.3f));
    }

    static int lineBaseline(float size, int height) {
        return Math.round((height + size * (2275 - 344) / 2048f) / 2);
    }

    static float dockQuestionSize(float scale) { return Math.min(15 * scale, 22); }
    static float dockAnswerSize(float scale) { return Math.min(18 * scale, 26.7f); }

    // One question and two answer rows, regardless of the incoming text.
    static int dockRows(float scale) {
        return lineHeight(dockQuestionSize(scale)) + 2 * lineHeight(dockAnswerSize(scale));
    }

    static int dockHeight(float scale) {
        return 140 + Math.max(0, dockRows(scale) - dockRows(1));
    }

    static float dockGap(float available, float scale) {
        return Math.max(0, (available - dockRows(scale)) / 3f);
    }

    static int viewport(int available, int row) {
        return available < row ? available : available / row * row;
    }

    static float origin(float edge, int inkLeft, int inkRight, boolean right) {
        return edge - (right ? inkRight : inkLeft);
    }
    static float baseline(float top, int inkTop) { return top - inkTop; }
}
