package local.luna;

import android.content.Context;
import android.graphics.Color;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import org.json.JSONException;
import org.json.JSONObject;

/** No JavaScript bridge or network access: only host snapshots are passed into the page. */
final class LunaWebView extends WebView {
    private final Supplier<LunaPlugin.Frame> source;
    private final boolean docked;
    private boolean running = true, ready;
    private String previousPayload;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (ready) send(source.get());
            handler.postDelayed(this, 50);
        }
    };

    LunaWebView(Context context, Supplier<LunaPlugin.Frame> source, String htmlPath, boolean docked) {
        super(context);
        this.source = source;
        this.docked = docked;
        setBackgroundColor(Color.BLACK);
        WebSettings settings = getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setDomStorageEnabled(false);
        setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) { previousPayload = null; ready = true; }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
            }
        });
        try (FileInputStream input = new FileInputStream(htmlPath); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = input.read(buffer)) != -1) output.write(buffer, 0, n);
            loadDataWithBaseURL("https://luna.invalid/", new String(output.toByteArray(), StandardCharsets.UTF_8), "text/html", "UTF-8", null);
        } catch (IOException error) {
            loadData("Unable to load LUNA prototype", "text/plain", "UTF-8");
        }
        // KS draws overlay views into a texture; they need not receive a normal
        // window-attachment callback. The factory disposes this loop explicitly.
        handler.post(tick);
    }

    void dispose() {
        running = false;
        handler.removeCallbacks(tick);
        stopLoading();
        destroy();
    }

    private static long roundedTenths(long millis) { return ((Math.max(0, millis) + 50) / 100) * 100; }

    private void send(LunaPlugin.Frame f) {
        try {
            long now = SystemClock.uptimeMillis();
            JSONObject data = new JSONObject();
            data.put("open", (docked ? "docked" : "full").equals(f.mode));
            data.put("docked", docked);
            data.put("phase", f.phase);
            data.put("command", f.command);
            data.put("answer", f.answer);
            data.put("tool", f.tool);
            data.put("streaming", f.streaming);
            data.put("reactive", f.reactive);
            data.put("level", f.level);
            data.put("textScale", f.textScale);
            data.put("rx", f.rx);
            data.put("tx", f.tx);
            data.put("rxMillis", roundedTenths(f.rxMillis + ("listening".equals(f.phase) ? Math.max(0, now - f.phaseAt) : 0)));
            data.put("txMillis", roundedTenths(f.txMillis + ("responding".equals(f.phase) ? Math.max(0, now - f.phaseAt) : 0)));
            data.put("processMillis", f.processMillis);
            String payload = data.toString();
            if (payload.equals(previousPayload)) return;
            previousPayload = payload;
            evaluateJavascript("if(window.lunaPrototypeApply)window.lunaPrototypeApply(JSON.parse(" + JSONObject.quote(payload) + "))", null);
        } catch (JSONException ignored) { }
    }
}
