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
        System.out.println("LUNA text edge alignment passed");
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
