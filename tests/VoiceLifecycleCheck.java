package local.luna;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import me.jxl.kiosk.plugins.OverlaySpec;
import me.jxl.kiosk.plugins.PluginHost;

public final class VoiceLifecycleCheck {
    private final LunaPlugin plugin = new LunaPlugin();
    private final Map<String, Queue<PluginHost.CommandCallback>> requests = new HashMap<>();
    private final Set<String> subscriptions = new HashSet<>();
    private OverlaySpec spec;
    private int shown, hidden;

    public static void main(String[] args) throws Exception { new VoiceLifecycleCheck().run(); }

    private void run() throws Exception {
        java.util.List<String> calls = new java.util.ArrayList<>();
        PluginHost host = (PluginHost) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {PluginHost.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "assetPath": return "antonio.ttf";
                    case "subscribe": subscriptions.add((String) args[0]); return null;
                    case "unsubscribe": subscriptions.remove(args[0]); return null;
                    case "executeCommand":
                        calls.add((String) args[0]);
                        requests.computeIfAbsent((String) args[0], k -> new ArrayDeque<>())
                            .add((PluginHost.CommandCallback) args[2]);
                        return null;
                    case "showOverlay": calls.add("show"); spec = (OverlaySpec) args[1]; shown++; return null;
                    case "hideOverlay": hidden++; return null;
                    default: throw new AssertionError(method.getName());
                }
            });
        plugin.start(host, Collections.emptyMap());
        require(subscriptions.equals(Collections.singleton("voice.skin")), "unselected skin is quiet");
        event("skin", "selected", true);
        calls.clear();
        event("overlay", "overlay", "full");
        require(calls.equals(java.util.Arrays.asList("show", "getVoiceText")), "overlay precedes text request");
        event("state", "state", "listening");
        event("text", "command", "Rozsvítíš v ateliéru?", "answer", "", "streaming", false);
        event("level", "level", .82);
        response("getVoiceState", "skinSelected", false, "overlay", "hidden", "state", "idle");
        response("getVoiceState", "skinSelected", true, "overlay", "hidden", "state", "idle");
        response("getVoiceText", "command", "stale snapshot");
        if (!Boolean.getBoolean("luna.legacySdk")) require(spec.opaque(), "opaque fullscreen");
        require(OverlaySpec.NONE.equals(spec.enter()) && OverlaySpec.FADE.equals(spec.exit())
            && spec.transitionDuration() == 300, "fullscreen starts opaque and fades out over 300 ms");
        require(shown == 1 && hidden == 0 && !spec.touchable() && !spec.closeOnBack()
            && OverlaySpec.LAYER_TOP.equals(spec.layer()) && spec.width() == OverlaySpec.FILL, "full overlay spec");
        require(frame().rx == 82 && frame().phase.equals("listening")
            && frame().command.equals("Rozsvítíš v ateliéru?"), "new events win over snapshots");
        LunaPlugin.Frame listening = frame();
        require("RX".equals(listening.dockChannel()), "listening uses RX");
        require(listening.nextLabelAt(listening.phaseAt) == listening.phaseAt + 50,
            "first RX tenth rounds at 50 ms");
        event("level", "level", .82);
        require(frame().sameContent(listening), "duplicate sample needs no redraw");
        event("state", "state", "processing");
        require("RX".equals(frame().dockChannel()), "processing keeps RX");
        require(frame().level < 0 && frame().rx == 82, "phase clears instantaneous level only");
        require(frame().nextLabelAt(frame().openedAt + 1250) == frame().openedAt + 2000,
            "processing waits for the next link second");
        event("state", "state", "responding");
        require("TX".equals(frame().dockChannel()), "responding uses TX");
        require(frame().processMillis >= 0 && frame().rxMillis >= 0, "completed phase timing recorded");
        event("text", "answer", "Hotovo.", "streaming", true);
        event("level", "level", .36);
        event("overlay", "overlay", "docked");
        if (!Boolean.getBoolean("luna.legacySdk")) require(!spec.opaque(), "transparent dock");
        require(shown == 2 && OverlaySpec.BOTTOM.equals(spec.anchor()) && OverlaySpec.NONE.equals(spec.enter())
            && frame().tx == 36 && frame().answer.equals("Hotovo."), "docked switch preserves turn");
        require(spec.height() == 140, "default dock height");
        event("appearance", "background", .3);
        require(shown == 2 && frame().nextLabelAt(frame().phaseAt) == Long.MAX_VALUE,
            "docked ignores backdrop and has no telemetry timer");
        event("appearance", "reactive", false, "theme", "light", "textScale", 1.4);
        require(spec.height() == TextAlignment.dockHeight(1.4f) && OverlaySpec.NONE.equals(spec.enter()),
            "large text preserves three rows without an entry flash");
        int scaledShows = shown;
        event("text", "answer", "Hotovo. Druhý řádek.", "streaming", true);
        event("text", "answer", "Hotovo.", "streaming", false);
        require(shown == scaledShows, "reply length and stream completion never replace the dock");
        response("getVoiceAppearance", "reactive", true, "theme", "dark");
        event("level", "level", .88);
        require(frame().tx == 36 && frame().level < 0 && !frame().reactive && frame().theme.equals("light"),
            "reactive setting wins over older snapshot and ignores samples");
        event("state", "state", "idle");
        require(hidden == 0 && frame().answer.equals("Hotovo."), "idle keeps the answer visible");
        event("overlay", "overlay", "hidden");
        require(hidden == 1 && frame().answer.isEmpty(), "dismissal clears conversation text");
        event("overlay", "overlay", "full");
        require(frame().rx < 0 && frame().tx < 0 && frame().rxMillis == 0
            && frame().txMillis == 0 && frame().processMillis < 0, "telemetry restarts per turn");
        event("overlay", "overlay", "hidden");
        event("overlay", "overlay", "docked");
        require(OverlaySpec.FADE.equals(spec.enter()) && OverlaySpec.FADE.equals(spec.exit())
            && spec.transitionDuration() == 300, "docked overlay fades in and out over 300 ms");
        event("skin", "selected", false);
        response("getVoiceText", "answer", "stale");
        require(subscriptions.equals(Collections.singleton("voice.skin")) &&
            frame().mode.equals("hidden") && frame().answer.isEmpty(), "deselection releases all turn data");
        plugin.stop();
        requests.clear();
        plugin.start(host, Collections.emptyMap());
        calls.clear();
        response("getVoiceState", "skinSelected", true, "overlay", "full", "state", "listening");
        require(calls.equals(java.util.Arrays.asList("show", "getVoiceText", "getVoiceAppearance")),
            "restored overlay precedes text and appearance");
        int before = shown;
        long opened = frame().openedAt;
        response("getVoiceAppearance", "background", .4);
        boolean legacy = Boolean.getBoolean("luna.legacySdk");
        require(shown == before + 1 && (legacy || !spec.opaque()) && OverlaySpec.NONE.equals(spec.enter())
            && frame().background == .4f, "late appearance clears opaque without entry fade");
        response("getVoiceText", "answer", "Still here");
        LunaPlugin.Frame partial = frame();
        event("appearance", "background", 0);
        require(shown == before + 1 && frame().background == 0 && !frame().sameContent(partial),
            "transparent slider updates redraw in place");
        event("appearance", "background", 1);
        require(shown == before + 2 && (legacy || spec.opaque()) && OverlaySpec.NONE.equals(spec.enter())
            && frame().openedAt == opened && frame().answer.equals("Still here")
            && requests.get("getVoiceText").isEmpty(), "opaque swap preserves turn without refetch");
        event("appearance", "background", .99);
        require(legacy || !spec.opaque(), "even slight transparency clears opaque");
        event("appearance", "background", null);
        require(frame().background == 1 && (legacy || spec.opaque()), "skin default restores black");
        event("overlay", "overlay", "hidden");
        event("appearance", "background", .5);
        event("overlay", "overlay", "full");
        require((legacy || !spec.opaque()) && OverlaySpec.FADE.equals(spec.enter()),
            "fresh translucent overlay uses host fade");
        plugin.stop();
        System.out.println("LUNA voice lifecycle passed");
    }

    private void event(String name, Object... fields) throws Exception { plugin.onEvent("ks.voice." + name, payload(fields)); }

    private void response(String key, Object... fields) {
        requests.get(key).remove().onResult(true, payload(fields), null);
    }

    private LunaPlugin.Frame frame() throws Exception {
        Field field = LunaPlugin.class.getDeclaredField("frame");
        field.setAccessible(true);
        return (LunaPlugin.Frame) field.get(plugin);
    }

    private static Map<String, Object> payload(Object[] fields) {
        Map<String, Object> values = new HashMap<>();
        for (int i = 0; i < fields.length; i += 2) values.put((String) fields[i], fields[i + 1]);
        return values;
    }

    private static void require(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
