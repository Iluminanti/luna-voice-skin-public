package local.luna;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.LineHeightSpan;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;
import java.util.function.Supplier;

final class LunaView extends View {
    private static final int PEACH = 0xfffcc19f, MUTED = 0xffd19f84,
        BLUE = 0xff8899ff, AMBER = 0xffff9900;
    private static final float TEXT_TRACKING = 0f;
    private static final float[] RAIL = {0, .423f, .433f, .50f, .51f, .824f, .834f, .96f, .97f, 1};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF rect = new RectF();
    private final Rect inkBounds = new Rect();
    private final Path mark = new Path();
    private final Supplier<LunaPlugin.Frame> source;
    private final String fontPath;
    private Typeface font, bold;
    private final boolean docked, fadeFromBlack;
    private long bootStart;
    private int blackFrames;
    private final float density;
    private final Readout command = new Readout(), answer = new Readout(), tool = new Readout();
    volatile boolean animate = true;
    private long nextChange;
    private final Runnable redraw = this::invalidate;
    private LunaPlugin.Frame retained;
    private float envelope;
    private final RadarMotion radarMotion = new RadarMotion();
    private final TelemetryText rxPeakText = new TelemetryText(), txPeakText = new TelemetryText();
    private final TelemetryText rxTimeText = new TelemetryText(), txTimeText = new TelemetryText();
    private final TelemetryText linkTimeText = new TelemetryText(), processText = new TelemetryText();
    private final TelemetryText liveLevelText = new TelemetryText();
    private long radarSession = Long.MIN_VALUE;
    private static final float[] RX_OUTER = {23, 7, 11, 8, 9, 42};
    private static final float[] THINK_OUTER = {32, 7, 19, 9, 24, 9};
    private static final float[] PASSIVE_OUTER = {30, 6, 24, 4, 2, 5, 16, 5, 3, 5};
    private static final float[] TX_INNER = {23, 10, 13, 9, 10, 35};
    private static final float[] PASSIVE_INNER = {9, 6, 21, 9, 13, 42};
    private static final float[] THINK_INNER = {27, 9, 21, 9, 24, 10};
    private static final float[] CENTER_INDEX = {14, 36};
    private static final float[] WAVE_DASH = {18, 7, 12, 13, 18, 7, 12, 13};
    private static final float[] TAIL_DASH = {22, 8, 20, 50};
    private static final float[] VOICE_PULSE = {14, 8, 25, 53};
    private static final float[] THINKING_PULSE = {17, 83};
    private final float[] outerPattern = new float[6], innerPattern = new float[6];
    private final float[] relayRxPattern = new float[4], relayTxPattern = new float[4];
    private int backdrop, primary, secondary, received, sent, accent, grid;
    private static final String FULL = "full", DOCKED = "docked";

    LunaView(Context context, Supplier<LunaPlugin.Frame> source, String fontPath, boolean docked, boolean fadeFromBlack, boolean opaque) {
        super(context);
        if (opaque) setBackgroundColor(android.graphics.Color.BLACK);
        this.source = source;
        this.docked = docked;
        this.fadeFromBlack = fadeFromBlack;
        density = getResources().getDisplayMetrics().density;
        this.fontPath = fontPath;
    }

    private void prepareGraphics() {
        if (font != null) return;
        halo.setShader(new RadialGradient(0, 0, 1,
            new int[]{AMBER, alpha(AMBER, .80f), alpha(AMBER, .32f), alpha(AMBER, .06f), alpha(AMBER, 0)},
            new float[]{0, .30f, .60f, .85f, 1}, Shader.TileMode.CLAMP));
        font = Typeface.createFromFile(fontPath);
        bold = Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 700, false) : Typeface.create(font, Typeface.BOLD);
        makeMark();
    }

    @Override protected void onDraw(Canvas canvas) {
        removeCallbacks(redraw);
        // Enable event notifications before sampling the frame to avoid missing an update.
        animate = Build.VERSION.SDK_INT >= 26 ? ValueAnimator.areAnimatorsEnabled()
            : android.provider.Settings.Global.getFloat(getContext().getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0;
        LunaPlugin.Frame current = source.get();
        boolean visible = (docked ? DOCKED : FULL).equals(current.mode);
        if (visible) retained = current;
        if (retained == null) return;
        if (retained.openedAt != radarSession) {
            radarSession = retained.openedAt;
            bootStart = fadeFromBlack ? -1 : radarSession;
            blackFrames = 0;
            radarMotion.startSession(radarSession);
            command.reset();
            answer.reset();
            tool.reset();
        }
        long now = SystemClock.uptimeMillis();
        nextChange = animate ? Long.MAX_VALUE : retained.nextLabelAt(now);
        // Give the host opaque frames before any moving content reaches the surface.
        // Keep the first opaque draw free of font loading and path construction.
        if (bootStart >= 0 || blackFrames > 0 || !animate || !visible) prepareGraphics();
        if (bootStart < 0) {
            if (visible && animate && blackFrames < 3) {
                blackFrames++;
                canvas.drawColor(Color.BLACK);
                postInvalidateOnAnimation();
                return;
            }
            bootStart = now;
        }
        radarMotion.step(now, retained.phase, Math.max(0, retained.level), retained.reactive, animate);
        envelope = radarMotion.level();
        palette();
        canvas.save();
        canvas.scale(density, density);
        float width = getWidth() / density, height = getHeight() / density;
        if (docked) drawDocked(canvas, width, height, retained, now);
        else drawFull(canvas, width, height, retained, now);
        canvas.restore();
        if (fadeFromBlack && animate && now - bootStart < 300)
            canvas.drawColor(alpha(Color.BLACK, 1 - ease((now - bootStart) / 300f)));
        if (visible && animate) postInvalidateOnAnimation();
        else if (visible && nextChange != Long.MAX_VALUE)
            postDelayed(redraw, Math.max(0, nextChange - SystemClock.uptimeMillis()));
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(redraw);
        super.onDetachedFromWindow();
    }

    private void palette() {
        // LUNA uses its approved dark LCARS palette regardless of host theme.
        backdrop = Color.BLACK;
        primary = PEACH;
        secondary = MUTED;
        received = BLUE;
        sent = AMBER;
        accent = BLUE;
        grid = blend(backdrop, accent, .25f);
    }

    private void drawFull(Canvas c, float w, float h, LunaPlugin.Frame f, long now) {
        c.drawColor(alpha(backdrop, f.background));
        boolean compact = h <= 460;
        float left = clamp(w * .05f, 14, 64), right = w - left, width = right - left;
        float y = compact ? 10 : clamp(h * .038f, 16, 50);
        float header = clamp(h * .05f, 28, 54);
        drawMasthead(c, left, right, y + header / 2, f.textScale, width);
        long age = now - bootStart;
        if (animate && f.background == 1 && age < 360)
            rectangle(c, 0, 0, w, y + header, alpha(backdrop, 1 - RadarMotion.boot(age, 100, true)));
        y += header + (compact ? 6 : clamp(h * .022f, 8, 26));
        // LCARS ACCESS is 49 px on the dashboard's 800 px design canvas.
        float title = clamp(w * .06125f, 18, 49);
        float titleSize = Math.min(title * f.textScale, width / 7.5f);
        float subtitle = clamp(w * .0175f, 10, 15) * f.textScale;
        float titleHeight = boldTextHeight(titleSize);
        float subtitleHeight = boldTextHeight(subtitle);
        // The rounded C reads inset next to the subtitle's straight L.
        revealCaption(c, "COMMUNICATIONS", left - 1.5f, y + titleHeight / 2, titleSize,
            titleColor(), animate ? (age - 110) / 230f : 1, 15, TEXT_TRACKING);
        y += titleHeight + subtitle * .35f;
        revealCaption(c, "LUNA COMPUTER ACCESS", left, y + subtitleHeight / 2, subtitle,
            secondary, animate ? (age - 285) / 290f : 1, 19, TEXT_TRACKING);
        float bandGap = compact ? 8 : clamp(h * .018f, 8, 20);
        y += subtitleHeight + bandGap;
        float seam = clamp(w * .0065f, 4, 8), band = clamp(h * .004f, 3, 6);
        float usable = width - seam * 2;
        float split = left + usable * .68f, end = left + usable * .77f + seam;
        rectangle(c, left, y, left + (split - left) * RadarMotion.boot(age, 180, animate), y + band, primary);
        rectangle(c, split + seam, y, split + seam + (end - split - seam) * RadarMotion.boot(age, 225, animate), y + band, primary);
        rectangle(c, end + seam, y, end + seam + (right - end - seam) * RadarMotion.boot(age, 270, animate), y + band, primary);
        y += band + bandGap;

        float dialogSize = (compact ? 19 : clamp(Math.min(w * .0515f, h * .06f), 20, 48)) * f.textScale;
        float foot = h - clamp(h * .046f, 16, 58) - 25;
        // Match --link-columns from the approved HTML and keep the chart square.
        float dialColumn = Math.max(90, Math.min(width * .28f, clamp(h * .24f, 90, 204)));
        float labelSize = clamp(w * .020f, 11, 18) * f.textScale;
        float heading = Math.max(labelSize * 1.65f, compact ? 21 : clamp(h * .045f, 25, 50));
        dialColumn = Math.min(dialColumn, Math.max(1, foot - y - dialogSize - 48));
        float tableHeight = dialColumn;
        heading = Math.min(heading, tableHeight * .26f);
        drawTable(c, left, y, width, dialColumn, dialColumn, tableHeight, heading, labelSize, f, now);
        float dialogTop = y + tableHeight + (compact ? 12 : clamp(h * .032f, 16, 38));
        float dialogBottom = foot - (compact ? 12 : clamp(h * .047f, 20, 52));
        drawDialog(c, left, dialogTop, width, dialogBottom, dialogSize, labelSize, f);
        drawRail(c, left, right, foot, f, labelSize);
        if (animate && f.background == 1 && age < 820)
            rectangle(c, 0, foot, w, h, alpha(backdrop, 1 - RadarMotion.boot(age, 560, true)));
    }

    private void drawMasthead(Canvas c, float left, float right, float y, float scale, float width) {
        float size = Math.min(13 * scale, width / 23f);
        float spacing = TEXT_TRACKING;
        caption(c, "STARFLEET", left, y, size, accent, Paint.Align.LEFT, false, spacing);
        float markX = left + measure("STARFLEET", size, font, spacing) + 5;
        c.save();
        c.translate(markX, y - 5);
        c.scale(8f / 24, 11f / 32);
        fill(accent);
        c.drawPath(mark, paint);
        c.restore();
        caption(c, "HABITAT OPERATIONS", markX + 13, y, size, accent, Paint.Align.LEFT, false, spacing);
        caption(c, "LCARS", right, y, size, secondary, Paint.Align.RIGHT, true, TEXT_TRACKING);
    }

    private void drawTable(Canvas c, float x, float y, float width, float column, float dial,
                           float height, float heading, float labelSize, LunaPlugin.Frame f, long now) {
        float divider = x + column, right = x + width, bottom = y + height;
        drawRadar(c, x, y, dial, f, now);
        float rightWidth = width - column, cell = rightWidth / 3;
        float codeWidth = Math.min(rightWidth * .32f, Math.max(52, 5.2f * labelSize));
        float headingFont = Math.min(labelSize * 1.12f, heading * .61f);
        rectangle(c, divider + .5f, y + .5f, divider + codeWidth, y + heading - .5f, accent);
        caption(c, "04-COM", divider + codeWidth / 2, y + heading / 2,
            fitCaption("04-COM", headingFont, codeWidth - 10, TEXT_TRACKING), backdrop, Paint.Align.CENTER, true, TEXT_TRACKING);
        float nameX = divider + codeWidth + 8;
        String linkStatus = status(f, now);
        float remaining = Math.max(0, right - 9 - nameX - 10);
        float statusSize = fitCaption(linkStatus, headingFont, remaining * .62f, TEXT_TRACKING);
        float statusWidth = measure(linkStatus, statusSize, bold, TEXT_TRACKING);
        float linkSize = fitCaption("COM LINK", headingFont, Math.max(0, remaining - statusWidth), TEXT_TRACKING);
        caption(c, "COM LINK", nameX, y + heading / 2,
            linkSize, accent, Paint.Align.LEFT, true, TEXT_TRACKING);
        caption(c, linkStatus, right - 9, y + heading / 2,
            statusSize, signal(f), Paint.Align.RIGHT, true, TEXT_TRACKING);
        float readoutY = y + heading + (height - heading) * .5f;
        long age = now - bootStart;
        float values = RadarMotion.boot(age, 460, animate);
        drawMetric(c, values, divider, y + heading, bottom, readoutY, cell, "RX PEAK", rxPeakText.percent(f.rx),
            radarMotion.rxCell(), received, labelSize, f, "RX TIME", f.rxMillis == 0 && !"listening".equals(f.phase) ? "—" : rxTimeText.duration(f.rxMillis + ("listening".equals(f.phase) ? Math.max(0, now - f.phaseAt) : 0)));
        drawMetric(c, values, divider + cell, y + heading, bottom, readoutY, cell, "TX PEAK", txPeakText.percent(f.tx),
            radarMotion.txCell(), sent, labelSize, f, "TX TIME", f.txMillis == 0 && !"responding".equals(f.phase) ? "—" : txTimeText.duration(f.txMillis + ("responding".equals(f.phase) ? Math.max(0, now - f.phaseAt) : 0)));
        long seconds = Math.max(0, ("idle".equals(f.phase) && f.phaseAt > f.openedAt ? f.phaseAt : now) - f.openedAt) / 1000;
        drawMetric(c, values, divider + 2 * cell, y + heading, bottom, readoutY, cell,
            "LINK TIME", linkTimeText.clock(seconds), 0, primary, labelSize, f, "PROCESS", f.processMillis < 0 ? "—" : processText.process(f.processMillis));
        // Reveal the readout inside a stable frame throughout startup.
        if (animate && f.background == 1 && age < 560)
            rectangle(c, divider, y, right, bottom, alpha(backdrop, 1 - RadarMotion.boot(age, 300, true)));
        line(c, x, y, right, y, grid, 1);
        line(c, x, bottom, right, bottom, grid, 1);
        line(c, x, y, x, bottom, grid, 1);
        line(c, right, y, right, bottom, grid, 1);
        line(c, divider, y, divider, bottom, grid, 1);
        line(c, divider, y + heading, right, y + heading, grid, 1);

        line(c, divider + cell, y + heading, divider + cell, bottom, grid, 1);
        line(c, divider + 2 * cell, y + heading, divider + 2 * cell, bottom, grid, 1);
    }

    private void drawMetric(Canvas c, float values, float x, float top, float bottom, float y, float width,
                            String label, String value, float activation, int channelColor, float labelSize, LunaPlugin.Frame f,
                            String detail, String detailValue) {
        if (activation > .001f) {
            rectangle(c, x + .5f, top + .5f, x + width, bottom,
                blend(backdrop, channelColor, activation * (.10f + .04f * envelope)));
        }

        float inset = clamp(width * .09f, 6, 18);
        float availableWidth = Math.max(1, width - inset * 2);
        float cellHeight = Math.max(1, bottom - top);
        float captionSize = Math.min(labelSize, Math.min(availableWidth / 5.2f, cellHeight * .11f));
        float valueSize = Math.min(labelSize * 2.2f, Math.min(availableWidth / 3.8f, cellHeight * .21f));
        float detailSize = Math.min(labelSize * .95f, Math.min(availableWidth / 5.2f, cellHeight * .10f));
        float detailValueSize = Math.min(labelSize * 1.35f, Math.min(availableWidth / 3.8f, cellHeight * .15f));
        captionSize = fitCaption(label, captionSize, availableWidth, TEXT_TRACKING);
        valueSize = fitCaption(value, valueSize, availableWidth, TEXT_TRACKING);
        detailSize = fitCaption(detail, detailSize, availableWidth, TEXT_TRACKING);
        detailValueSize = fitCaption(detailValue, detailValueSize, availableWidth, TEXT_TRACKING);
        float labelHeight = boldTextHeight(captionSize);
        float valueHeight = boldTextHeight(valueSize);
        float detailHeight = boldTextHeight(detailSize);
        float detailValueHeight = boldTextHeight(detailValueSize);
        float pairGap = Math.max(1, captionSize * .20f);
        float groupGap = Math.max(captionSize * .65f, cellHeight * .06f);
        float contentHeight = labelHeight + pairGap + valueHeight;
        contentHeight += groupGap + detailHeight + pairGap + detailValueHeight;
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
        int mainColor = blend(primary, channelColor, activation);
        int labelColor = blend(secondary, channelColor, activation);
        if (animate && activation > .01f && envelope > .01f)
            paint.setShadowLayer(8, 0, 0, alpha(channelColor, .18f * envelope * activation));
        caption(c, label, x + inset, rowY + labelHeight / 2, captionSize,
            labelColor, Paint.Align.LEFT, true, TEXT_TRACKING);
        rowY += labelHeight + pairGap;
        caption(c, value, x + inset, rowY + valueHeight / 2, valueSize,
            alpha(mainColor, values), Paint.Align.LEFT, true, TEXT_TRACKING);
        paint.clearShadowLayer();
        rowY += valueHeight + groupGap;
        caption(c, detail, x + inset, rowY + detailHeight / 2, detailSize,
            alpha(labelColor, .8f), Paint.Align.LEFT, true, TEXT_TRACKING);
        rowY += detailHeight + pairGap;
        caption(c, detailValue, x + inset, rowY + detailValueHeight / 2, detailValueSize,
            alpha(mainColor, .75f * values), Paint.Align.LEFT, true, TEXT_TRACKING);
    }

    private void drawRadar(Canvas c, float x, float y, float dial, LunaPlugin.Frame f, long now) {
        float centerX = x + dial / 2, centerY = y + dial / 2;
        int gridCells = 12;
        float radius = Math.max(0, dial - 1) / 2, pitch = radius * 2 / gridCells;
        float gridLeft = centerX - radius, gridTop = centerY - radius;
        c.save();
        c.clipRect(x, y, x + dial, y + dial);
        int lattice = blend(backdrop, accent, docked ? .27f : .16f);
        for (int i = 0; i <= gridCells; i++) {
            float gridX = gridLeft + i * pitch, gridY = gridTop + i * pitch;
            line(c, gridX, gridTop, gridX, gridTop + radius * 2, lattice, 1);
            line(c, gridLeft, gridY, gridLeft + radius * 2, gridY, lattice, 1);
        }
        drawDial(c, centerX, centerY, radius, f, now);
        c.restore();
    }

    private void drawDial(Canvas c, float x, float y, float r, LunaPlugin.Frame f, long now) {
        long opening = Math.max(0, now - bootStart);
        float innerBoot = RadarMotion.boot(opening, 90, animate);
        float relayBoot = RadarMotion.boot(opening, 180, animate);
        float outerBoot = RadarMotion.boot(opening, 270, animate);
        boolean rxActive = "listening".equals(f.phase), txActive = "responding".equals(f.phase);
        boolean thinking = "processing".equals(f.phase);
        float axis = r * .84f, centerGap = r * .17f;
        int axisColor = alpha(accent, .54f);
        float axisStroke = Math.max(.5f, r * .01f);
        line(c, x - axis, y, x - centerGap, y, axisColor, axisStroke);
        line(c, x + centerGap, y, x + axis, y, axisColor, axisStroke);
        line(c, x, y - axis, x, y - centerGap, axisColor, axisStroke);
        line(c, x, y + centerGap, x, y + axis, axisColor, axisStroke);
        inkCaption(c, "RX", x - r * .92222f, y - r * .92222f, Math.max(6, r * .12222f) * f.textScale,
            rxActive ? accent : alpha(accent, .50f), false);
        inkCaption(c, "TX", x + r * .92222f, y - r * .92222f, Math.max(6, r * .12222f) * f.textScale,
            txActive ? accent : alpha(accent, .50f), true);
        c.save();
        float voiceScale = animate ? 1 + radarMotion.breathing() + .045f * envelope : 1;
        c.scale(voiceScale, voiceScale, x, y);
        float pulseTime = (opening % 2500) / 2500f;
        float beat = animate ? ease(pulseTime <= .42f ? pulseTime / .42f : (1 - pulseTime) / .58f) : 0;
        float drift = animate ? -7f * (float) Math.cos((opening + radarMotion.driftOffset()) * (2 * Math.PI / 18000)) : 0;
        float seed = (f.openedAt % 997) * 360f / 997f;
        float tilt = animate ? radarMotion.tilt() + radarMotion.inertia(now) : 0;
        float outer = animate ? radarMotion.outer() + tilt - 12 * (1 - outerBoot) : 0;
        float reverse = animate ? radarMotion.reverse() + 10 * (1 - relayBoot) - tilt * .65f : 0;
        float inner = animate ? radarMotion.inner() + tilt * 1.25f - 8 * (1 - innerBoot) : 0;
        int rxColor = rxActive && f.reactive ? blend(backdrop, received, 1 - .35f * envelope) : received;
        int txColor = txActive && f.reactive ? blend(backdrop, sent, 1 - .35f * envelope) : sent;
        float discOpacity = "idle".equals(f.phase) ? .8f : 1;
        float rxLight = radarMotion.rx() * discOpacity, txLight = radarMotion.tx() * discOpacity;
        // The reference interpolates the passive stroke from RX blue to TX orange.
        int passiveColor = blend(accent, sent, radarMotion.txCell());
        float marker = .8f + .2f * beat;
        float passiveMarker = marker * discOpacity * (1 - .2f * clamp(radarMotion.rxCell() + radarMotion.txCell(), 0, 1));
        // Interpolate the approved SVG dash patterns without restarting their orbits.
        RadarMotion.mixPattern(RX_OUTER, THINK_OUTER, radarMotion.thinking(), outerPattern);
        RadarMotion.mixPattern(PASSIVE_INNER, THINK_INNER, radarMotion.thinking(), innerPattern);
        RadarMotion.mixPattern(RadarMotion.RELAY_RX, RadarMotion.THINK_RX, radarMotion.thinking(), relayRxPattern);
        RadarMotion.mixPattern(RadarMotion.RELAY_TX, RadarMotion.THINK_TX, radarMotion.thinking(), relayTxPattern);
        if (animate && rxActive && envelope > .01f)
            glowPattern(c, x, y, r * .826f, outer, outerPattern, received, r * .038f, envelope * outerBoot);
        drawPattern(c, x, y, r * .826f, outer, outerPattern, alpha(rxColor, rxLight * outerBoot),
            r * (.038f + (rxActive ? .007f * envelope : 0)));
        drawPattern(c, x, y, r * .742f, reverse + drift, PASSIVE_OUTER,
            alpha(passiveColor, .55f * passiveMarker * relayBoot), r * .039675f);
        drawPattern(c, x, y, r * .635f, reverse + 28.8f, relayRxPattern,
            alpha(rxColor, rxLight * marker * relayBoot), r * .119025f);
        drawPattern(c, x, y, r * .635f, reverse + 28.8f, relayTxPattern,
            alpha(txColor, txLight * marker * relayBoot), r * .119025f);
        if (animate && txActive && envelope > .01f)
            glowPattern(c, x, y, r * .455f, inner, TX_INNER, sent, r * .032f, envelope * innerBoot);
        drawPattern(c, x, y, r * .455f, inner, TX_INNER, alpha(txColor, txLight * innerBoot),
            r * (.032f + (txActive ? .005f * envelope : 0)));
        drawPattern(c, x, y, r * .304f, inner + 32.4f, innerPattern,
            alpha(passiveColor, .66f * passiveMarker * innerBoot), r * .038f);
        boolean responseTail = "idle".equals(f.phase) && radarMotion.tailElapsed(now) != Long.MAX_VALUE;
        drawPattern(c, x, y, r * .22f, -25.2f, CENTER_INDEX,
            alpha(txActive || responseTail ? sent : accent, discOpacity * (.45f + .42f * envelope)), r * .042f);
        long phasePulse = RadarMotion.delayedPulse(radarMotion.phaseElapsed(now));
        if (animate && (rxActive || txActive) && phasePulse >= 0) {
            float cycle = (phasePulse % (txActive ? 1950 : 2500))
                / (float) (txActive ? 1950 : 2500);
            float directionCycle = (phasePulse % 3000) / 3000f;
            float travel = rxActive ? 1 - directionCycle : directionCycle;
            float waveOpacity = (travel < .3f ? travel / .3f : (1 - travel) / .7f) * (.10f + .18f * envelope);
            drawPattern(c, x, y, r * .78f * (.2f + .8f * travel), 0, WAVE_DASH,
                alpha(rxActive ? received : sent, waveOpacity), r * .01f);
            float pulse = (cycle < .29f ? cycle / .29f : (1 - cycle) / .71f) * (.18f + .62f * envelope);
            drawPattern(c, x, y, r * .405f, 0, VOICE_PULSE,
                alpha(rxActive ? received : sent, pulse), r * .032f);
        }
        if (animate && thinking) {
            float phase = radarMotion.phaseElapsed(now) / 8000f;
            float scanProgress = .5f - .5f * (float) Math.cos(phase * 2 * Math.PI);
            float scanAngle = -18f + 36f * scanProgress;
            drawPattern(c, x, y, r * .405f, scanAngle, THINKING_PULSE,
                alpha(accent, .16f + .24f * scanProgress), r * .032f);
            if (radarMotion.phaseElapsed(now) >= 2000) {
                float scan = ((radarMotion.phaseElapsed(now) - 2000) % 4000) / 4000f;
                radarArc(c, x, y, r * .56f, -90 + scan * 280, 25,
                    alpha(accent, .35f * (float) Math.sin(Math.PI * scan)), r * .013f);
            }
        }
        float ignition = RadarMotion.bootPulse(opening, animate);
        beat = animate ? Math.max(ignition, radarMotion.beat() * ease((opening - 820) / 260f)) : 0;
        if (animate && (rxActive || txActive || thinking)) {
            float packet = radarMotion.packet();
            if (packet < 1) {
                int signal = (txActive || (thinking && radarMotion.orangePacket())) ? sent : received;
                float head = seed + (txActive ? -1 : 1) * packet * 360;
                float light = outerBoot * (float) Math.sin(Math.PI * packet) * (.85f + .15f * envelope);
                radarArc(c, x, y, r * .89f, head - 2, 13, alpha(signal, light * .18f), r * .065f);
                radarArc(c, x, y, r * .89f, head, 9, alpha(signal, light), r * .028f);
                for (int i = 0; i < 6; i++) {
                    float angle = head + (txActive ? 9 + i * 4 : -4 - i * 4);
                    radarArc(c, x, y, r * .89f, angle, 4,
                        alpha(signal, light * (6 - i) * .115f), r * .018f);
                }
            }
            if (thinking)
                radarArc(c, x, y, r * .89f, 0, 360, alpha(sent, .45f * outerBoot * radarMotion.lockStrength()), r * .011f);
        }
        if (animate) {
            // Light existing arcs in sequence, following their actual rotation.
            float settle = radarMotion.settle(now);
            for (int ring = 0; ring < 3; ring++) {
                float in = radarMotion.incoming(now, ring);
                float out = radarMotion.outgoing(now, ring);
                float light = .48f * Math.max(in, out) + .17f * radarMotion.activity(ring);
                light *= ring == 0 ? innerBoot : ring == 1 ? relayBoot : outerBoot;
                if (light < .005f) continue;
                float radius = ring == 0 ? .455f : ring == 1 ? .635f : .826f;
                float angle = ring == 0 ? inner : ring == 1 ? reverse + 28.8f : outer;
                int tint = out > in || (in == 0 && txActive) ? sent : received;
                radarArc(c, x, y, r * radius, angle, 48, alpha(tint, light * .38f),
                    r * (ring == 1 ? .15f : .073f));
                radarArc(c, x, y, r * radius, angle, 48, alpha(tint, light), r * .038f);
            }
            float light = .20f * ignition + .12f * beat + .16f * envelope
                + .10f * settle + .10f * radarMotion.outgoing(now, 0);
            coreGlow(c, x, y, r * (.22f + .035f * envelope + .025f * ignition), Math.min(.34f, light));
        }
        float heartbeatScale = animate ? 1 + .10f * beat : 1;
        radarArc(c, x, y, r * .14f * heartbeatScale, 0, 360, alpha(sent, discOpacity * (.30f + .25f * beat)), r * .014242f);
        radarArc(c, x, y, r * .08f * heartbeatScale, 0, 360, alpha(sent, discOpacity * (.64f + .25f * beat)), r * .021325f);
        fill(alpha(sent, discOpacity * (.42f + .43f * beat)));
        c.drawCircle(x, y, r * .024f * (1 + .25f * beat), paint);
        if (f.reactive && isVoice(f.phase) && f.level >= 0) {
            radarArc(c, x, y, r * .355f, seed, 360 * envelope,
                alpha(rxActive ? received : sent, .8f), r * .032f);
        }
        // The SVG's event waves sit outside the breathing core transform.
        c.restore();
        if (animate) {
            inwardCue(c, x, y, r, RadarMotion.delayedPulse(radarMotion.speechElapsed(now)), 600, received, .28f, null);
            inwardCue(c, x, y, r, RadarMotion.delayedPulse(radarMotion.commandElapsed(now)), 650, received, .7f, WAVE_DASH);
            outwardCue(c, x, y, r, RadarMotion.delayedPulse(radarMotion.responseElapsed(now)), 1100, sent, 1f);
            outwardCue(c, x, y, r, RadarMotion.delayedPulse(radarMotion.responseElapsed(now)) - 160, 1500, sent, .55f);
            tailCue(c, x, y, r, radarMotion.tailElapsed(now));
            if (rxActive || txActive) switchCue(c, x, y, r, RadarMotion.delayedPulse(radarMotion.switchElapsed(now)), rxActive ? received : sent);
            responseFlash(c, x, y, r, RadarMotion.delayedPulse(radarMotion.responseElapsed(now)));
        }
    }

    private void inwardCue(Canvas c, float x, float y, float r, long elapsed, long duration, int color, float strength, float[] pattern) {
        if (elapsed < 0 || elapsed > duration) return;
        float t = elapsed / (float) duration;
        float radius = r * .78f * (1 - .8f * ease(t));
        int tint = alpha(color, strength * (float) Math.sin(Math.PI * t));
        if (pattern == null) radarArc(c, x, y, radius, 0, 360, tint, r * .015f);
        else drawPattern(c, x, y, radius, 0, pattern, tint, r * .018f);
    }

    private void outwardCue(Canvas c, float x, float y, float r, long elapsed, long duration, int color, float strength) {
        if (elapsed < 0 || elapsed > duration) return;
        float t = elapsed / (float) duration;
        float visibility = t < .18f ? t / .18f : t < .55f ? 1 - .15f * (t - .18f) / .37f
            : t < .78f ? .85f - .53f * (t - .55f) / .23f : .32f * (1 - t) / .22f;
        float radius = r * .78f * (.1f + .9f * ease(t));
        // Hardware-accelerated shadows for shapes are supported from API 28.
        // Keep the previous lightweight halo on older accelerated canvases.
        if (!c.isHardwareAccelerated() || Build.VERSION.SDK_INT >= 28) {
            paint.setShadowLayer(Math.max(.5f, r * .035f), 0, 0,
                alpha(color, strength * visibility * .35f));
            radarArc(c, x, y, radius, 0, 360, alpha(color, strength * visibility), r * .018f);
            paint.clearShadowLayer();
        } else {
            radarArc(c, x, y, radius, 0, 360, alpha(color, strength * visibility * .12f), r * .06f);
            radarArc(c, x, y, radius, 0, 360, alpha(color, strength * visibility), r * .018f);
        }
    }

    private void tailCue(Canvas c, float x, float y, float r, long elapsed) {
        if (elapsed < 0 || elapsed > 360) return;
        float t = elapsed / 360f;
        drawPattern(c, x, y, r * .78f * (1 - .84f * ease(t)), 0, TAIL_DASH,
            alpha(sent, .3f * (float) Math.sin(Math.PI * t)), r * .015f);
    }

    private void switchCue(Canvas c, float x, float y, float r, long elapsed, int color) {
        if (elapsed < 0 || elapsed > 460) return;
        float t = elapsed / 460f;
        float visibility = t < .32f ? t / .32f : (1 - t) / .68f;
        radarArc(c, x, y, r * .84f * (.08f + .96f * ease(t)), 0, 360,
            alpha(color, .306f * visibility), r * .018f);
    }

    private void coreGlow(Canvas c, float x, float y, float radius, float intensity) {
        if (intensity < .005f || radius <= 0) return;
        halo.setAlpha(Math.round(255 * intensity));
        c.save();
        c.translate(x, y);
        c.scale(radius, radius);
        c.drawCircle(0, 0, 1, halo);
        c.restore();
    }

    private void responseFlash(Canvas c, float x, float y, float r, long elapsed) {
        if (elapsed < 0 || elapsed > 850) return;
        float t = elapsed / 850f;
        float visibility = t < .2f ? t / .2f : t < .48f ? 1 - .48f * (t - .2f) / .28f
            : .52f * (1 - t) / .52f;
        float radius = r * .07f * (.7f + 1.3f * ease(t));
        coreGlow(c, x, y, radius + r * .10f, .10f * visibility);
        radarArc(c, x, y, radius, 0, 360, alpha(sent, visibility), r * .03f);
    }

    private void glowPattern(Canvas c, float x, float y, float radius, float offset,
                             float[] pattern, int color, float stroke, float intensity) {
        // Layered translucent strokes approximate the SVG drop shadow on Canvas,
        // including Android versions that cannot blur hardware-accelerated arcs.
        drawPattern(c, x, y, radius, offset, pattern, alpha(color, .035f * intensity), stroke + radius * .10f);
        drawPattern(c, x, y, radius, offset, pattern, alpha(color, .08f * intensity), stroke + radius * .05f);
    }

    private void drawPattern(Canvas c, float x, float y, float radius, float offset, float[] pattern, int color, float stroke) {
        float at = 0;
        // SVG dash lengths are percentages of a full revolution, and may repeat.
        while (at < 100) {
            for (int i = 0; i < pattern.length && at < 100; i++) {
                float length = Math.min(pattern[i], 100 - at);
                if ((i & 1) == 0 && length > 0) radarArc(c, x, y, radius,
                    offset + at * 3.6f, length * 3.6f, color, stroke);
                at += length;
            }
        }
    }

    private void radarArc(Canvas c, float x, float y, float r, float start, float sweep, int color, float stroke) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(.5f, stroke));
        paint.setColor(color);
        rect.set(x - r, y - r, x + r, y + r);
        c.drawArc(rect, start, sweep, false, paint);
    }

    private void drawDialog(Canvas c, float x, float top, float w, float bottom, float size,
                            float labelSize, LunaPlugin.Frame f) {
        if (bottom <= top) return;
        float y = top;
        c.save();
        c.clipRect(x, top, x + w, bottom);
        labelSize *= .9f;
        if (!f.command.isEmpty()) {
            caption(c, "VOICE INPUT", x, y + labelSize / 2, labelSize, alpha(received, .76f), Paint.Align.LEFT, true, TEXT_TRACKING);
            y += labelSize + Math.max(3, labelSize * .35f);
            float limit = f.answer.isEmpty() ? bottom : Math.min(bottom, top + (bottom - top) * .42f);
            y = command.draw(c, f.command, x, y, w, limit, size * .79f, received, false, false) + size * .5f;
        }
        if (!f.answer.isEmpty() && y < bottom) {
            caption(c, "LUNA RESPONSE", x, y + labelSize / 2, labelSize, alpha(sent, .76f), Paint.Align.LEFT, true, TEXT_TRACKING);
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
        caption(c, label, left, y + 17, labelSize, phaseColor, Paint.Align.LEFT, true, TEXT_TRACKING);
        caption(c, f.level >= 0 && isVoice(f.phase) ? liveLevelText.percent(Math.round(envelope * 100)) : "—",
            right, y + 17, labelSize, phaseColor, Paint.Align.RIGHT, true, TEXT_TRACKING);
    }

    private void drawDocked(Canvas c, float w, float h, LunaPlugin.Frame f, long now) {
        c.drawColor(backdrop);
        float pad = Math.min(10, h / 14), right = w - pad, bottom = h - pad;
        float dial = Math.min(h - 2 * pad, w * .32f);
        drawRadar(c, pad, (h - dial) / 2, dial, f, now);
        float left = dial + 2 * pad, width = right - left;
        int color = signal(f);
        String state = "listening".equals(f.phase) ? "LISTENING" : status(f, now);
        float badge = Math.min(60, width * .32f);
        float label = Math.min(12 * f.textScale, pad * 1.4f);
        rectangle(c, left, pad, left + badge, 3 * pad, accent);
        caption(c, "04-COM", left + badge / 2, 2 * pad,
            fitCaption("04-COM", label, badge - pad, TEXT_TRACKING), backdrop, Paint.Align.CENTER, true, TEXT_TRACKING);
        caption(c, state, right, 2 * pad, fitCaption(state, label, width - badge - pad, TEXT_TRACKING),
            color, Paint.Align.RIGHT, true, TEXT_TRACKING);

        float size = Math.min(18 * f.textScale, 2.67f * pad);
        float questionSize = Math.min(15 * f.textScale, 2.2f * pad);
        boolean hasAnswer = !f.answer.isEmpty();
        float top = 3 * pad, limit = bottom - 1.5f * pad;
        float y = top;
        if (!f.command.isEmpty()) {
            int questionHeight = TextAlignment.lineHeight(questionSize);
            int row = TextAlignment.lineHeight(size);
            int capacity = Math.max(1, (int) (limit - top - questionHeight) / row);
            // Reserve the reply slot while listening. Measure the complete reply, never its animated prefix.
            int lines = hasAnswer && !f.streaming ? answer.prepare(f.answer, width, size).getLineCount() : capacity;
            int replyHeight = Math.min(capacity, lines) * row;
            float gap = TextAlignment.dockGap(limit - top, questionHeight, replyHeight);
            y += gap;
            float end = hasAnswer ? y + questionHeight : limit;
            y = command.draw(c, f.command, left, y, width, end, questionSize, received, false, false);
            if (hasAnswer) y = end + gap;
        }
        if (hasAnswer) {
            c.save();
            c.translate(0, -1);
            y = answer.draw(c, f.answer, left, y, width, limit, size, sent, f.streaming, true);
            c.restore();
        }
        if (!f.tool.isEmpty() && limit - y >= label * 1.4f)
            tool.draw(c, f.tool, left, y, width, limit, label, secondary, false, false);

        // Fixed slots keep the rail still when the channel or number of digits changes.
        String channel = f.dockChannel();
        color = "TX".equals(channel) ? sent : received;
        float meterSize = Math.min(label, 11 * f.textScale);
        float barLeft = left + 16 + pad;
        float barRight = right - 30 - pad;
        meterSize = fitCaption("100%", meterSize, 30, TEXT_TRACKING);
        meterSize = fitCaption("RX", meterSize, 16, TEXT_TRACKING);
        float mid = bottom - pad;
        caption(c, channel, left, mid, meterSize, color, Paint.Align.LEFT, true, TEXT_TRACKING);
        boolean live = isVoice(f.phase) && f.level >= 0;
        caption(c, live ? liveLevelText.percent(Math.round(envelope * 100)) : "—",
            right, mid, meterSize, color, Paint.Align.RIGHT, true, TEXT_TRACKING);
        if (barRight > barLeft) {
            rectangle(c, barLeft, mid - 2, barRight, mid + 2, alpha(color, .21f));
            if (live) rectangle(c, barLeft, mid - 2, barLeft + (barRight - barLeft) * envelope, mid + 2, color);
        }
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
            case "idle": return secondary;
            default: return primary;
        }
    }

    private int titleColor() { return AMBER; }

    private static String status(LunaPlugin.Frame f, long now) {
        switch (f.phase) {
            case "listening": return "RECEIVING";
            case "processing": return "PROCESSING";
            case "responding": return "TRANSMITTING";
            default: return f.phaseAt > f.openedAt || now - f.openedAt > 800 ? "CHANNEL CLOSED" : "ESTABLISHING";
        }
    }

    private static boolean isVoice(String phase) { return "responding".equals(phase) || "listening".equals(phase); }
    private static float clamp(float value, float low, float high) { return LunaPlugin.clamp(value, low, high); }
    private static float ease(float x) { float t = clamp(x, 0, 1); return t * t * (3 - 2 * t); }
    private static int alpha(int color, float a) { return (color & 0x00ffffff) | (Math.round(255 * clamp(a, 0, 1)) << 24); }
    private static int blend(int base, int tint, float mix) {
        return Color.rgb((int) (Color.red(base) * (1 - mix) + Color.red(tint) * mix),
            (int) (Color.green(base) * (1 - mix) + Color.green(tint) * mix),
            (int) (Color.blue(base) * (1 - mix) + Color.blue(tint) * mix));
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

    private float measure(String text, float size, Typeface typeface, float spacing) {
        paint.setLetterSpacing(spacing);
        paint.setTextSize(size);
        paint.setTypeface(typeface);
        return paint.measureText(text);
    }

    private float fitCaption(String text, float desired, float available, float spacing) {
        if (available <= 0 || desired <= 0) return 0;
        float width = measure(text, desired, bold, spacing);
        return width > available ? desired * available / width : desired;
    }

    private float boldTextHeight(float size) {
        paint.setTypeface(bold);
        paint.setTextSize(size);
        return paint.descent() - paint.ascent();
    }

    private void caption(Canvas c, String text, float x, float centerY, float size,
                         int color, Paint.Align align, boolean heavy, float spacing) {
        fill(color);
        paint.setLetterSpacing(spacing);
        paint.setTypeface(heavy ? bold : font);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        c.drawText(text, x, centerY - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private float inkOrigin(String text, float size, float edge, boolean right, float spacing) {
        paint.setLetterSpacing(spacing);
        paint.setTypeface(bold);
        paint.setTextSize(size);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.getTextBounds(text, 0, text.length(), inkBounds);
        return TextAlignment.origin(edge, inkBounds.left, inkBounds.right, right);
    }

    private void inkCaption(Canvas c, String text, float edge, float top, float size,
                            int color, boolean right) {
        float origin = inkOrigin(text, size, edge, right, TEXT_TRACKING);
        float baseline = TextAlignment.baseline(top, inkBounds.top);
        fill(color);
        c.drawText(text, origin, baseline, paint);
    }

    private void revealCaption(Canvas c, String text, float x, float centerY, float size,
                               int color, float progress, int steps, float spacing) {
        float t = clamp(progress, 0, 1);
        float reveal = t >= 1 ? 1 : (float) Math.floor(t * steps) / steps;
        float origin = inkOrigin(text, size, x, false, spacing);
        float width = Math.max(0, origin + measure(text, size, bold, spacing) - x);
        c.save();
        c.clipRect(x, centerY - size * 2, x + width * reveal, centerY + size * 2);
        caption(c, text, origin, centerY, size, color, Paint.Align.LEFT, true, spacing);
        c.restore();
    }

    private final class Readout implements LineHeightSpan {
        private int row, baseline;

        @Override public void chooseHeight(CharSequence s, int start, int end, int spanStart,
                                           int v, Paint.FontMetricsInt fm) {
            fm.top = fm.ascent = -baseline;
            fm.bottom = fm.descent = row - baseline;
        }

        private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextReveal reveal = new TextReveal();
        private final SmoothScroll scroll = new SmoothScroll();
        private StaticLayout layout;
        private String text;
        private float size;
        private int width;
        private final ReadingPages pages = new ReadingPages();
        private boolean followedEnd;

        void reset() {
            reveal.reset();
            scroll.reset();
            text = null;
            layout = null;
            followedEnd = false;
            pages.reset();
        }

        StaticLayout prepare(String value, float w, float textSize) {
            int columns = Math.max(1, (int) w);
            if (!value.equals(text) || width != columns || size != textSize) {
                if (text != null && !value.startsWith(text)) {
                    scroll.reset();
                    followedEnd = false;
                }
                text = value;
                pages.reset();
                width = columns;
                size = textSize;
                paint.setTypeface(font);
                paint.setLetterSpacing(TEXT_TRACKING);
                paint.setTextSize(size);
                row = TextAlignment.lineHeight(size);
                baseline = TextAlignment.lineBaseline(size);
                SpannableString lines = new SpannableString(value);
                lines.setSpan(this, 0, lines.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                layout = StaticLayout.Builder.obtain(lines, 0, lines.length(), paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build();
            }
            return layout;
        }

        float draw(Canvas c, String value, float x, float y, float w, float bottom,
                   float textSize, int color, boolean followEnd, boolean paginate) {
            if (bottom <= y || w < 1) return y;
            prepare(value, w, textSize);
            long now = SystemClock.uptimeMillis();
            int height = TextAlignment.viewport(Math.max(1, (int) (bottom - y + .001f)), row);
            int end = Math.max(0, layout.getHeight() - height);
            boolean overflow = paginate && end > 0;
            int visible = reveal.advance(value, now, animate, overflow);
            boolean revealing = visible < value.length();
            int target = 0;
            boolean reading = overflow && !revealing && !followEnd;
            if (revealing || followEnd) {
                pages.reset();
                followedEnd = true;
                int line = layout.getLineForOffset(Math.max(0, visible - 1));
                target = revealing ? Math.max(0, layout.getLineBottom(line) - height) : end;
            } else if (reading) {
                if (pages.needsLayout(height)) {
                    int[] boundaries = new int[layout.getLineCount() + 1];
                    for (int i = 0; i < boundaries.length; i++) boundaries[i] = layout.getLineTop(i);
                    pages.layout(boundaries, height, followedEnd);
                }
                // A new reading cycle starts directly on page one, without reverse scrolling.
                if (pages.advance(now)) scroll.reset();
                target = pages.target(end);
            } else if (!paginate && followedEnd) {
                target = end;
            }
            float offset = scroll.advance(target, now, animate);
            if (reading && offset == target) {
                pages.settled(now);
                if (!animate) nextChange = Math.min(nextChange, pages.deadline());
            }
            paint.setColor(color);
            c.save();
            c.clipRect(x, y, x + w, y + height);
            c.translate(x, y - offset);
            if (revealing) {
                int line = layout.getLineForOffset(visible);
                float lineTop = layout.getLineTop(line), lineBottom = layout.getLineBottom(line);
                float caret = layout.getPrimaryHorizontal(visible);
                // Clip unrevealed text and draw the layout once per frame.
                c.save();
                c.clipRect(0, 0, w, lineBottom);
                float hiddenLeft = layout.getParagraphDirection(line) < 0 ? 0 : caret;
                float hiddenRight = layout.getParagraphDirection(line) < 0 ? caret : w;
                if (Build.VERSION.SDK_INT >= 26) {
                    c.clipOutRect(hiddenLeft, lineTop, hiddenRight, lineBottom);
                } else {
                    c.clipRect(hiddenLeft, lineTop, hiddenRight, lineBottom, android.graphics.Region.Op.DIFFERENCE);
                }
                layout.draw(c);
                c.restore();
            } else {
                layout.draw(c);
            }
            c.restore();
            return y + Math.min(height, layout.getHeight());
        }
    }
}
