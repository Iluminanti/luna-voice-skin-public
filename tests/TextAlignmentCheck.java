package local.luna;

public final class TextAlignmentCheck {
    public static void main(String[] args) {
        float leftEdge = 40, rightEdge = 240;
        int rxLeft = 2, rxRight = 19, txLeft = 1, txRight = 17;
        float rx = TextAlignment.origin(leftEdge, rxLeft, rxRight, false);
        float tx = TextAlignment.origin(rightEdge, txLeft, txRight, true);
        require(rx + rxLeft == leftEdge, "RX visible ink starts at its inset");
        require(tx + txRight == rightEdge, "TX visible ink ends at matching inset");
        float topEdge = 40;
        float rxBaseline = TextAlignment.baseline(topEdge, -10);
        float txBaseline = TextAlignment.baseline(topEdge, -12);
        require(rxBaseline - 10 == topEdge && txBaseline - 12 == topEdge,
            "both visible tops align even when glyph ascents differ");
        float title = TextAlignment.origin(leftEdge, 3, 300, false);
        float subtitle = TextAlignment.origin(leftEdge, 1, 150, false);
        require(title + 3 == subtitle + 1, "title and subtitle visible left edges align");
        for (float size : new float[]{8, 12, 15, 16, 18, 20, 26.7f, 35, 48, 96}) {
            int row = TextAlignment.lineHeight(size), base = TextAlignment.lineBaseline(size, row);
            float top = base - 2275 * size / 2048f;
            float bottom = row - base - 344 * size / 2048f;
            require(top >= 0 && bottom >= 0 && Math.abs(top - bottom) <= 1,
                "Antonio accents and descenders centred to the nearest pixel");
            require(TextAlignment.viewport(3 * row - 1, row) == 2 * row, "no partial next row");
            require(TextAlignment.viewport(3 * row, row) == 3 * row, "exact fit");
        }
        for (int step = 32; step <= 384; step++) {
            float size = step / 4f;
            int row = TextAlignment.fullLineHeight(size);
            int base = TextAlignment.lineBaseline(size, row);
            require(row >= size * 1.3f && row <= TextAlignment.lineHeight(size),
                "Full stays between the requested and previous spacing");
            require(base >= 2275 * size / 2048f && row - base >= 344 * size / 2048f,
                "Full preserves accents and descenders");
        }
        require(TextAlignment.fullLineHeight(40) == 52 && TextAlignment.lineHeight(40) == 56,
            "Full at 130% and Docked at 140%");
        require(TextAlignment.lineHeight(20) == 28 && TextAlignment.lineHeight(16) == 23,
            "original row heights");
        require(TextAlignment.dockHeight(1) == 140 && TextAlignment.dockGap(85, 1) == 4,
            "original Docked geometry at normal scale");
        for (float scale : new float[]{.5f, .8f, 1, 1.1f, 1.4f, 2}) {
            int height = TextAlignment.dockHeight(scale);
            float gap = TextAlignment.dockGap(height - 55, scale);
            float blue = 30 + gap + 1;
            float orange = blue + TextAlignment.lineHeight(TextAlignment.dockQuestionSize(scale)) + gap - 2;
            if (scale == 1) require(blue == 35 && orange == 58, "match Long with optical offsets");
            require(gap >= 4 && orange + 2 * TextAlignment.lineHeight(TextAlignment.dockAnswerSize(scale))
                <= height - 25, "two complete reply rows above the meter");
        }
        System.out.println("LUNA text edge alignment passed");
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
