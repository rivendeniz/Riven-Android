package net.kdt.pojavlaunch.riven;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcAccountSpinner;

import net.kdt.pojavlaunch.LauncherActivity;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.fragments.MainMenuFragment;
import net.kdt.pojavlaunch.modloaders.modpacks.api.CommonApi;
import net.kdt.pojavlaunch.modloaders.modpacks.api.ModLoader;
import net.kdt.pojavlaunch.modloaders.modpacks.api.NotificationDownloadListener;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Riven arayüzünü (HTML/CSS/JS) LauncherActivity'nin üstüne tam ekran WebView olarak koyar.
 * Amethyst'in yerel parçaları (Microsoft girişi, ayarlar, Forge kurucu...) açıldığında WebView gizlenir,
 * ana menüye dönülünce geri gösterilir.
 */
public final class RivenWebHost {
    private static final String TAG = "RivenWebHost";
    private static final String ORIGIN = "https://riven.local";

    private final LauncherActivity activity;
    private WebView web;
    private RivenApi api;
    private boolean loaded = false;

    public RivenWebHost(LauncherActivity activity) {
        this.activity = activity;
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    public void attach() {
        api = new RivenApi(activity, this);
        web = new WebView(activity);
        web.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setBackgroundColor(Color.parseColor("#0d1226"));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setTextZoom(100);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUseWideViewPort(true);

        web.addJavascriptInterface(new Bridge(), "RivenNative");
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) Log.w(TAG, "JS: " + m.message() + " @" + m.sourceId() + ":" + m.lineNumber());
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return intercept(r.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("riven.local".equals(u.getHost())) return false;
                if ("https".equals(u.getScheme())) {
                    try {
                        Intent in = new Intent(Intent.ACTION_VIEW, u);
                        in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        activity.startActivity(in);
                    } catch (Throwable ignored) { }
                }
                return true;
            }
            @Override public void onPageStarted(WebView v, String url, Bitmap f) { loaded = false; }
            @Override public void onPageFinished(WebView v, String url) { loaded = true; }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                // WebView süreci çökerse arayüzü yeniden yükle
                activity.runOnUiThread(() -> { try { web.loadUrl(ORIGIN + "/index.html"); } catch (Throwable ignored) { } });
                return true;
            }
        });

        ViewGroup root = activity.findViewById(android.R.id.content);
        root.addView(web);
        web.loadUrl(ORIGIN + "/index.html");
    }

    // ------------------------------------------------------------------ gösterme / gizleme

    public boolean isShown() { return web != null && web.getVisibility() == View.VISIBLE; }

    public void show() {
        if (web == null) return;
        web.setVisibility(View.VISIBLE);
        web.onResume();
        web.requestFocus();
        if (loaded) web.evaluateJavascript("window.__rivenShown&&window.__rivenShown()", null);
    }

    public void hide() {
        if (web == null) return;
        web.setVisibility(View.GONE);
        web.onPause();
    }

    /** LauncherActivity'deki fragment yaşam döngüsünden çağrılır. */
    public void onFragmentResumed(Fragment f) {
        if (f instanceof MainMenuFragment) show();
        else hide();
    }

    /** Geri tuşu: true dönerse tüketildi. */
    public boolean onBack() {
        if (!isShown()) return false;
        web.evaluateJavascript("(function(){var h=location.hash||'';if(h===''||h==='#/'||h==='#/home'){return 0;}history.back();return 1;})()", value -> {
            if ("0".equals(value) || value == null) activity.runOnUiThread(activity::finish);
        });
        return true;
    }

    public void destroy() {
        if (web != null) {
            ViewGroup p = (ViewGroup) web.getParent();
            if (p != null) p.removeView(web);
            web.destroy();
            web = null;
        }
    }

    // ------------------------------------------------------------------ yerel ekranlar

    public mcAccountSpinner spinner() { return activity.getAccountSpinner(); }

    public void openNative(Class<? extends Fragment> cls, String tag) {
        hide();
        Tools.swapFragment(activity, cls, tag, null);
    }

    public void pickModpack() { activity.modpackImportLauncher.launch(null); }

    /** İndirilmiş modpack dosyasını Amethyst'in kendi kurucusuna verir. */
    public void importModpackFile(File file) {
        PojavApplication.sExecutorService.execute(() -> {
            try {
                ModLoader loaderInfo = new CommonApi(activity.getString(R.string.curseforge_api_key)).importModpack(file);
                //noinspection ResultOfMethodCallIgnored
                file.delete();
                if (loaderInfo == null) return;
                loaderInfo.getDownloadTask(new NotificationDownloadListener(activity, loaderInfo)).run();
            } catch (IllegalArgumentException e) {
                Tools.showError(activity, R.string.not_modpack_file, e);
                ProgressLayout.clearProgress(ProgressLayout.INSTALL_MODPACK);
            } catch (Throwable e) {
                Tools.showErrorRemote(activity, R.string.modpack_install_download_failed, e);
                ProgressLayout.clearProgress(ProgressLayout.INSTALL_MODPACK);
            }
        });
    }

    // ------------------------------------------------------------------ JS köprüsü

    private final class Bridge {
        @JavascriptInterface
        public void request(final String id, final String method, final String path, final String body) {
            PojavApplication.sExecutorService.execute(() -> {
                RivenApi.Resp r;
                try { r = api.handle(method, path, body); }
                catch (Throwable t) { r = new RivenApi.Resp(500, "{\"error\":\"" + String.valueOf(t.getMessage()).replace("\"", "'") + "\"}"); }
                final RivenApi.Resp resp = r;
                final String js = "window.__rivenCb(" + quote(id) + "," + resp.code + "," + quote(resp.body) + ")";
                activity.runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); });
            });
        }

        @JavascriptInterface
        public void toast(String msg) {
            activity.runOnUiThread(() -> Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show());
        }
    }

    private static String quote(String s) {
        return org.json.JSONObject.quote(s == null ? "" : s).replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
    }

    // ------------------------------------------------------------------ varlık sunucusu (https://riven.local/...)

    private WebResourceResponse intercept(Uri u) {
        if (!"riven.local".equals(u.getHost())) return null;
        String path = u.getPath() == null ? "/" : u.getPath();
        if (path.equals("/") || path.isEmpty()) path = "/index.html";
        try {
            if (path.startsWith("/skin/") && path.endsWith(".png")) return skin(path.substring(6, path.length() - 4));
            if (path.contains("..")) return notFound();
            String rel = path.substring(1);
            InputStream in = activity.getAssets().open("riven_web/" + rel);
            return ok(mime(rel), in);
        } catch (IOException e) {
            return notFound();
        }
    }

    private WebResourceResponse ok(String mime, InputStream in) {
        WebResourceResponse r = new WebResourceResponse(mime, mime.startsWith("text/") || mime.contains("javascript") || mime.contains("json") ? "utf-8" : null, in);
        java.util.HashMap<String, String> h = new java.util.HashMap<>();
        h.put("Cache-Control", "no-cache");
        h.put("Accept-Ranges", "none");
        r.setResponseHeaders(h);
        return r;
    }

    private WebResourceResponse notFound() {
        WebResourceResponse r = new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        r.setStatusCodeAndReasonPhrase(404, "Not Found");
        return r;
    }

    /** Oyuncu skin'i (mc-heads) — önbelleğe alınır. */
    private WebResourceResponse skin(String name) {
        if (!name.matches("^\\w{3,16}$")) return notFound();
        File cache = new File(Tools.DIR_CACHE, "skin_" + name + ".png");
        try {
            if (!cache.exists() || System.currentTimeMillis() - cache.lastModified() > 6 * 3600_000L) {
                HttpURLConnection c = (HttpURLConnection) new URL("https://mc-heads.net/skin/" + name).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                if (c.getResponseCode() == 200) {
                    RivenModrinthDownload.save(c.getInputStream(), cache);
                }
                c.disconnect();
            }
            if (cache.exists()) return ok("image/png", new FileInputStream(cache));
        } catch (Throwable ignored) { }
        return notFound();
    }

    private static String mime(String f) {
        String l = f.toLowerCase(Locale.ROOT);
        if (l.endsWith(".html")) return "text/html";
        if (l.endsWith(".js")) return "application/javascript";
        if (l.endsWith(".css")) return "text/css";
        if (l.endsWith(".png")) return "image/png";
        if (l.endsWith(".jpg") || l.endsWith(".jpeg")) return "image/jpeg";
        if (l.endsWith(".svg")) return "image/svg+xml";
        if (l.endsWith(".mp4")) return "video/mp4";
        if (l.endsWith(".webm")) return "video/webm";
        if (l.endsWith(".woff2")) return "font/woff2";
        if (l.endsWith(".ico")) return "image/x-icon";
        if (l.endsWith(".json")) return "application/json";
        return "application/octet-stream";
    }

    /** Küçük yardımcı: akışı dosyaya yazar. */
    private static final class RivenModrinthDownload {
        static void save(InputStream in, File dest) throws IOException {
            File tmp = new File(dest.getPath() + ".part");
            try (InputStream i = in; java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = i.read(buf)) > 0) out.write(buf, 0, n);
            }
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(dest);
        }
    }
}
