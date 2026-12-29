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
            int row = TextAlignment.lineHeight(size), base = TextAlignment.lineBaseline(size);
            float top = base - 2275 * size / 2048f;
            float bottom = row - base - 344 * size / 2048f;
            require(top >= 0 && bottom >= 0 && Math.abs(top - bottom) <= 1,
                "Antonio accents and descenders centred to the nearest pixel");
            require(TextAlignment.viewport(3 * row - 1, row) == 2 * row, "no partial next row");
            require(TextAlignment.viewport(3 * row, row) == 3 * row, "exact fit");
        }
        require(TextAlignment.lineHeight(20) == 28 && TextAlignment.lineHeight(16) == 23,
            "original row heights");
        for (int rows : new int[]{1, 2}) {
            int question = TextAlignment.lineHeight(15), answer = rows * TextAlignment.lineHeight(18);
            float gap = TextAlignment.dockGap(115 - 30, question, answer);
            if (rows == 2) require(gap == 4f, "four units between Docked blocks");
            float blue = 30 + gap, orange = blue + question + gap;
            require(gap > 0 && Math.abs(115 - orange - answer - gap) < .001f,
                "three equal gaps between the fixed badge and meter");
        }
        System.out.println("LUNA text edge alignment passed");
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
