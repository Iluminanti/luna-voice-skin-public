package local.luna;

public final class TextRevealCheck {
    public static void main(String[] args) {
        TextReveal reveal = new TextReveal();
        String first = "Computer, status report from the bridge.";
        require(reveal.advance(first, 1000, true) == 0, "briefly buffers incoming text");
        require(reveal.advance(first, 1199, true) == 0, "does not reveal before the buffer delay");
        require(reveal.advance(first, 1200, true) == 1, "starts one character at a time");
        int partial = reveal.advance(first, 1300, true);
        require(partial > 1 && partial < first.length(), "does not reveal a complete incoming sentence at once");
        String longer = first + " All systems operational.";
        int appended = reveal.advance(longer, 1400, true);
        require(appended > partial && appended < longer.length(), "appended chunks join the same reveal");
        require(reveal.advance(longer, 5000, true) == longer.length(), "backlog eventually completes");
        require(reveal.advance("Corrected", 6000, true) == 0, "replaced text starts a new reveal");
        reveal.reset();
        String emoji = "🚀 online";
        require(reveal.advance(emoji, 0, true) == 0, "buffers before reveal");
        require(reveal.advance(emoji, 200, true) == 2, "does not split a surrogate pair");
        require(reveal.advance(emoji, 201, false) == emoji.length(), "disabled animation shows all text");
        reveal.reset();
        require(reveal.advance(first, 0, true) == 0, "new session resets progress");
        String longText = new String(new char[4000]).replace('\0', 'a');
        reveal.reset();
        reveal.advance(longText, 0, true);
        reveal.advance(longText, 200, true);
        require(reveal.advance(longText, 3200, true) == longText.length(), "large backlog catches up promptly");
        System.out.println("LUNA streamed text reveal passed");
    }
    private static void require(boolean ok, String label) { if (!ok) throw new AssertionError(label); }
}
