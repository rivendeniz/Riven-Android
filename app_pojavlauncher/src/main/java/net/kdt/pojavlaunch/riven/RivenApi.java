package net.kdt.pojavlaunch.riven;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Looper;

import net.kdt.pojavlaunch.BuildConfig;
import net.kdt.pojavlaunch.JMinecraftVersionList;
import net.kdt.pojavlaunch.LauncherActivity;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.fragments.MicrosoftLoginFragment;
import net.kdt.pojavlaunch.fragments.ProfileTypeSelectFragment;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.prefs.screens.LauncherPreferenceFragment;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;
import net.kdt.pojavlaunch.progresskeeper.ProgressListener;
import net.kdt.pojavlaunch.value.MinecraftAccount;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;
import com.kdt.mcgui.ProgressLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Riven web arayüzünün konuştuğu /api/... sözleşmesinin Android karşılığı.
 * İstekler {@link RivenWebHost} üzerinden JavaScript köprüsüyle gelir, burada Amethyst
 * motorunun sınıflarına (hesaplar, profiller, indirici, başlatıcı) çevrilir.
 */
public final class RivenApi {
    private static final String DEFAULT_MC = "1.21.11";
    private static final Pattern ID = Pattern.compile("[a-f0-9]{1,10}");

    /** HTTP benzeri hata. */
    static final class ApiError extends Exception {
        final int code;
        ApiError(int code, String msg) { super(msg); this.code = code; }
        ApiError(String msg) { this(400, msg); }
    }

    /** Yanıt. */
    public static final class Resp {
        public final int code;
        public final String body;
        Resp(int code, String body) { this.code = code; this.body = body; }
    }

    private final LauncherActivity activity;
    private final Context app;
    private final RivenWebHost host;

    // ---- durum (süreç boyunca)
    private static final Object LOCK = new Object();
    private static final List<String> sLogs = new ArrayList<>();
    private static int sLogBase = 0;                    // sLogs[0]'ın genel sıra numarası
    private static volatile String sStatus = "Hazır";
    private static volatile double sProgress = 0;
    private static volatile String sPreparing = null;
    private static volatile long sPreparingSince = 0;
    private static boolean sProgressHooked = false;

    // ---- FPS BOOST işi
    private static final JSONObject FPS = new JSONObject();
    private static volatile boolean sFpsRunning = false;
    // ---- modpack işi
    private static volatile String sJobState = "idle", sJobMessage = "";

    RivenApi(LauncherActivity activity, RivenWebHost host) {
        this.activity = activity;
        this.app = activity.getApplicationContext();
        this.host = host;
        hookProgress(app);
        try { FPS.put("status", "idle"); FPS.put("instance", JSONObject.NULL); FPS.put("message", ""); FPS.put("steps", new JSONArray()); } catch (JSONException ignored) { }
    }

    // ================================================================== günlük / ilerleme

    static void log(String line) {
        synchronized (LOCK) {
            sLogs.add(line);
            if (sLogs.size() > 800) { sLogs.remove(0); sLogBase++; }
        }
    }

    private static void hookProgress(Context ctx) {
        synchronized (LOCK) {
            if (sProgressHooked) return;
            sProgressHooked = true;
        }
        final Context c = ctx.getApplicationContext();
        String[] keys = {ProgressLayout.DOWNLOAD_MINECRAFT, ProgressLayout.UNPACK_RUNTIME, ProgressLayout.INSTALL_MODPACK,
                ProgressLayout.AUTHENTICATE_MICROSOFT, ProgressLayout.DOWNLOAD_VERSION_LIST};
        for (String k : keys) {
            ProgressKeeper.addListener(k, new ProgressListener() {
                @Override public void onProgressStarted() { }
                @Override public void onProgressUpdated(int progress, int resid, Object... va) {
                    String msg;
                    try { msg = va == null || va.length == 0 ? c.getString(resid) : c.getString(resid, va); }
                    catch (Throwable t) { msg = "Çalışıyor…"; }
                    if (!msg.equals(sStatus)) log(msg);
                    sStatus = msg;
                    sProgress = progress < 0 ? 0 : Math.min(1.0, progress / 100.0);
                }
                @Override public void onProgressEnded() {
                    if (!ProgressKeeper.hasOngoingTasks()) { sStatus = "Hazır"; sProgress = 0; }
                }
            });
        }
    }

    // ================================================================== yardımcılar

    private <T> T onUi(Callable<T> c) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper()) return c.call();
        final AtomicReference<T> res = new AtomicReference<>();
        final AtomicReference<Throwable> err = new AtomicReference<>();
        final CountDownLatch latch = new CountDownLatch(1);
        activity.runOnUiThread(() -> {
            try { res.set(c.call()); } catch (Throwable t) { err.set(t); } finally { latch.countDown(); }
        });
        if (!latch.await(15, TimeUnit.SECONDS)) throw new ApiError(504, "Arayüz yanıt vermedi.");
        if (err.get() != null) {
            Throwable t = err.get();
            if (t instanceof Exception) throw (Exception) t;
            throw new RuntimeException(t);
        }
        return res.get();
    }

    private SharedPreferences cfg() { return app.getSharedPreferences("riven_cfg", Context.MODE_PRIVATE); }

    private static JSONObject ok() throws JSONException { return new JSONObject().put("ok", true); }

    private static JSONObject parseQuery(String qs) {
        JSONObject o = new JSONObject();
        if (qs == null || qs.isEmpty()) return o;
        for (String part : qs.split("&")) {
            int i = part.indexOf('=');
            try {
                String k = java.net.URLDecoder.decode(i < 0 ? part : part.substring(0, i), "UTF-8");
                String v = i < 0 ? "" : java.net.URLDecoder.decode(part.substring(i + 1), "UTF-8");
                o.put(k, v);
            } catch (Exception ignored) { }
        }
        return o;
    }

    // ================================================================== yönlendirme

    /** Arka plan iş parçacığında çağrılır. */
    public Resp handle(String method, String fullPath, String bodyText) {
        try {
            String path = fullPath;
            String qs = "";
            int qi = fullPath.indexOf('?');
            if (qi >= 0) { path = fullPath.substring(0, qi); qs = fullPath.substring(qi + 1); }
            JSONObject query = parseQuery(qs);
            JSONObject body = new JSONObject();
            if ("POST".equals(method) && bodyText != null && !bodyText.trim().isEmpty()) {
                try { body = new JSONObject(bodyText); } catch (JSONException e) { return new Resp(400, err("Geçersiz JSON.")); }
            }
            Object out = route(method, path, query, body);
            return new Resp(200, out == null ? "{}" : out.toString());
        } catch (ApiError e) {
            return new Resp(e.code, err(e.getMessage()));
        } catch (Throwable t) {
            log("Beklenmeyen hata: " + t);
            android.util.Log.w("RivenApi", t);
            String m = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            return new Resp(500, err("Beklenmeyen hata: " + m));
        }
    }

    private static String err(String m) {
        try { return new JSONObject().put("error", m).toString(); } catch (JSONException e) { return "{\"error\":\"hata\"}"; }
    }

    private Object route(String m, String p, JSONObject q, JSONObject b) throws Exception {
        final boolean get = "GET".equals(m), post = "POST".equals(m);
        Matcher mt;

        if (get && p.equals("/state")) return state(q);
        if (post && p.equals("/bye")) return ok();
        if (get && p.equals("/win/info")) return new JSONObject().put("native", false).put("os", "android");
        if (get && p.equals("/win/bounds")) return new JSONObject().put("x", 0).put("y", 0).put("w", 0).put("h", 0).put("max", true);
        if (post && p.startsWith("/win/")) return ok();
        if (post && p.equals("/update/check")) return ok();
        if (post && p.equals("/update/install")) return ok();

        // ---- sürümler
        if (get && p.equals("/versions")) return versions();
        if (get && p.equals("/forge/supported")) return new JSONObject().put("versions", new JSONArray());

        // ---- instance'lar
        if (get && p.equals("/instances")) {
            JSONArray arr = new JSONArray();
            for (RivenInstances.Inst i : RivenInstances.all(app)) arr.put(RivenInstances.toJson(app, i));
            return new JSONObject().put("instances", arr);
        }
        if (post && p.equals("/instances")) {
            String loader = b.optString("loader", "");
            String mc = b.optString("mc_version", DEFAULT_MC);
            if (loader.isEmpty()) loader = defaultLoader(mc);
            if ("optifine".equals(loader)) loader = "vanilla";
            RivenInstances.Inst i = RivenInstances.create(app, b.optString("name", "Yeni instance"), mc, loader, b.optInt("color", 0),
                    b.has("icon_key") && !b.isNull("icon_key") ? b.optString("icon_key") : null);
            tuneInstanceOptions(i);
            return new JSONObject().put("instance", RivenInstances.toJson(app, i));
        }
        mt = Pattern.compile("^/instances/(" + ID.pattern() + ")/([a-z/\\-]+)$").matcher(p);
        if (mt.matches()) return instanceRoute(m, mt.group(1), mt.group(2), q, b);

        // ---- Modrinth / CurseForge
        if (get && (p.equals("/modrinth/search") || p.equals("/curseforge/search"))) return search(p.startsWith("/curseforge"), q);
        if (post && p.equals("/modrinth/install")) return modInstall(b, null);
        if (post && p.equals("/curseforge/install")) throw new ApiError(400, "CurseForge Android sürümünde henüz desteklenmiyor. Modrinth'i kullan.");
        if (post && p.equals("/project/version")) {
            if ("curseforge".equals(b.optString("source"))) throw new ApiError(400, "CurseForge Android sürümünde henüz desteklenmiyor.");
            return modInstall(b, b.optString("version_id", ""));
        }
        if (get && p.equals("/project/info")) return projectInfo(q);
        if (post && p.equals("/modpack/install")) return modpackInstall(b);
        if (get && p.equals("/modpack/status")) return new JSONObject().put("state", sJobState).put("message", sJobMessage);
        if (get && p.equals("/curseforge/status")) return new JSONObject().put("configured", false).put("baked", false);
        if (post && p.equals("/curseforge/key")) throw new ApiError(400, "CurseForge Android sürümünde henüz desteklenmiyor.");

        // ---- hesap
        if (get && p.equals("/account")) return accountInfo();
        if (post && p.equals("/account/offline")) return accountOffline(b.optString("name", "").trim());
        if (post && p.equals("/account/select")) return accountSelect(b.optString("name", ""));
        if (post && p.equals("/account/delete")) return accountDelete(b.optString("name", ""));
        if (post && p.equals("/account/mode")) return accountMode(b.optString("mode", ""));
        if (post && p.equals("/account/logout")) return accountDelete(null);
        if (post && p.equals("/account/microsoft-native")) {
            onUi(() -> { host.openNative(MicrosoftLoginFragment.class, MicrosoftLoginFragment.TAG); return null; });
            return ok();
        }
        if (get && p.equals("/account/device-status")) return new JSONObject().put("status", "idle").put("message", "");
        if (post && (p.equals("/account/device-start") || p.equals("/account/browser-start") || p.equals("/account/device-open"))) {
            onUi(() -> { host.openNative(MicrosoftLoginFragment.class, MicrosoftLoginFragment.TAG); return null; });
            return new JSONObject().put("native", true).put("user_code", "").put("display_uri", "microsoft.com");
        }

        // ---- görünüm / ayarlar
        if (post && p.equals("/theme")) {
            String t = b.optString("theme", "aqua");
            SharedPreferences.Editor e = cfg().edit().putString("theme", t);
            if ("custom".equals(t)) {
                String col = b.optString("color", "");
                if (!col.matches("^#[0-9a-fA-F]{6}$")) throw new ApiError("Geçersiz renk.");
                e.putString("accent", col.toLowerCase(Locale.ROOT));
            }
            e.apply();
            return new JSONObject().put("theme", t).put("accent", cfg().getString("accent", ""));
        }
        if (post && p.equals("/nycfg")) { cfg().edit().putString("ny_cfg", b.optString("cfg", "")).apply(); return ok(); }
        if (post && p.equals("/gametheme")) {
            String md = b.optString("mode", "auto");
            cfg().edit().putString("riven_theme", md).apply();
            return new JSONObject().put("mode", md).put("now", "night");
        }
        if (post && p.equals("/gameui")) {
            SharedPreferences.Editor e = cfg().edit();
            if (b.has("accent")) e.putString("ui_accent", b.optString("accent"));
            if (b.has("glass")) e.putInt("ui_glass", Math.max(0, Math.min(100, b.optInt("glass", 62))));
            if (b.has("hud")) e.putBoolean("ui_hud", b.optBoolean("hud", true));
            e.apply();
            return new JSONObject().put("ui_accent", cfg().getString("ui_accent", "#22d3ee")).put("ui_glass", cfg().getInt("ui_glass", 62))
                    .put("ui_hud", cfg().getBoolean("ui_hud", true));
        }
        if (post && p.equals("/lang")) {
            String l = b.optString("lang", "tr");
            if (!l.equals("tr") && !l.equals("en")) throw new ApiError("Geçersiz dil.");
            cfg().edit().putString("lang", l).apply();
            return new JSONObject().put("lang", l);
        }
        if (get && p.equals("/discord")) return new JSONObject().put("enabled", false).put("connected", false).put("available", false);
        if (post && p.equals("/discord")) return new JSONObject().put("enabled", false).put("connected", false).put("available", false);
        if (get && p.equals("/diagnose")) return diagnose();
        if (post && (p.equals("/open-link") || p.equals("/open-external"))) return openLink(b.optString("url", ""));
        if (get && p.equals("/friends")) return new JSONObject().put("friends", new JSONArray());
        if (post && p.equals("/friends")) return new JSONObject().put("friends", new JSONArray());
        if (post && p.equals("/friends/remove")) return new JSONObject().put("friends", new JSONArray());
        if (get && p.equals("/skins")) return new JSONObject().put("skins", new JSONArray()).put("active", JSONObject.NULL);
        if (post && p.startsWith("/skin")) return ok();
        if (post && p.equals("/crash/dismiss")) return ok();

        // ---- FPS / performans
        if (get && p.equals("/fps-boost")) return fpsSnapshot();
        if (post && p.equals("/fps-boost")) return fpsStart();
        if (get && p.equals("/perf")) return perfInfo();
        if (post && p.equals("/perf")) return perfSet(b);

        // ---- yerel (native) Amethyst ekranları
        if (post && p.startsWith("/native/")) return nativeScreen(p.substring(8));

        throw new ApiError(404, "Bulunamadı.");
    }

    // ================================================================== durum

    private JSONObject state(JSONObject q) throws Exception {
        int since = 0;
        try { since = Integer.parseInt(q.optString("since", "0")); } catch (Exception ignored) { }
        JSONArray logs = new JSONArray();
        int idx;
        synchronized (LOCK) {
            int from = Math.max(since, sLogBase);
            for (int i = from - sLogBase; i < sLogs.size(); i++) logs.put(new JSONObject().put("t", sLogs.get(i)));
            idx = sLogBase + sLogs.size();
        }
        String preparing = null;
        if (sPreparing != null) {
            boolean busy = ProgressKeeper.hasOngoingTasks();
            if (busy || System.currentTimeMillis() - sPreparingSince < 5000) preparing = sPreparing;
            else sPreparing = null;
        }
        JSONObject o = new JSONObject();
        o.put("status", sStatus);
        o.put("progress", sProgress);
        o.put("preparing", preparing == null ? JSONObject.NULL : preparing);
        o.put("running", new JSONArray());
        o.put("account", accountInfo());
        o.put("logs", logs);
        o.put("log_idx", idx);
        SharedPreferences c = cfg();
        o.put("theme", c.getString("theme", "aqua"));
        o.put("accent", c.getString("accent", ""));
        o.put("lang", c.getString("lang", "tr"));
        o.put("ny_cfg", c.getString("ny_cfg", ""));
        o.put("game_theme", c.getString("riven_theme", "auto"));
        o.put("ui_accent", c.getString("ui_accent", "#22d3ee"));
        o.put("ui_glass", c.getInt("ui_glass", 62));
        o.put("ui_hud", c.getBoolean("ui_hud", true));
        JSONArray presets = new JSONArray();
        String[][] pr = {{"turkuaz", "Turkuaz", "#22d3ee"}, {"zumrut", "Zümrüt", "#22c55e"}, {"okyanus", "Okyanus", "#38bdf8"},
                {"ametist", "Ametist", "#a855f7"}, {"gul", "Gül", "#fb7185"}, {"kehribar", "Kehribar", "#f59e0b"}, {"kizil", "Kızıl", "#ef4444"}};
        for (String[] r : pr) presets.put(new JSONArray().put(r[0]).put(r[1]).put(r[2]));
        o.put("ui_presets", presets);
        o.put("update", new JSONObject().put("state", "idle").put("version", "").put("progress", 0).put("message", ""));
        o.put("app_version", BuildConfig.VERSION_NAME);
        o.put("mobile", true);
        o.put("crash", JSONObject.NULL);
        return o;
    }

    private JSONObject versions() throws Exception {
        List<String> v = new ArrayList<>();
        String latest = null;
        try {
            Object t = ExtraCore.getValue(ExtraConstants.RELEASE_TABLE);
            if (t instanceof JMinecraftVersionList) {
                JMinecraftVersionList l = (JMinecraftVersionList) t;
                if (l.latest != null) latest = l.latest.get("release");
                if (l.versions != null) for (JMinecraftVersionList.Version ver : l.versions) {
                    if (ver != null && "release".equals(ver.type) && ver.id != null && ver.id.matches("^\\d+\\.\\d+(\\.\\d+)?$")) v.add(ver.id);
                }
            }
        } catch (Throwable ignored) { }
        if (v.isEmpty()) {
            // Liste henüz inmediyse: yüklü sürümler + bilinen bazı sürümler
            File[] dirs = new File(Tools.DIR_HOME_VERSION).listFiles();
            if (dirs != null) for (File d : dirs) if (d.getName().matches("^\\d+\\.\\d+(\\.\\d+)?$")) v.add(d.getName());
            for (String s : new String[]{"1.21.11", "1.21.8", "1.21.4", "1.21.1", "1.20.6", "1.20.4", "1.20.1", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.9", "1.7.10"}) v.add(s);
        }
        Set<String> seen = new HashSet<>(v);
        v = new ArrayList<>(seen);
        Collections.sort(v, (a, c) -> RivenTuner.cmpVersion(c, a));
        String def = latest != null && v.contains(latest) ? latest : (v.contains(DEFAULT_MC) ? DEFAULT_MC : v.get(0));
        return new JSONObject().put("versions", new JSONArray(v)).put("default", def);
    }

    private static String defaultLoader(String mc) {
        // Fabric 1.14+ için var; daha eskide vanilla
        return RivenTuner.cmpVersion(mc, "1.14") >= 0 ? "fabric" : "vanilla";
    }

    // ================================================================== instance rotaları

    private Object instanceRoute(String m, String id, String sub, JSONObject q, JSONObject b) throws Exception {
        final boolean get = "GET".equals(m), post = "POST".equals(m);
        RivenInstances.Inst i = RivenInstances.find(app, id);

        if (post && sub.equals("update")) return new JSONObject().put("instance", RivenInstances.toJson(app, RivenInstances.update(app, id, b)));
        if (post && sub.equals("delete")) { RivenInstances.remove(app, i); return ok(); }
        if (post && sub.equals("launch")) return launch(i);
        if (post && sub.equals("folder")) return ok();   // Android'de dosya yöneticisi açılmaz; yol arayüzde gösterilir
        if (post && sub.equals("icon")) throw new ApiError("Özel simge Android'de henüz desteklenmiyor.");
        if (post && sub.equals("icon/reset")) return new JSONObject().put("instance", RivenInstances.toJson(app, i));
        if (post && sub.equals("crash/fix")) return ok();

        if (get && sub.equals("content")) {
            String ct = q.optString("type", "mods");
            if (!ct.matches("^(mods|resourcepacks|shaders)$")) throw new ApiError("Geçersiz tür.");
            return new JSONObject().put("items", RivenModrinth.list(i.gameDir, ct)).put("identifying", false);
        }
        if (get && sub.equals("content/info")) {
            String ct = q.optString("type", "mods");
            if (!ct.matches("^(mods|resourcepacks|shaders)$")) throw new ApiError("Geçersiz tür.");
            String f = RivenModrinth.safeName(q.optString("filename", ""), ct);
            File file = new File(RivenModrinth.contentDir(i.gameDir, ct), f);
            if (!file.exists()) file = new File(file.getPath() + ".disabled");
            if (!file.exists()) throw new ApiError(404, "Dosya bulunamadı.");
            return new JSONObject().put("title", f).put("filename", f).put("size", file.length()).put("version", JSONObject.NULL);
        }
        if (post && (sub.equals("content/toggle") || sub.equals("content/delete"))) {
            String ct = b.optString("type", "mods");
            if (!ct.matches("^(mods|resourcepacks|shaders)$")) throw new ApiError("Geçersiz tür.");
            String f = RivenModrinth.safeName(b.optString("filename", ""), ct);
            if ("mods".equals(ct) && f.toLowerCase(Locale.ROOT).startsWith("riventag")) throw new ApiError("Bu launcher'ın kendi modu.");
            if (sub.endsWith("toggle")) return new JSONObject().put("enabled", RivenModrinth.toggle(i.gameDir, ct, f));
            RivenModrinth.delete(i.gameDir, ct, f);
            return ok();
        }
        if (get && sub.equals("worlds")) {
            JSONArray items = new JSONArray();
            File[] saves = new File(i.gameDir, "saves").listFiles();
            if (saves != null) {
                for (File s : saves) {
                    if (!new File(s, "level.dat").exists()) continue;
                    items.put(new JSONObject().put("folder", s.getName()).put("name", s.getName()).put("last_played", s.lastModified() / 1000.0)
                            .put("size", dirSize(s)));
                }
            }
            return new JSONObject().put("items", items);
        }
        if (post && sub.equals("worlds/folder")) return ok();
        if (post && sub.equals("worlds/delete")) {
            String f = b.optString("folder", "");
            if (f.isEmpty() || f.contains("/") || f.contains("\\") || f.contains("..")) throw new ApiError("Geçersiz klasör.");
            RivenInstances.deleteRecursive(new File(new File(i.gameDir, "saves"), f));
            return ok();
        }
        if (get && sub.equals("servers")) return new JSONObject().put("servers", new JSONArray()).put("items", new JSONArray());
        if (post && (sub.equals("servers/add") || sub.equals("servers/delete"))) throw new ApiError("Sunucu listesi düzenleme Android'de henüz desteklenmiyor; sunucuları oyunun içinden ekle.");
        throw new ApiError(404, "Bulunamadı.");
    }

    private static long dirSize(File d) {
        long n = 0;
        File[] kids = d.listFiles();
        if (kids == null) return 0;
        for (File k : kids) n += k.isDirectory() ? dirSize(k) : k.length();
        return n;
    }

    // ================================================================== oyunu başlat

    private void tuneInstanceOptions(RivenInstances.Inst i) {
        try {
            if (!cfg().getBoolean("auto_tune", true)) return;
            RivenTuner.Device d = RivenTuner.detect(activity);
            RivenTuner.Plan plan = RivenTuner.plan(activity, d, cfg().getString("perf_mode", "auto"), i.mc);
            RivenTuner.applyOptions(i.gameDir, plan, false);
        } catch (Throwable t) { log("Otomatik ayar uygulanamadı: " + t.getMessage()); }
    }

    private JSONObject launch(RivenInstances.Inst i) throws Exception {
        if (ProgressLayout.hasProcesses()) throw new ApiError("Devam eden bir indirme / kurulum var, bitmesini bekle.");
        // Hesap seçili mi?
        MinecraftAccount acc = PojavProfile.getCurrentProfileContent(app, null);
        if (acc == null) throw new ApiError(401, "Önce bir hesap seç: Microsoft ile giriş yap ya da çevrimdışı oyuncu adı gir.");

        // Otomatik FPS ayarı
        if (cfg().getBoolean("auto_tune", true)) {
            try {
                RivenTuner.Device d = RivenTuner.detect(activity);
                RivenTuner.Plan plan = RivenTuner.plan(activity, d, cfg().getString("perf_mode", "auto"), i.mc);
                RivenTuner.applyGlobal(activity, plan);
                RivenTuner.applyOptions(i.gameDir, plan, false);
                String auto = RivenTuner.rendererFor(plan, i.mc);
                LauncherProfiles.load();
                MinecraftProfile prof = LauncherProfiles.mainProfileJson.profiles.get(i.key);
                if (prof != null && auto != null) {
                    JSONObject meta = RivenInstances.meta(app, i.key);
                    String prevAuto = meta.optString("auto_renderer", "");
                    // Oyuncu elle farklı bir çizici seçtiyse ona dokunma
                    if (prof.pojavRendererName == null || prof.pojavRendererName.equals(prevAuto)) {
                        prof.pojavRendererName = auto;
                        meta.put("auto_renderer", auto);
                        RivenInstances.saveMeta(app, i.key, meta);
                        LauncherProfiles.write();
                    }
                }
                log("Otomatik ayar: " + plan.tier + " • RAM " + plan.ramMb + " MB • çözünürlük %" + plan.resolutionPct
                        + " • çizici " + (auto == null ? "varsayılan" : auto));
            } catch (Throwable t) { log("Otomatik ayar uygulanamadı: " + t.getMessage()); }
        }

        JSONObject meta = RivenInstances.meta(app, i.key);
        meta.put("last_played", System.currentTimeMillis() / 1000.0);
        RivenInstances.saveMeta(app, i.key, meta);

        LauncherPreferences.DEFAULT_PREF.edit().putString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, i.key).commit();
        sPreparing = i.id;
        sPreparingSince = System.currentTimeMillis();
        sStatus = "Oyun hazırlanıyor…";
        log("Başlatılıyor: " + (i.prof.name == null ? i.prof.lastVersionId : i.prof.name));
        onUi(() -> { ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true); return null; });
        return ok();
    }

    // ================================================================== modlar

    private RivenInstances.Inst instOf(JSONObject b) throws ApiError {
        return RivenInstances.find(app, b.optString("instance", ""));
    }

    private static String loaderForMods(String loader) {
        if ("fabric".equals(loader) || "forge".equals(loader) || "quilt".equals(loader) || "neoforge".equals(loader)) return loader;
        return null;
    }

    private JSONObject search(boolean cf, JSONObject q) throws Exception {
        if (cf) throw new ApiError(400, "CurseForge Android sürümünde henüz desteklenmiyor. Modrinth'i kullan.");
        String ptype = q.optString("type", "mod");
        if (!ptype.matches("^(mod|resourcepack|shader|modpack)$")) throw new ApiError("Geçersiz tür.");
        RivenInstances.Inst inst = q.optString("instance", "").isEmpty() ? null : RivenInstances.find(app, q.optString("instance"));
        int off = 0;
        try { off = Math.max(0, Integer.parseInt(q.optString("offset", "0"))); } catch (Exception ignored) { }
        JSONObject r = RivenModrinth.search(ptype, q.optString("q", "").trim(), inst == null ? null : loaderForMods(inst.loader),
                inst == null ? null : inst.mc, off, q.optString("sort", "relevance"), q.optString("mc", ""));
        if (inst != null && !"modpack".equals(ptype)) RivenModrinth.markInstalled(r, inst.gameDir, RivenModrinth.ctypeOf(ptype));
        return r;
    }

    private JSONObject modInstall(JSONObject b, String versionId) throws Exception {
        RivenInstances.Inst i = instOf(b);
        String t = b.optString("type", "mod");
        if (!t.matches("^(mod|resourcepack|shader)$")) throw new ApiError("Geçersiz tür.");
        if ("mod".equals(t) && loaderForMods(i.loader) == null) throw new ApiError("Bu instance'a mod kurulamaz (Fabric / Forge gerekir).");
        String pid = b.optString("project_id", "");
        if (!pid.matches("^[A-Za-z0-9_\\-]{1,64}$")) throw new ApiError("Geçersiz proje.");
        if (versionId != null && !versionId.isEmpty() && !versionId.matches("^[A-Za-z0-9_\\-]{1,64}$")) throw new ApiError("Geçersiz sürüm.");
        synchronized (RivenApi.class) {
            return RivenModrinth.install(i.gameDir, loaderForMods(i.loader), i.mc, t, pid, versionId == null || versionId.isEmpty() ? null : versionId, null);
        }
    }

    private JSONObject projectInfo(JSONObject q) throws Exception {
        if ("curseforge".equals(q.optString("source"))) throw new ApiError(400, "CurseForge Android sürümünde henüz desteklenmiyor.");
        String pid = q.optString("project_id", q.optString("id", ""));
        if (!pid.matches("^[A-Za-z0-9_\\-]{1,64}$")) throw new ApiError("Geçersiz proje.");
        RivenInstances.Inst inst = q.optString("instance", "").isEmpty() ? null : RivenInstances.find(app, q.optString("instance"));
        return RivenModrinth.projectInfo(pid, q.optString("type", "mod"), inst == null ? null : inst.gameDir,
                inst == null ? null : loaderForMods(inst.loader), inst == null ? null : inst.mc);
    }

    /** Modrinth modpack'ini indirir ve Amethyst'in kendi modpack kurucusuna verir. */
    private JSONObject modpackInstall(JSONObject b) throws Exception {
        final String pid = b.optString("project_id", "");
        if (!pid.matches("^[A-Za-z0-9_\\-]{1,64}$")) throw new ApiError("Geçersiz proje.");
        if ("curseforge".equals(b.optString("source", "modrinth"))) throw new ApiError("CurseForge Android sürümünde henüz desteklenmiyor.");
        if ("running".equals(sJobState)) throw new ApiError("Başka bir paket kuruluyor.");
        final String mc = b.optString("mc_version", "");
        sJobState = "running";
        sJobMessage = "Paket indiriliyor…";
        PojavApplication.sExecutorService.execute(() -> {
            try {
                String[] f = RivenModrinth.modpackFile(pid, mc);
                File dest = new File(Tools.DIR_CACHE, "import_modpack_placeholdername.cf");
                RivenModrinth.download(f[0], dest, null);
                sJobMessage = "Paket kuruluyor…";
                onUi(() -> { host.importModpackFile(dest); return null; });
                sJobState = "done";
                sJobMessage = "Kurulum ilerlemesi alt çubukta görünür.";
            } catch (Throwable t) {
                sJobState = "error";
                sJobMessage = t.getMessage() == null ? t.toString() : t.getMessage();
                log("Modpack kurulamadı: " + sJobMessage);
            }
        });
        return ok();
    }

    // ================================================================== hesaplar

    private JSONObject accountInfo() throws JSONException {
        JSONArray list = new JSONArray();
        String current = PojavProfile.getCurrentProfileName(app);
        MinecraftAccount sel = null;
        boolean hasMs = false;
        for (String name : PojavProfile.getAllProfilesList()) {
            MinecraftAccount a = MinecraftAccount.load(name);
            if (a == null) continue;
            boolean ms = !a.isLocal() && !a.isDemo();
            if (ms) hasMs = true;
            boolean selected = name.equals(current);
            if (selected) sel = a;
            list.put(new JSONObject().put("name", name).put("mode", a.isDemo() ? "demo" : ms ? "microsoft" : "offline").put("selected", selected));
        }
        boolean msSel = sel != null && !sel.isLocal() && !sel.isDemo();
        JSONObject o = new JSONObject();
        o.put("has_session", hasMs);
        o.put("name_set", list.length() > 0);
        o.put("imported", false);
        o.put("mode", msSel ? "microsoft" : "offline");
        o.put("name", sel != null ? sel.username : cfg().getString("offline_name", "Oyuncu"));
        o.put("offline_name", cfg().getString("offline_name", sel != null && sel.isLocal() ? sel.username : "Oyuncu"));
        o.put("client_id", "");
        o.put("client_id_baked", true);
        o.put("keyring", true);
        o.put("curseforge", false);
        o.put("accounts", list);
        o.put("selected", sel != null ? sel.username : JSONObject.NULL);
        return o;
    }

    private JSONObject accountOffline(String name) throws Exception {
        if (!name.matches("^[A-Za-z0-9_]{3,16}$")) throw new ApiError("Ad 3-16 karakter olmalı (harf, rakam, _).");
        cfg().edit().putString("offline_name", name).apply();
        onUi(() -> {
            if (new File(Tools.DIR_ACCOUNT_NEW, name + ".json").exists()) host.spinner().selectAccount(name);
            else ExtraCore.setValue(ExtraConstants.MOJANG_LOGIN_TODO, new String[]{name, ""});   // spinner çevrimdışı hesabı oluşturup seçer
            return null;
        });
        // hesap spinner'da seçilene kadar kısa süre bekle
        for (int k = 0; k < 20; k++) {
            if (name.equals(PojavProfile.getCurrentProfileName(app))) break;
            Thread.sleep(100);
        }
        return accountInfo();
    }

    private JSONObject accountSelect(String name) throws Exception {
        if (!name.matches("^[A-Za-z0-9_.\\- ]{1,64}$") || !new File(Tools.DIR_ACCOUNT_NEW, name + ".json").exists()) throw new ApiError(404, "Hesap bulunamadı.");
        onUi(() -> host.spinner().selectAccount(name));
        for (int k = 0; k < 20; k++) {
            if (name.equals(PojavProfile.getCurrentProfileName(app))) break;
            Thread.sleep(100);
        }
        return accountInfo();
    }

    /** name == null: seçili hesabı çıkar. */
    private JSONObject accountDelete(String name) throws Exception {
        final String target = name == null ? PojavProfile.getCurrentProfileName(app) : name;
        if (target == null || target.isEmpty()) return accountInfo();
        if (!target.matches("^[A-Za-z0-9_.\\- ]{1,64}$")) throw new ApiError("Geçersiz hesap.");
        onUi(() -> host.spinner().removeAccountByName(target));
        return accountInfo();
    }

    private JSONObject accountMode(String mode) throws Exception {
        boolean wantMs = "microsoft".equals(mode);
        for (String n : PojavProfile.getAllProfilesList()) {
            MinecraftAccount a = MinecraftAccount.load(n);
            if (a == null) continue;
            boolean ms = !a.isLocal() && !a.isDemo();
            if (ms == wantMs && !a.isDemo()) return accountSelect(n);
        }
        throw new ApiError(wantMs ? "Kayıtlı Microsoft hesabı yok; önce giriş yap." : "Kayıtlı çevrimdışı oyuncu yok; önce bir ad gir.");
    }

    // ================================================================== FPS ve cihaz

    private JSONObject perfInfo() throws Exception {
        RivenTuner.Device d = RivenTuner.detect(activity);
        String mode = cfg().getString("perf_mode", "auto");
        RivenTuner.Plan plan = RivenTuner.plan(activity, d, mode, DEFAULT_MC);
        JSONObject o = RivenTuner.toJson(d, plan, mode);
        o.put("auto_tune", cfg().getBoolean("auto_tune", true));
        return o;
    }

    private JSONObject perfSet(JSONObject b) throws Exception {
        SharedPreferences.Editor e = cfg().edit();
        if (b.has("mode")) {
            String mo = b.optString("mode", "auto");
            if (!mo.matches("^(auto|maxfps|balanced|quality)$")) throw new ApiError("Geçersiz mod.");
            e.putString("perf_mode", mo);
        }
        if (b.has("auto_tune")) e.putBoolean("auto_tune", b.optBoolean("auto_tune", true));
        e.apply();
        RivenTuner.Device d = RivenTuner.detect(activity);
        RivenTuner.Plan plan = RivenTuner.plan(activity, d, cfg().getString("perf_mode", "auto"), DEFAULT_MC);
        if (b.optBoolean("apply_now", false)) {
            RivenTuner.applyGlobal(activity, plan);
            int n = 0;
            for (RivenInstances.Inst i : RivenInstances.all(app)) {
                RivenTuner.Plan ip = RivenTuner.plan(activity, d, cfg().getString("perf_mode", "auto"), i.mc);
                if (RivenTuner.applyOptions(i.gameDir, ip, true)) n++;
            }
            log("Otomatik FPS ayarı uygulandı (" + plan.tier + "), " + n + " instance güncellendi.");
        }
        return perfInfo();
    }

    private JSONObject fpsSnapshot() throws JSONException {
        synchronized (FPS) { return new JSONObject(FPS.toString()); }
    }

    /** "FPS BOOST" adlı Fabric instance'ı oluşturur ve cihaza uygun FPS modlarını Modrinth'ten kurar. */
    private JSONObject fpsStart() throws Exception {
        synchronized (FPS) {
            if (sFpsRunning) return new JSONObject(FPS.toString());
            sFpsRunning = true;
        }
        final RivenTuner.Device d = RivenTuner.detect(activity);
        final String mc = fpsMcVersion();
        final RivenTuner.Plan plan = RivenTuner.plan(activity, d, cfg().getString("perf_mode", "auto"), mc);
        String[][] meta = {
                {"fabric-api", "Fabric API", "Modların çalışması için gereken temel kütüphane"},
                {"lithium", "Lithium", "Oyun mantığını hızlandırır (mob yapay zekâsı, fizik)"},
                {"ferrite-core", "FerriteCore", "RAM kullanımını ciddi şekilde azaltır"},
                {"modernfix", "ModernFix", "Açılışı hızlandırır, bellek sorunlarını giderir"},
                {"entityculling", "Entity Culling", "Görünmeyen yaratıkları hiç çizmez"},
                {"moreculling", "More Culling", "Görünmeyen blok yüzeylerini çizmez"},
                {"immediatelyfast", "ImmediatelyFast", "Arayüz ve yazı çizimini hızlandırır"},
                {"dynamic-fps", "Dynamic FPS", "Oyun arka plandayken kaynak kullanımını düşürür"},
                {"krypton", "Krypton", "Çok oyunculu bağlantıyı hafifletir"},
                {"sodium", "Sodium", "Çizim motorunu baştan yazar (güçlü cihazlarda)"},
                {"sodium-extra", "Sodium Extra", "Sodium için ek grafik ayarları"}};
        final List<String[]> steps = new ArrayList<>();
        for (String[] m : meta) if (plan.modSlugs.contains(m[0])) steps.add(m);
        synchronized (FPS) {
            FPS.put("status", "running");
            FPS.put("message", "");
            JSONArray arr = new JSONArray();
            for (String[] m : steps) arr.put(new JSONObject().put("slug", m[0]).put("title", m[1]).put("desc", m[2]).put("state", "wait").put("detail", ""));
            FPS.put("steps", arr);
        }
        PojavApplication.sExecutorService.execute(() -> {
            try {
                RivenInstances.Inst inst = null;
                for (RivenInstances.Inst x : RivenInstances.all(app)) {
                    if ("FPS BOOST".equals(x.prof.name) && "fabric".equals(x.loader)) { inst = x; break; }
                }
                if (inst == null) inst = RivenInstances.create(app, "FPS BOOST", mc, "fabric", 7, "bolt");
                synchronized (FPS) { FPS.put("instance", inst.id); }
                tuneInstanceOptions(inst);
                JSONArray arr;
                boolean anyError = false;
                for (int k = 0; k < steps.size(); k++) {
                    String slug = steps.get(k)[0];
                    setStep(k, "installing", "");
                    try {
                        JSONObject r = RivenModrinth.install(inst.gameDir, "fabric", inst.mc, "mod", slug, null, null);
                        setStep(k, "ok", r.optBoolean("skipped") ? "zaten kurulu" : "");
                    } catch (Throwable t) {
                        anyError = true;
                        setStep(k, "error", t.getMessage() == null ? t.toString() : t.getMessage());
                    }
                }
                synchronized (FPS) {
                    FPS.put("status", anyError ? "partial" : "done");
                    FPS.put("message", anyError ? "Bazı modlar kurulamadı (bu sürüm için uyumlu dosya yok olabilir)." : "Tamam! FPS BOOST instance'ı hazır.");
                }
            } catch (Throwable t) {
                synchronized (FPS) {
                    try { FPS.put("status", "error"); FPS.put("message", t.getMessage() == null ? t.toString() : t.getMessage()); } catch (JSONException ignored) { }
                }
            } finally {
                sFpsRunning = false;
            }
        });
        return fpsSnapshot();
    }

    private void setStep(int idx, String state, String detail) {
        synchronized (FPS) {
            try {
                JSONArray arr = FPS.getJSONArray("steps");
                JSONObject s = arr.getJSONObject(idx);
                s.put("state", state);
                s.put("detail", detail);
            } catch (JSONException ignored) { }
        }
    }

    private String fpsMcVersion() {
        try {
            JSONObject v = versions();
            JSONArray arr = v.getJSONArray("versions");
            // Fabric + FPS modlarının hepsinin olduğu, güncel ama sürümü yeni çıkmış olmayan sürüm
            for (String want : new String[]{"1.21.11", "1.21.8", "1.21.4", "1.21.1", "1.20.4", "1.20.1"}) {
                for (int i = 0; i < arr.length(); i++) if (want.equals(arr.getString(i))) return want;
            }
            return v.optString("default", DEFAULT_MC);
        } catch (Throwable t) { return DEFAULT_MC; }
    }

    // ================================================================== diğer

    private JSONObject diagnose() throws Exception {
        JSONArray res = new JSONArray();
        boolean all = true;
        for (String h : new String[]{"piston-meta.mojang.com", "api.modrinth.com", "meta.fabricmc.net", "login.microsoftonline.com", "libraries.minecraft.net"}) {
            long t0 = System.currentTimeMillis();
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://" + h + "/").openConnection();
                c.setConnectTimeout(6000);
                c.setReadTimeout(6000);
                c.getResponseCode();
                c.disconnect();
                res.put(new JSONObject().put("host", h).put("ok", true).put("ms", System.currentTimeMillis() - t0));
            } catch (Throwable t) {
                all = false;
                res.put(new JSONObject().put("host", h).put("ok", false).put("error", String.valueOf(t.getMessage())));
            }
        }
        return new JSONObject().put("results", res).put("ok", all);
    }

    private JSONObject openLink(String url) throws Exception {
        if (url.length() > 2000 || !url.startsWith("https://")) throw new ApiError("Bu adres açılamaz.");
        final Uri u = Uri.parse(url);
        if (u.getUserInfo() != null) throw new ApiError("Bu adres açılamaz.");
        onUi(() -> {
            Intent in = new Intent(Intent.ACTION_VIEW, u);
            in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(in);
            return null;
        });
        return ok();
    }

    /** Amethyst'in yerel ekranlarını açar (WebView geçici olarak gizlenir). */
    private JSONObject nativeScreen(String name) throws Exception {
        onUi(() -> {
            switch (name) {
                case "settings": host.openNative(LauncherPreferenceFragment.class, "SETTINGS_FRAGMENT"); break;
                case "profile-types": host.openNative(ProfileTypeSelectFragment.class, ProfileTypeSelectFragment.TAG); break;
                case "installer": Tools.installMod(activity, false); break;
                case "modpack-import": host.pickModpack(); break;
                case "microsoft": host.openNative(MicrosoftLoginFragment.class, MicrosoftLoginFragment.TAG); break;
                default: throw new ApiError(404, "Bilinmeyen ekran.");
            }
            return null;
        });
        return ok();
    }
}
