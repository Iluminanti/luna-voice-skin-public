package local.luna;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;
import java.util.function.Supplier;

final class LunaView extends View {
    private static final int PEACH = 0xfffcc19f, MUTED = 0xffd19f84,
        BLUE = 0xff8899ff, AMBER = 0xffff9900;
    private static final float[] RAIL = {0, .423f, .433f, .50f, .51f, .824f, .834f, .96f, .97f, 1};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path mark = new Path();
    private final Supplier<LunaPlugin.Frame> source;
    private final Typeface font, bold;
    private final boolean docked;
    private final float density;
    private final Readout command = new Readout(), answer = new Readout(), tool = new Readout();
    private boolean darkTheme;
    private boolean animate;
    private LunaPlugin.Frame retained;
    private float envelope;
    private long lastFrameAt;
    private String previousPhase = "";
    private int backdrop, primary, secondary, received, sent, accent, grid;
    private static final String FULL = "full", DOCKED = "docked";

    LunaView(Context context, Supplier<LunaPlugin.Frame> source, String fontPath, boolean docked, boolean darkTheme) {
        super(context);
        this.source = source;
        this.docked = docked;
        this.darkTheme = darkTheme;
        density = getResources().getDisplayMetrics().density;
        font = Typeface.createFromFile(fontPath);
        bold = Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 700, false) : Typeface.create(font, Typeface.BOLD);
        makeMark();
    }

    void setDarkTheme(boolean darkTheme) {
        this.darkTheme = darkTheme;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        LunaPlugin.Frame current = source.get();
        boolean visible = (docked ? DOCKED : FULL).equals(current.mode);
        if (visible) retained = current;
        if (retained == null) return;
        long now = SystemClock.uptimeMillis();
        if (!retained.phase.equals(previousPhase)) {
            previousPhase = retained.phase;
            envelope = 0;
        }
        float elapsed = Math.min(120, Math.max(0, now - lastFrameAt));
        float target = retained.reactive && isVoice(retained.phase) ? Math.max(0, retained.level) : 0;
        envelope += (target - envelope) * (1 - (float) Math.exp(-elapsed / 85));
        lastFrameAt = now;
        animate = Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled();
        palette(retained);
        canvas.save();
        canvas.scale(density, density);
        float width = getWidth() / density, height = getHeight() / density;
        if (docked) drawDocked(canvas, width, height, retained, now);
        else drawFull(canvas, width, height, retained, now);
        canvas.restore();
        if (visible) postInvalidateDelayed("idle".equals(retained.phase) && now - retained.openedAt > 530 ? 90 : 32);
    }

    private void palette(LunaPlugin.Frame frame) {
        boolean dark = "dark".equals(frame.theme) || (!"light".equals(frame.theme) && darkTheme);
        backdrop = dark ? Color.BLACK : 0xfffff3e8;
        primary = dark ? PEACH : 0xff653b27;
        secondary = dark ? MUTED : 0xff714c3b;
        received = dark ? BLUE : 0xff404f9f;
        sent = dark ? AMBER : 0xff854300;
        accent = dark ? BLUE : 0xff404f9f;
        grid = blend(backdrop, accent, .25f);
    }

    private void drawFull(Canvas c, float w, float h, LunaPlugin.Frame f, long now) {
        c.drawColor(alpha(backdrop, f.background));
        boolean compact = h <= 460;
        float left = clamp(w * .05f, 14, 64), right = w - left, width = right - left;
        float y = compact ? 10 : clamp(h * .038f, 16, 50);
        float header = clamp(h * .05f, 28, 54);
        drawMasthead(c, left, right, y + header / 2, f.textScale, width);
        y += header + (compact ? 6 : clamp(h * .022f, 8, 26));
        float title = clamp(Math.min(w * .045f, h * .053f), 18, 48);
        float titleSize = Math.min(title * f.textScale, width / 8.3f);
        float subtitle = clamp(w * .0175f, 10, 15) * f.textScale;
        float titleHeight = boldTextHeight(titleSize);
        float subtitleHeight = boldTextHeight(subtitle);
        caption(c, "COMMUNICATIONS", left, y + titleHeight / 2, titleSize, titleColor(), Paint.Align.LEFT, true);
        y += titleHeight + subtitle * .35f;
        float intro = animate ? clamp((now - f.openedAt - 140) / 170f, 0, 1) : 1;
        caption(c, "LUNA COMPUTER ACCESS", left, y + subtitleHeight / 2, subtitle,
            alpha(secondary, intro), Paint.Align.LEFT, true);
        float bandGap = compact ? 8 : clamp(h * .018f, 8, 20);
        y += subtitleHeight + bandGap;
        float seam = clamp(w * .0065f, 4, 8), band = clamp(h * .004f, 3, 6);
        float usable = width - seam * 2;
        rectangle(c, left, y, left + usable * .68f, y + band, primary);
        rectangle(c, left + usable * .68f + seam, y, left + usable * .77f + seam, y + band, primary);
        rectangle(c, left + usable * .77f + seam * 2, y, right, y + band, primary);
        y += band + bandGap;

        float dialogSize = (compact ? 19 : clamp(Math.min(w * .0515f, h * .06f), 20, 48)) * f.textScale;
        float foot = h - clamp(h * .046f, 16, 58) - 25;
        float dialColumn = Math.max(60, width * .28f);
        float dial = Math.min(dialColumn, compact ? 62 : clamp(h * .24f, 64, 230));
        float labelSize = clamp(w * .020f, 11, 18) * f.textScale;
        float heading = Math.max(labelSize * 1.65f, compact ? 21 : clamp(h * .045f, 25, 50));
        float tableHeight = Math.min(Math.max(dial + 14, heading + labelSize * 2.4f),
            Math.max(heading + 24, foot - y - dialogSize - 48));
        drawTable(c, left, y, width, dialColumn, Math.min(dial, tableHeight - 9), tableHeight, heading, labelSize, f, now);
        float dialogTop = y + tableHeight + (compact ? 12 : clamp(h * .032f, 16, 38));
        float dialogBottom = foot - (compact ? 12 : clamp(h * .047f, 20, 52));
        drawDialog(c, left, dialogTop, width, dialogBottom, dialogSize, labelSize, f);
        drawRail(c, left, right, foot, f, labelSize);
    }

    private void drawMasthead(Canvas c, float left, float right, float y, float scale, float width) {
        float size = Math.min(13 * scale, width / 23f);
        caption(c, "STARFLEET", left, y, size, accent, Paint.Align.LEFT, false);
        float markX = left + measure("STARFLEET", size, font) + 5;
        c.save();
        c.translate(markX, y - 5);
        c.scale(8f / 24, 11f / 32);
        fill(accent);
        c.drawPath(mark, paint);
        c.restore();
        caption(c, "HABITAT OPERATIONS", markX + 13, y, size, accent, Paint.Align.LEFT, false);
        caption(c, "LCARS", right, y, size, secondary, Paint.Align.RIGHT, true);
    }

    private void drawTable(Canvas c, float x, float y, float width, float column, float dial,
                           float height, float heading, float labelSize, LunaPlugin.Frame f, long now) {
        float divider = x + column, right = x + width, bottom = y + height;
        float centerX = x + column / 2, centerY = y + height / 2;
        int gridCells = 12;
        float radius = dial / 2, pitch = dial / gridCells;
        float gridLeft = centerX - radius, gridTop = centerY - radius;
        c.save();
        c.clipRect(x, y, divider, bottom);
        int lattice = blend(backdrop, accent, .16f);
        for (int i = 0; i <= gridCells; i++) {
            float gridX = gridLeft + i * pitch, gridY = gridTop + i * pitch;
            line(c, gridX, gridTop, gridX, gridTop + dial, lattice, .65f);
            line(c, gridLeft, gridY, gridLeft + dial, gridY, lattice, .65f);
        }
        drawDial(c, centerX, centerY, radius, f, now, true);
        c.restore();
        line(c, x, y, right, y, grid, 1);
        line(c, x, bottom, right, bottom, grid, 1);
        line(c, x, y, x, bottom, grid, 1);
        line(c, right, y, right, bottom, grid, 1);
        line(c, divider, y, divider, bottom, grid, 1);
        line(c, divider, y + heading, right, y + heading, grid, 1);

        float rightWidth = width - column, cell = rightWidth / 3;
        float codeWidth = Math.min(rightWidth * .32f, Math.max(52, 5.2f * labelSize));
        rectangle(c, divider + .5f, y + .5f, divider + codeWidth, y + heading - .5f, accent);
        caption(c, "04-COM", divider + codeWidth / 2, y + heading / 2,
            Math.min(labelSize, codeWidth / 4.7f), backdrop, Paint.Align.CENTER, true);
        float nameX = divider + codeWidth + 8;
        caption(c, "COM LINK", nameX, y + heading / 2,
            Math.min(labelSize, Math.max(8, (right - nameX - 12) / 11f)), accent, Paint.Align.LEFT, true);
        caption(c, status(f, now), right - 9, y + heading / 2,
            Math.min(labelSize, rightWidth / 14), signal(f), Paint.Align.RIGHT, true);
        float readoutY = y + heading + (height - heading) * .5f;
        drawMetric(c, divider, y + heading, bottom, readoutY, cell, "RX PEAK", percent(f.rx),
            "listening".equals(f.phase), labelSize, f, "RX TIME", duration(f.rxMillis + ("listening".equals(f.phase) ? Math.max(0, now - f.phaseAt) : 0)));
        drawMetric(c, divider + cell, y + heading, bottom, readoutY, cell, "TX PEAK", percent(f.tx),
            "responding".equals(f.phase), labelSize, f, "TX TIME", duration(f.txMillis + ("responding".equals(f.phase) ? Math.max(0, now - f.phaseAt) : 0)));
        long seconds = Math.max(0, ("idle".equals(f.phase) && f.phaseAt > f.openedAt ? f.phaseAt : now) - f.openedAt) / 1000;
        drawMetric(c, divider + 2 * cell, y + heading, bottom, readoutY, cell,
            "LINK TIME", two(seconds / 60) + ":" + two(seconds % 60), false, labelSize, f, "PROCESS", f.processMillis < 0 ? "—" : duration(f.processMillis));
    }

    private void drawMetric(Canvas c, float x, float top, float bottom, float y, float width,
                            String label, String value, boolean active, float labelSize, LunaPlugin.Frame f,
                            String detail, String detailValue) {
        if (active) {
            rectangle(c, x + .5f, top + .5f, x + width, bottom, blend(backdrop, signal(f), .12f));
        }
        line(c, x, top, x, bottom, grid, 1);
        float inset = clamp(width * .09f, 6, 18);
        float availableWidth = Math.max(1, width - inset * 2);
        float cellHeight = Math.max(1, bottom - top);
        float captionSize = Math.min(labelSize, Math.min(availableWidth / 5.2f, cellHeight * .11f));
        float valueSize = Math.min(labelSize * 2.2f, Math.min(availableWidth / 3.8f, cellHeight * .21f));
        float detailSize = Math.min(labelSize * .95f, Math.min(availableWidth / 5.2f, cellHeight * .10f));
        float detailValueSize = Math.min(labelSize * 1.35f, Math.min(availableWidth / 3.8f, cellHeight * .15f));
        boolean showDetail = cellHeight > labelSize * 4.3f;
        float labelHeight = boldTextHeight(captionSize);
        float valueHeight = boldTextHeight(valueSize);
        float detailHeight = boldTextHeight(detailSize);
        float detailValueHeight = boldTextHeight(detailValueSize);
        float pairGap = Math.max(1, captionSize * .20f);
        float groupGap = Math.max(captionSize * .65f, cellHeight * .06f);
        float contentHeight = labelHeight + pairGap + valueHeight;
        if (showDetail) contentHeight += groupGap + detailHeight + pairGap + detailValueHeight;
        // Fit the complete stack inside the cell when the host enlarges text.
        float fit = Math.min(1, cellHeight * .86f / Math.max(1, contentHeight));
        captionSize *= fit;
        valueSize *= fit;
        detailSize *= fit;
        detailValueSize *= fit;
        labelHeight *= fit;
        valueHeight *= fit;
        detailHeight *= fit;
        detailValueHeight *= fit;
        pairGap *= fit;
        groupGap *= fit;
        contentHeight *= fit;
        float rowY = top + (cellHeight - contentHeight) / 2;
        int mainColor = active ? signal(f) : primary;
        int labelColor = active ? signal(f) : secondary;
        caption(c, label, x + inset, rowY + labelHeight / 2, captionSize,
            labelColor, Paint.Align.LEFT, true);
        rowY += labelHeight + pairGap;
        caption(c, value, x + inset, rowY + valueHeight / 2, valueSize,
            mainColor, Paint.Align.LEFT, true);
        rowY += valueHeight + groupGap;
        if (showDetail) {
            caption(c, detail, x + inset, rowY + detailHeight / 2, detailSize,
                alpha(labelColor, .8f), Paint.Align.LEFT, true);
            rowY += detailHeight + pairGap;
            caption(c, detailValue, x + inset, rowY + detailValueHeight / 2, detailValueSize,
                alpha(mainColor, .75f), Paint.Align.LEFT, true);
        }
    }

    private void drawDial(Canvas c, float x, float y, float r, LunaPlugin.Frame f, long now, boolean full) {
        int phaseColor = signal(f);
        long opening = now - f.openedAt;
        long sincePhase = now - f.phaseAt;
        boolean holding = "idle".equals(f.phase) && f.phaseAt > f.openedAt;
        float unfold = animate ? ease(opening / 460f) : 1;
        float close = 1;
        if (full) {
            float axis = r * .93f, centerGap = r * .19f;
            int axisColor = alpha(secondary, .54f);
            line(c, x - axis, y, x - centerGap, y, axisColor, .7f);
            line(c, x + centerGap, y, x + axis, y, axisColor, .7f);
            line(c, x, y - axis, x, y - centerGap, axisColor, .7f);
            line(c, x, y + centerGap, x, y + axis, axisColor, .7f);
            caption(c, "RX", x - r * .9f, y - r * .8f, Math.max(6, r * .12f) * f.textScale,
                "listening".equals(f.phase) ? accent : alpha(accent, .50f), Paint.Align.LEFT, true);
            caption(c, "TX", x + r * .9f, y - r * .8f, Math.max(6, r * .12f) * f.textScale,
                "responding".equals(f.phase) ? accent : alpha(accent, .50f), Paint.Align.RIGHT, true);
        }
        if (close <= 0) return;
        c.save();
        c.scale(.08f + .92f * unfold, .08f + .92f * unfold, x, y);
        float turn = animate ? opening * .006f % 360 : 0;
        float breath = animate ? .5f + .5f * (float) Math.sin(opening / 1000f * Math.PI) : .5f;
        boolean rxActive = "listening".equals(f.phase), txActive = "responding".equals(f.phase);
        float rxLight = rxActive ? 1 : txActive ? .5f : .75f;
        float txLight = txActive ? 1 : rxActive ? .5f : .75f;
        float voiceDim = f.reactive ? envelope * .25f : 0;
        float scale = 1 + (f.reactive ? envelope * .018f : 0);
        c.scale(scale, scale, x, y);
        segments(c, x, y, r * .825f, turn, 3, 70, alpha(received, rxLight * (.60f + .16f * breath) - (rxActive ? voiceDim : 0)), 2.2f);
        segments(c, x, y, r * .74f, -turn * .7f + 12, 3, 84, alpha(received, rxLight * (.48f + .16f * breath)), 2.5f);
        segments(c, x, y, r * .635f, -turn * .7f + 34, 3, 70, alpha(received, rxLight * (.36f + .12f * breath)), r * .11f);
        arc(c, x, y, r * .635f, -turn * .7f + 140, 38, alpha(sent, txLight * (.44f + .14f * breath)), r * .11f);
        segments(c, x, y, r * .455f, turn * 1.1f, 3, 72, alpha(sent, txLight * (.66f + .14f * breath) - (txActive ? voiceDim : 0)), 2.3f);
        segments(c, x, y, r * .355f, -turn * .9f + 14, 3, 64, alpha(received, rxLight * (.48f + .15f * breath)), 2.1f);
        segments(c, x, y, r * .304f, turn * 1.1f + 34, 3, 48, alpha(received, rxLight * (.42f + .16f * breath)), 2.1f);
        segments(c, x, y, r * .22f, 0, 2, 45, alpha(sent, txLight * (.58f + .20f * breath)), 2.5f);
        if (animate && "processing".equals(f.phase) && sincePhase >= 2000) {
            float sweep = (sincePhase - 2000) % 3200 / 3200f;
            arc(c, x, y, r * .56f, -90 + 360 * sweep, 25, alpha(accent, .35f), 1.2f);
        }
        arc(c, x, y, r * .14f, 0, 360, alpha(sent, .32f + .13f * breath), 1f);
        arc(c, x, y, r * .08f, 0, 360, alpha(sent, .55f + .20f * breath), 1.5f);
        fill(alpha(sent, .58f + .22f * breath));
        c.drawCircle(x, y, r * .024f, paint);
        c.restore();
        if (animate && !holding) {
            reveal(c, x, y, r * .33f, opening, primary);
            reveal(c, x, y, r * .62f, opening - 36, sent);
            reveal(c, x, y, r * .94f, opening - 72, accent);
        }
    }

    private void reveal(Canvas c, float x, float y, float radius, long elapsed, int color) {
        if (elapsed < 0 || elapsed > 460) return;
        float t = elapsed / 460f;
        float intensity = (float) Math.sin(Math.PI * t);
        segments(c, x, y, radius * (.08f + .96f * ease(t)), -14, 3, 98,
            alpha(color, intensity), 2.4f - t * 1.3f);
    }

    private void drawDialog(Canvas c, float x, float top, float w, float bottom, float size,
                            float labelSize, LunaPlugin.Frame f) {
        if (bottom <= top) return;
        float y = top;
        c.save();
        c.clipRect(x, top, x + w, bottom);
        labelSize *= .9f;
        if (!f.command.isEmpty()) {
            caption(c, "VOICE INPUT", x, y + labelSize / 2, labelSize, alpha(received, .76f), Paint.Align.LEFT, true);
            y += labelSize + Math.max(3, labelSize * .35f);
            float limit = f.answer.isEmpty() ? bottom : Math.min(bottom, top + (bottom - top) * .42f);
            y = command.draw(c, f.command, x, y, w, limit, size * .79f, received, false, false) + size * .5f;
        }
        if (!f.answer.isEmpty() && y < bottom) {
            caption(c, "LUNA RESPONSE", x, y + labelSize / 2, labelSize, alpha(sent, .76f), Paint.Align.LEFT, true);
            y += labelSize + Math.max(3, labelSize * .35f);
            y = answer.draw(c, f.answer, x, y, w, bottom, size, sent, f.streaming, true);
        }
        if (!f.tool.isEmpty() && y + labelSize < bottom) {
            tool.draw(c, f.tool, x, y + 3, w, bottom, labelSize, secondary, false, false);
        }
        c.restore();
    }

    private void drawRail(Canvas c, float left, float right, float y, LunaPlugin.Frame f, float labelSize) {
        int phaseColor = signal(f);
        float w = right - left;
        for (int i = 0; i < RAIL.length; i += 2) {
            rectangle(c, left + w * RAIL[i], y, left + w * RAIL[i + 1], y + 4, alpha(phaseColor, .21f));
            float active = Math.min(RAIL[i + 1], envelope);
            if (active > RAIL[i]) rectangle(c, left + w * RAIL[i], y, left + w * active, y + 4, phaseColor);
        }
        String label = "listening".equals(f.phase) ? "RX · LIVE LEVEL"
            : "responding".equals(f.phase) ? "TX · LIVE LEVEL" : "AUDIO LEVEL";
        caption(c, label, left, y + 17, labelSize, phaseColor, Paint.Align.LEFT, true);
        caption(c, f.level >= 0 && isVoice(f.phase) ? percent(Math.round(envelope * 100)) : "—",
            right, y + 17, labelSize, phaseColor, Paint.Align.RIGHT, true);
    }

    private void drawDocked(Canvas c, float w, float h, LunaPlugin.Frame f, long now) {
        fill(alpha(backdrop, .94f));
        rect.set(1, 1, w - 1, h - 1);
        c.drawRoundRect(rect, 9, 9, paint);
        line(c, 9, 1, w - 9, 1, accent, 2);
        float rim = Math.min(h * .31f, w * .12f);
        drawDial(c, rim + 12, h / 2, rim, f, now, false);
        float left = rim * 2 + 23;
        float size = Math.min(13 * f.textScale, (w - left) / 11f);
        caption(c, "04-COM · " + status(f, now), left, size + 8, size, signal(f), Paint.Align.LEFT, true);
        drawDialog(c, left, size * 2 + 12, w - left - 12, h - 12,
            Math.min(18 * f.textScale, h / 4.5f), size * .73f, f);
    }

    private void makeMark() {
        mark.moveTo(12, 1);
        mark.cubicTo(9.8f, 7.4f, 6.4f, 16.8f, 1.8f, 29.5f);
        mark.cubicTo(5.2f, 27.1f, 8.7f, 25.8f, 12, 25.8f);
        mark.cubicTo(15.4f, 25.8f, 18.8f, 27.1f, 22.2f, 29.5f);
        mark.cubicTo(17.6f, 16.8f, 14.2f, 7.4f, 12, 1);
        mark.close();
        mark.moveTo(12, 11);
        float[] star = {13.2f,14.2f,16.5f,14.4f,13.9f,16.4f,14.9f,19.5f,12,17.7f,
            9.1f,19.5f,10.1f,16.4f,7.5f,14.4f,10.8f,14.2f};
        for (int i = 0; i < star.length; i += 2) mark.lineTo(star[i], star[i + 1]);
        mark.close();
        mark.setFillType(Path.FillType.EVEN_ODD);
    }

    private int signal(LunaPlugin.Frame f) {
        switch (f.phase) {
            case "listening": return received;
            case "processing": return accent;
            case "responding": return sent;
            case "idle": return f.phaseAt > f.openedAt ? sent : accent;
            default: return primary;
        }
    }

    private int titleColor() { return backdrop == Color.BLACK ? AMBER : 0xff854300; }

    private static String status(LunaPlugin.Frame f, long now) {
        switch (f.phase) {
            case "listening": return "RECEIVING";
            case "processing": return "PROCESSING";
            case "responding": return "TRANSMITTING";
            default: return f.phaseAt > f.openedAt || now - f.openedAt > 800 ? "CHANNEL CLOSED" : "ESTABLISHING";
        }
    }

    private static boolean isVoice(String phase) { return "responding".equals(phase) || "listening".equals(phase); }
    private static String percent(int level) { return level < 0 ? "—" : level + "%"; }
    private static String duration(long millis) { return String.format(java.util.Locale.US, "%.1f s", millis / 1000f); }
    private static String two(long value) { return value < 10 ? "0" + value : Long.toString(value); }
    private static float clamp(float value, float low, float high) { return LunaPlugin.clamp(value, low, high); }
    private static float ease(float x) { float t = clamp(x, 0, 1); return t * t * (3 - 2 * t); }
    private static int alpha(int color, float a) { return (color & 0x00ffffff) | (Math.round(255 * clamp(a, 0, 1)) << 24); }
    private static int blend(int base, int tint, float mix) {
        return Color.rgb((int) (Color.red(base) * (1 - mix) + Color.red(tint) * mix),
            (int) (Color.green(base) * (1 - mix) + Color.green(tint) * mix),
            (int) (Color.blue(base) * (1 - mix) + Color.blue(tint) * mix));
    }

    private void segments(Canvas c, float x, float y, float r, float start, int count, float span, int color) {
        segments(c, x, y, r, start, count, span, color, 1.7f);
    }

    private void segments(Canvas c, float x, float y, float r, float start, int count, float span, int color, float stroke) {
        for (int i = 0; i < count; i++) arc(c, x, y, r, start + i * (360f / count), span - i * 8, color, stroke);
    }

    private void arc(Canvas c, float x, float y, float r, float start, float sweep, int color, float stroke) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke * 1.15f * 1.15f);
        paint.setColor(color);
        rect.set(x - r, y - r, x + r, y + r);
        c.drawArc(rect, start, sweep, false, paint);
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void rectangle(Canvas c, float x1, float y1, float x2, float y2, int color) {
        fill(color);
        c.drawRect(x1, y1, x2, y2, paint);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float stroke) {
        fill(color);
        paint.setStrokeWidth(stroke);
        c.drawLine(x1, y1, x2, y2, paint);
    }

    private float measure(String text, float size, Typeface typeface) {
        paint.setTextSize(size);
        paint.setTypeface(typeface);
        return paint.measureText(text);
    }

    private float boldTextHeight(float size) {
        paint.setTypeface(bold);
        paint.setTextSize(size);
        return paint.descent() - paint.ascent();
    }

    private void caption(Canvas c, String text, float x, float centerY, float size,
                         int color, Paint.Align align, boolean heavy) {
        fill(color);
        paint.setTypeface(heavy ? bold : font);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        c.drawText(text, x, centerY - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private final class Readout {
        private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private StaticLayout layout;
        private String text;
        private float size;
        private int width;
        private boolean wasStreaming;
        private long readingSince;
        private int pageHeight = -1;
        private int[] pageLines = new int[] {0};

        float draw(Canvas c, String value, float x, float y, float w, float bottom,
                   float textSize, int color, boolean followEnd, boolean paginate) {
            if (bottom <= y || w < 1) return y;
            int columns = Math.max(1, (int) w);
            if (!value.equals(text) || width != columns || size != textSize) {
                text = value;
                readingSince = SystemClock.uptimeMillis();
                pageHeight = -1;
                width = columns;
                size = textSize;
                paint.setTypeface(font);
                paint.setTextSize(size);
                float naturalHeight = paint.descent() - paint.ascent();
                float extraLeading = Math.max(0, textSize * 1.25f - naturalHeight);
                layout = StaticLayout.Builder.obtain(value, 0, value.length(), paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                    .setLineSpacing(extraLeading, 1f).build();
            }
            long now = SystemClock.uptimeMillis();
            if (wasStreaming && !followEnd) readingSince = now;
            wasStreaming = followEnd;
            float offset = 0;
            if (followEnd) {
                offset = Math.max(0, layout.getHeight() - (bottom - y));
            } else if (paginate && layout.getHeight() > bottom - y) {
                // Show each complete screenful in turn while the host holds the overlay.
                int height = Math.max(1, (int) (bottom - y));
                if (pageHeight != height) {
                    pageHeight = height;
                    int lines = layout.getLineCount();
                    int[] starts = new int[lines];
                    int pages = 1, firstLine = 0;
                    while (firstLine < lines) {
                        int next = Math.max(firstLine + 1,
                            layout.getLineForVertical(layout.getLineTop(firstLine) + height));
                        if (next >= lines) break;
                        starts[pages++] = next;
                        firstLine = next;
                    }
                    pageLines = java.util.Arrays.copyOf(starts, pages);
                }
                int page = (int) ((Math.max(0, now - readingSince) / 4500) % pageLines.length);
                offset = layout.getLineTop(pageLines[page]);
            }
            paint.setColor(color);
            c.save();
            c.clipRect(x, y, x + w, bottom);
            c.translate(x, y - offset);
            layout.draw(c);
            c.restore();
            return Math.min(bottom, y + layout.getHeight());
        }
    }
}
