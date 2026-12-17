package local.luna;

import android.content.Context;
import android.view.View;
import java.util.Map;
import me.jxl.kiosk.plugins.KioskPlugin;
import me.jxl.kiosk.plugins.KsTheme;
import me.jxl.kiosk.plugins.OverlayFactory;
import me.jxl.kiosk.plugins.PluginHost;

/** Experimental renderer; event handling remains shared with the native skin. */
public final class LunaWebPlugin extends LunaPlugin implements KioskPlugin {
    private String htmlPath;

    @Override public synchronized void start(PluginHost host, Map<String, Object> settings) {
        htmlPath = host.assetPath("prototype.html");
        super.start(host, settings);
    }

    @Override protected OverlayFactory createOverlayFactory(String fontPath, boolean docked) {
        String html = htmlPath;
        return new OverlayFactory() {
            @Override public View create(Context context, KsTheme theme) {
                return new LunaWebView(context, () -> currentFrame(), html, docked);
            }
            @Override public void onDestroy(View view) {
                if (view instanceof LunaWebView) ((LunaWebView) view).dispose();
            }
        };
    }
}
