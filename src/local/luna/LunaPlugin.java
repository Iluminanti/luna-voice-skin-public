package local.luna;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import java.util.Collections;
import java.util.Map;
import me.jxl.kiosk.plugins.KioskPlugin;
import me.jxl.kiosk.plugins.KsTheme;
import me.jxl.kiosk.plugins.OverlayFactory;
import me.jxl.kiosk.plugins.OverlaySpec;
import me.jxl.kiosk.plugins.PluginHost;

public class LunaPlugin implements KioskPlugin {
    private static final String KEY = "luna";
    private static final String[] EVENTS = {
        "voice.state", "voice.overlay", "voice.text", "voice.appearance", "voice.level"
    };
    private PluginHost host;
    private String fontPath;
    private boolean selected;
    private boolean following;
    private int generation;
    private int selectionRevision, overlayRevision, phaseRevision, textRevision, appearanceRevision;
    private String mode = "hidden", drawn = "hidden", phase = "idle";
    private long openedAt, phaseAt, rxMillis, txMillis, processMillis = -1;
    private String command = "", answer = "", tool = "", theme = "auto";
    private boolean streaming, reactive = true;
    private float textScale = 1, background = 1, level = -1;
    private int rx = -1, tx = -1;
    private volatile Frame frame = new Frame(this);

    @Override public synchronized void start(PluginHost pluginHost, Map<String, Object> settings) {
        host = pluginHost;
        generation++;
        fontPath = host.assetPath("antonio.ttf");
        host.subscribe("voice.skin");
        readState();
    }

    private void readState() {
        int session = generation, selectedRevision = selectionRevision;
        int visibilityRevision = overlayRevision, stateRevision = phaseRevision;
        host.executeCommand("getVoiceState", Collections.emptyMap(), (ok, data, error) -> {
            synchronized (this) {
                if (host == null || session != generation || !ok || !(data instanceof Map)) return;
                Map<?, ?> state = (Map<?, ?>) data;
                boolean wasSelected = selected;
                if (selectedRevision == selectionRevision) select(Boolean.TRUE.equals(state.get("skinSelected")));
                if (selected) {
                    if (stateRevision == phaseRevision) setPhase(text(state.get("state")));
                    if (visibilityRevision == overlayRevision) setMode(text(state.get("overlay")));
                }
                update();
                if (selected && !wasSelected) readAppearance();
            }
        });
    }

    private void select(boolean next) {
        selected = next;
        if (next == following) return;
        following = next;
        for (String event : EVENTS) {
            if (next) host.subscribe(event);
            else host.unsubscribe(event);
        }
        if (!next) {
            overlayRevision++;
            phaseRevision++;
            appearanceRevision++;
            setMode("hidden");
            setPhase("idle");
        }
    }

    private void readAppearance() {
        int session = generation, revision = appearanceRevision;
        host.executeCommand("getVoiceAppearance", Collections.emptyMap(), (ok, data, error) -> {
            synchronized (this) {
                if (host != null && selected && session == generation && revision == appearanceRevision
                        && ok && data instanceof Map) {
                    applyAppearance((Map<?, ?>) data);
                    update();
                }
            }
        });
    }

    private void readText() {
        int session = generation, revision = textRevision;
        host.executeCommand("getVoiceText", Collections.emptyMap(), (ok, data, error) -> {
            synchronized (this) {
                if (host != null && selected && visible() && session == generation && revision == textRevision
                        && ok && data instanceof Map) {
                    applyText((Map<?, ?>) data);
                    publish();
                }
            }
        });
    }

    @Override public synchronized void onEvent(String event, Map<String, Object> payload) {
        if (host == null) return;
        if ("ks.voice.skin".equals(event)) {
            boolean wasSelected = selected;
            selectionRevision++;
            select(Boolean.TRUE.equals(payload.get("selected")));
            if (selected && !wasSelected) {
                readState();
                readAppearance();
            }
            update();
            return;
        }
        if (!selected) return;

        switch (event) {
            case "ks.voice.state":
                phaseRevision++;
                setPhase(text(payload.get("state")));
                break;
            case "ks.voice.overlay":
                overlayRevision++;
                setMode(text(payload.get("overlay")));
                break;
            case "ks.voice.text":
                textRevision++;
                if (visible()) applyText(payload);
                break;
            case "ks.voice.appearance":
                appearanceRevision++;
                applyAppearance(payload);
                break;
            case "ks.voice.level":
                Object sample = payload.get("level");
                if (visible() && reactive && sample instanceof Number) {
                    float value = ((Number) sample).floatValue();
                    if (Float.isFinite(value)) {
                        level = clamp(value, 0, 1);
                        if ("listening".equals(phase)) rx = Math.max(rx, Math.round(level * 100));
                        if ("responding".equals(phase)) tx = Math.max(tx, Math.round(level * 100));
                    }
                }
                break;
            default:
                return;
        }
        update();
    }

    private boolean visible() { return !"hidden".equals(mode); }

    private void setMode(String next) {
        if (!"full".equals(next) && !"docked".equals(next)) next = "hidden";
        if (next.equals(mode)) return;
        boolean wasVisible = visible();
        mode = next;
        if (wasVisible != visible()) {
            textRevision++;
            command = answer = tool = "";
            streaming = false;
            rx = tx = -1;
            rxMillis = txMillis = 0;
            processMillis = -1;
            level = -1;
            if (visible()) {
                openedAt = SystemClock.uptimeMillis();
                phaseAt = openedAt;
            } else {
                setPhase("idle");
            }
        }
    }

    private void setPhase(String next) {
        if (next.equals(phase)) return;
        long now = SystemClock.uptimeMillis();
        if (visible() && phaseAt > 0) {
            long duration = Math.max(0, now - phaseAt);
            if ("listening".equals(phase)) rxMillis += duration;
            if ("responding".equals(phase)) txMillis += duration;
            if ("processing".equals(phase)) processMillis = duration;
        }
        phase = next;
        phaseAt = now;
        level = -1;
    }

    private void applyAppearance(Map<?, ?> settings) {
        theme = text(settings.get("theme"));
        textScale = clamp(number(settings.get("textScale"), 1), .5f, 2);
        background = clamp(number(settings.get("background"), 1), 0, 1);
        reactive = !Boolean.FALSE.equals(settings.get("reactive"));
        if (!reactive) level = -1;
    }

    private void applyText(Map<?, ?> words) {
        command = text(words.get("command"));
        answer = text(words.get("answer"));
        Object tools = words.get("tools");
        tool = "";
        if (tools instanceof java.util.List) {
            java.util.List<?> lines = (java.util.List<?>) tools;
            if (!lines.isEmpty()) tool = text(lines.get(lines.size() - 1));
        }
        streaming = Boolean.TRUE.equals(words.get("streaming"));
    }

    private boolean drawnOpaque;
    private int drawnDockHeight;
    private NativeFactory activeFactory;

    private void publish() {
        Frame previous = frame;
        frame = new Frame(this);
        if (activeFactory != null) {
            LunaView view = activeFactory.view;
            if (view != null && !view.animate && !frame.sameContent(previous))
                view.postInvalidateOnAnimation();
        }
    }

    private boolean fadeFromBlack;

    private void update() {
        publish();
        String next = selected ? mode : "hidden";
        boolean opaque = "full".equals(next) && background == 1;
        int dockHeight = "docked".equals(next) ? TextAlignment.dockHeight(textScale) : 0;
        if (next.equals(drawn) && opaque == drawnOpaque && dockHeight == drawnDockHeight) return;
        drawnDockHeight = dockHeight;
        drawnOpaque = opaque;
        activeFactory = null;
        boolean switching = !"hidden".equals(drawn) && !"hidden".equals(next);
        drawn = next;
        if ("hidden".equals(next)) {
            host.hideOverlay(KEY);
            return;
        }
        boolean docked = "docked".equals(next);
        String asset = fontPath;
        OverlaySpec spec = docked ? OverlaySpec.at(OverlaySpec.BOTTOM).size(500, dockHeight).inset(16)
                                   : OverlaySpec.fullScreen();
        if (!docked) {
            try {
                spec.opaque(opaque);
            } catch (LinkageError olderHost) {
                // Older hosts keep drawing the dashboard under the skin.
            }
        }
        fadeFromBlack = opaque && !switching;
        spec.onTop(true).touchable(false).closeOnBack(false)
            .enter(!opaque && !switching ? OverlaySpec.FADE : OverlaySpec.NONE)
            .exit(OverlaySpec.FADE).transitionDuration(300);
        host.showOverlay(KEY, spec, createOverlayFactory(asset, docked));
        // Queue the text snapshot only after the host has the overlay specification.
        if (!switching) readText();
    }

    protected final Frame currentFrame() { return frame; }

    protected OverlayFactory createOverlayFactory(String asset, boolean docked) {
        activeFactory = new NativeFactory(asset, docked);
        return activeFactory;
    }

    private final class NativeFactory implements OverlayFactory {
        private final String asset;
        private final boolean docked, opaque = drawnOpaque, initialFullscreen = fadeFromBlack;
        private volatile LunaView view;

        NativeFactory(String asset, boolean docked) {
            this.asset = asset;
            this.docked = docked;
        }

        @Override public View create(Context context, KsTheme theme) {
            LunaView created = new LunaView(context, () -> frame, asset, docked, initialFullscreen, opaque);
            view = created;
            return created;
        }

        @Override public void onDestroy(View destroyed) {
            if (view == destroyed) view = null;
        }
    }

    @Override public synchronized void stop() {
        activeFactory = null;
        drawnOpaque = false;
        drawnDockHeight = 0;
        host = null;
        generation++;
        selected = following = false;
        mode = drawn = "hidden";
        phase = "idle";
        command = answer = tool = "";
        streaming = false;
        theme = "auto";
        textScale = background = 1;
        reactive = true;
        level = -1;
        rx = tx = -1;
        publish();
    }

    @Override public void configure(Map<String, Object> settings) { }
    @Override public void execute(String command, Map<String, Object> arguments) { }

    private static String text(Object value) { return value instanceof String ? (String) value : ""; }
    private static float number(Object value, float fallback) {
        if (!(value instanceof Number)) return fallback;
        float result = ((Number) value).floatValue();
        return Float.isFinite(result) ? result : fallback;
    }
    static float clamp(float value, float low, float high) { return Math.max(low, Math.min(high, value)); }

    static final class Frame {
        final String mode, phase, command, answer, tool, theme;
        final boolean streaming, reactive;
        final float level, textScale, background;
        final int rx, tx;
        final long openedAt, phaseAt, rxMillis, txMillis, processMillis;

        String dockChannel() {
            return "responding".equals(phase) || ("idle".equals(phase) && !answer.isEmpty()) ? "TX" : "RX";
        }

        boolean sameContent(Frame other) {
            return mode.equals(other.mode) && phase.equals(other.phase) && command.equals(other.command)
                && answer.equals(other.answer) && tool.equals(other.tool) && streaming == other.streaming
                && reactive == other.reactive && level == other.level && textScale == other.textScale
                && (!"full".equals(mode) || background == other.background)
                && rx == other.rx && tx == other.tx && openedAt == other.openedAt && phaseAt == other.phaseAt
                && rxMillis == other.rxMillis && txMillis == other.txMillis && processMillis == other.processMillis;
        }

        // Absolute uptime of the next visible label change with motion disabled.
        long nextLabelAt(long now) {
            boolean listening = "listening".equals(phase), responding = "responding".equals(phase);
            long next = Long.MAX_VALUE;
            if (!listening && !responding && !"processing".equals(phase)
                    && phaseAt <= openedAt && now <= openedAt + 800) next = openedAt + 801;
            if (!"full".equals(mode) || ("idle".equals(phase) && phaseAt > openedAt)) return next;
            next = Math.min(next, now + 1000 - (now - openedAt) % 1000);
            if (listening || responding) {
                long duration = (listening ? rxMillis : txMillis) + now - phaseAt;
                // TelemetryText.duration rounds to the nearest tenth.
                next = Math.min(next, now + 100 - (duration + 50) % 100);
            }
            return next;
        }

        Frame(LunaPlugin plugin) {
            mode = plugin.mode;
            phase = plugin.phase;
            command = plugin.command;
            answer = plugin.answer;
            tool = plugin.tool;
            theme = plugin.theme;
            streaming = plugin.streaming;
            reactive = plugin.reactive;
            level = plugin.level;
            textScale = plugin.textScale;
            background = plugin.background;
            rx = plugin.rx;
            tx = plugin.tx;
            openedAt = plugin.openedAt;
            phaseAt = plugin.phaseAt;
            rxMillis = plugin.rxMillis;
            txMillis = plugin.txMillis;
            processMillis = plugin.processMillis;
        }
    }
}
