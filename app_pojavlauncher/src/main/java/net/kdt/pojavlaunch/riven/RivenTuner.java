package net.kdt.pojavlaunch.riven;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Display;

import net.kdt.pojavlaunch.Architecture;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.utils.GLInfoUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Riven otomatik FPS ayarlayıcısı.
 *
 * Telefonun RAM, CPU (büyük çekirdek sayısı / frekans), GPU (Adreno / Mali / Xclipse / PowerVR),
 * ekran çözünürlüğü, yenileme hızı, Vulkan desteği ve Android sürümünü okur; bir performans sınıfı
 * (LOW, MID, HIGH, ULTRA) çıkarır ve buna göre şunları ayarlar:
 *   - Java RAM ayırma, çözünürlük oranı, sürekli performans modu, büyük çekirdek ataması
 *   - Çizici (renderer) seçimi
 *   - Oyun içi options.txt değerleri (render mesafesi, parçacık, gölge, FPS sınırı vb.)
 *   - Kurulacak FPS modları listesi (Fabric)
 */
public final class RivenTuner {
    private static final String TAG = "RivenTuner";
    public static final String TIER_LOW = "LOW", TIER_MID = "MID", TIER_HIGH = "HIGH", TIER_ULTRA = "ULTRA";
    private static final String[] TIERS = {TIER_LOW, TIER_MID, TIER_HIGH, TIER_ULTRA};
    private static final String MARKER = "riven_tuned.json";

    private RivenTuner() { }

    /** Cihaz bilgisi. */
    public static final class Device {
        public int ramMb, cores, bigCores, sdk, screenMinPx, screenMaxPx, glesMajor;
        public float refreshHz;
        public double maxGhz;
        public boolean is64, vulkan;
        public String soc = "", gpuVendor = "", gpuName = "", model = "", abi = "";
        public int score;
        public String tier = TIER_MID;
        public int ramScore, cpuScore, gpuScore;
    }

    /** Cihaza ve moda göre üretilen ayar planı. */
    public static final class Plan {
        public String tier;
        public int ramMb, resolutionPct, renderDistance, simulationDistance, maxFps, particles, biomeBlend, mipmaps;
        public boolean sustained, bigCoreAffinity, fastGraphics, entityShadows;
        public float entityDistance;
        public String rendererModern, rendererLegacy;
        public boolean useSodium;
        public List<String> modSlugs = new ArrayList<>();
    }

    // ------------------------------------------------------------------ cihaz analizi

    private static volatile Device sDevice;

    /** Arka plan iş parçacığından çağır (GL bilgisi için EGL bağlamı açar). */
    public static synchronized Device detect(Context ctx) {
        if (sDevice != null) return sDevice;
        Device d = new Device();
        d.model = (Build.MANUFACTURER + " " + Build.MODEL).trim();
        d.sdk = Build.VERSION.SDK_INT;
        d.cores = Math.max(1, Runtime.getRuntime().availableProcessors());
        d.is64 = Architecture.is64BitsDevice();
        d.abi = Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "";
        try { d.ramMb = Tools.getTotalDeviceMemory(ctx); } catch (Throwable t) { d.ramMb = 3072; }
        d.soc = readSoc();
        try { d.vulkan = Tools.checkVulkanSupport(ctx.getPackageManager()); } catch (Throwable t) { d.vulkan = false; }

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        d.screenMinPx = Math.min(dm.widthPixels, dm.heightPixels);
        d.screenMaxPx = Math.max(dm.widthPixels, dm.heightPixels);
        d.refreshHz = readRefreshRate(ctx);

        try {
            GLInfoUtils.GLInfo gl = GLInfoUtils.getGlInfo();
            if (gl != null) {
                d.gpuVendor = String.valueOf(gl.vendor);
                d.gpuName = String.valueOf(gl.renderer);
                d.glesMajor = gl.glesMajorVersion;
            }
        } catch (Throwable t) { Log.w(TAG, "GL bilgisi alınamadı", t); }

        readCpu(d);
        d.ramScore = ramScore(d.ramMb);
        d.cpuScore = cpuScore(d);
        d.gpuScore = gpuScore(d.gpuName, d.gpuVendor);
        d.score = d.ramScore + d.cpuScore + d.gpuScore;
        if (d.sdk < 26) d.score -= 1;           // eski Android: sürücüler zayıf
        if (!d.is64) d.score = Math.min(d.score, 3);
        d.tier = d.score <= 2 ? TIER_LOW : d.score <= 4 ? TIER_MID : d.score <= 6 ? TIER_HIGH : TIER_ULTRA;
        sDevice = d;
        return d;
    }

    private static String readSoc() {
        StringBuilder sb = new StringBuilder();
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                sb.append(Build.SOC_MANUFACTURER).append(' ').append(Build.SOC_MODEL);
            }
        } catch (Throwable ignored) { }
        String hw = Build.HARDWARE == null ? "" : Build.HARDWARE;
        if (sb.length() == 0 || sb.toString().trim().equalsIgnoreCase("unknown unknown")) {
            sb.setLength(0);
            sb.append(hw);
        }
        return sb.toString().trim();
    }

    @SuppressWarnings("deprecation")
    private static float readRefreshRate(Context ctx) {
        try {
            Display disp;
            if (ctx instanceof Activity) disp = ((Activity) ctx).getWindowManager().getDefaultDisplay();
            else disp = ((android.view.WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
            float hz = disp.getRefreshRate();
            if (hz >= 30f && hz <= 360f) return hz;
        } catch (Throwable ignored) { }
        return 60f;
    }

    private static void readCpu(Device d) {
        long max = 0;
        long[] freqs = new long[d.cores];
        for (int i = 0; i < d.cores; i++) {
            try {
                String s = readFirstLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
                if (s != null) { freqs[i] = Long.parseLong(s.trim()); max = Math.max(max, freqs[i]); }
            } catch (Throwable ignored) { }
        }
        d.maxGhz = max / 1_000_000.0;
        int big = 0;
        if (max > 0) for (long f : freqs) if (f >= max * 0.85) big++;
        d.bigCores = big;
    }

    private static String readFirstLine(String path) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(path)))) {
            return r.readLine();
        } catch (Throwable t) { return null; }
    }

    private static int ramScore(int mb) {
        if (mb <= 3200) return 0;
        if (mb <= 4600) return 1;
        if (mb <= 7400) return 2;
        return 3;
    }

    private static int cpuScore(Device d) {
        int s = 0;
        if (d.maxGhz >= 2.9) s = 2;
        else if (d.maxGhz >= 2.2) s = 1;
        if (d.cores < 6 && s > 0) s--;
        return s;
    }

    private static int gpuScore(String renderer, String vendor) {
        if (renderer == null) return 1;
        String r = renderer.toLowerCase(Locale.ROOT);
        Matcher m;
        if (r.contains("adreno")) {
            m = Pattern.compile("(\\d{3})").matcher(r);
            if (m.find()) {
                int n = Integer.parseInt(m.group(1));
                if (n >= 730) return 3;
                if (n >= 650) return 2;
                if (n >= 610) return 1;
                return 0;
            }
            return 1;
        }
        if (r.contains("immortalis")) return 3;
        if (r.contains("mali")) {
            m = Pattern.compile("g(\\d{2,3})").matcher(r);
            if (m.find()) {
                int n = Integer.parseInt(m.group(1));
                if (n >= 710) return 3;
                if (n >= 76 && n < 100) return 2;
                if (n >= 57 && n < 76) return 1;
                if (n >= 610) return 2;
                return 0;
            }
            return 0;   // Mali-T / eski Mali
        }
        if (r.contains("xclipse")) return 3;
        if (r.contains("powervr")) return 0;
        if (r.contains("tegra") || r.contains("nvidia")) return 2;
        return 1;
    }

    // ------------------------------------------------------------------ plan üretimi

    /** perfMode: auto | maxfps | balanced | quality */
    public static Plan plan(Context ctx, Device d, String perfMode, String mcVersion) {
        int shift = 0;
        if ("maxfps".equals(perfMode)) shift = -1;
        else if ("quality".equals(perfMode)) shift = 1;
        int idx = tierIndex(d.tier) + shift;
        idx = Math.max(0, Math.min(3, idx));
        Plan p = new Plan();
        p.tier = TIERS[idx];

        // RAM: telefonun toplam belleğinin güvenli bir oranı (Android'in kendisine yer bırak)
        double ratio = idx == 0 ? 0.30 : idx == 1 ? 0.38 : idx == 2 ? 0.42 : 0.45;
        int cap = idx == 0 ? 1280 : idx == 1 ? 2560 : idx == 2 ? 4096 : 5120;
        int ram = (int) Math.min(d.ramMb * ratio, cap);
        if (!d.is64) ram = Math.min(ram, 696);
        ram = Math.max(296, (ram / 64) * 64);
        p.ramMb = ram;

        // Çözünürlük: ekranın kısa kenarını hedef değere indir
        int[] targetSide = {600, 720, 900, 1080};
        int inc = 5, min = 25;
        try {
            inc = ctx.getResources().getInteger(R.integer.resolution_seekbar_increment);
            min = ctx.getResources().getInteger(R.integer.resolution_seekbar_min);
        } catch (Throwable ignored) { }
        int pct = d.screenMinPx <= targetSide[idx] ? 100 : (int) Math.ceil(100.0 * targetSide[idx] / d.screenMinPx);
        pct = (int) (Math.ceil(pct / (double) inc) * inc);
        p.resolutionPct = Math.max(min, Math.min(100, pct));

        p.sustained = idx >= 1 && d.sdk >= 24;
        p.bigCoreAffinity = d.bigCores >= 1 && d.cores >= 6 && idx >= 1;

        int[] rd = {4, 6, 8, 12};
        int[] sd = {5, 6, 8, 10};
        int[] part = {2, 1, 1, 0};
        int[] blend = {0, 1, 2, 3};
        int[] mip = {0, 2, 3, 4};
        float[] ent = {0.5f, 0.75f, 1.0f, 1.25f};
        p.renderDistance = rd[idx];
        p.simulationDistance = sd[idx];
        p.particles = part[idx];
        p.biomeBlend = blend[idx];
        p.mipmaps = mip[idx];
        p.entityDistance = ent[idx];
        p.fastGraphics = idx <= 1;
        p.entityShadows = idx >= 3;
        // Oyun FPS'i ekranın yenileme hızını geçmesin: gereksiz ısınma = düşen FPS
        p.maxFps = (int) Math.max(30, Math.min(144, Math.round(d.refreshHz)));

        // Çizici seçimi
        List<String> avail;
        try { avail = Tools.getCompatibleRenderers(ctx).rendererIds; } catch (Throwable t) { avail = new ArrayList<>(); }
        boolean hasMg = avail.contains("opengles_mobileglues");
        boolean hasGl4es = avail.contains("opengles2");
        boolean hasKopper = avail.contains("opengles3_desktopgl_zink_kopper") || avail.contains("vulkan_zink");
        // Modern (1.17+) için MobileGlues en hızlı ve en uyumlu; çok eski cihazda yedek olarak gl4es
        String modern = hasMg ? "opengles_mobileglues" : hasGl4es ? "opengles2" : hasKopper ? "opengles3_desktopgl_zink_kopper" : null;
        // Eski sürümler (≤1.16) gl4es ile daha hızlı çalışır
        String legacy = hasGl4es ? "opengles2" : modern;
        if (idx == 0 && hasGl4es) modern = hasMg && cmpVersion(mcVersion, "1.17") >= 0 ? "opengles_mobileglues" : "opengles2";
        p.rendererModern = modern;
        p.rendererLegacy = legacy;

        // Sodium: yalnızca güçlü cihaz + MobileGlues/Zink ile
        p.useSodium = idx >= 2 && (hasMg || hasKopper) && d.glesMajor >= 3;

        // FPS modları (Fabric)
        p.modSlugs.add("fabric-api");
        p.modSlugs.add("lithium");
        p.modSlugs.add("ferrite-core");
        p.modSlugs.add("modernfix");
        p.modSlugs.add("entityculling");
        p.modSlugs.add("moreculling");
        p.modSlugs.add("immediatelyfast");
        p.modSlugs.add("dynamic-fps");
        p.modSlugs.add("krypton");
        if (p.useSodium) { p.modSlugs.add("sodium"); p.modSlugs.add("sodium-extra"); }
        return p;
    }

    private static int tierIndex(String t) {
        for (int i = 0; i < TIERS.length; i++) if (TIERS[i].equals(t)) return i;
        return 1;
    }

    /** Hangi çizici bu sürüm için seçilmeli. */
    public static String rendererFor(Plan p, String mcVersion) {
        boolean legacy = cmpVersion(mcVersion, "1.17") < 0;
        String r = legacy ? p.rendererLegacy : p.rendererModern;
        return r;
    }

    // ------------------------------------------------------------------ uygulama

    /** Genel (global) launcher ayarlarına yazar. Oyun ilk açılışından önce çağrılmalı. */
    public static void applyGlobal(Context ctx, Plan p) {
        SharedPreferences sp = LauncherPreferences.DEFAULT_PREF;
        if (sp == null) return;
        sp.edit()
                .putInt("allocation", p.ramMb)
                .putInt("resolutionRatio", p.resolutionPct)
                .putBoolean("sustainedPerformance", p.sustained)
                .putBoolean("bigCoreAffinity", p.bigCoreAffinity)
                .putBoolean("alternate_surface", true)
                .apply();
        // Bellekteki kopyaları da güncelle (oyun aynı süreçte okur)
        LauncherPreferences.PREF_RAM_ALLOCATION = p.ramMb;
        LauncherPreferences.PREF_SCALE_FACTOR = p.resolutionPct / 100f;
        LauncherPreferences.PREF_SUSTAINED_PERFORMANCE = p.sustained;
        LauncherPreferences.PREF_BIG_CORE_AFFINITY = p.bigCoreAffinity;
        LauncherPreferences.PREF_USE_ALTERNATE_SURFACE = true;
    }

    /**
     * Oyun klasöründeki options.txt dosyasını FPS odaklı değerlerle düzenler.
     * force=false ise aynı sınıf için bir kere uygulanır ve oyuncunun sonraki değişikliklerine dokunulmaz.
     */
    public static boolean applyOptions(File gameDir, Plan p, boolean force) {
        try {
            if (!gameDir.exists() && !gameDir.mkdirs()) return false;
            File marker = new File(gameDir, MARKER);
            if (!force && marker.exists()) {
                try {
                    JSONObject m = new JSONObject(readText(marker));
                    if (p.tier.equals(m.optString("tier")) && p.maxFps == m.optInt("maxFps", -1)) return false;
                } catch (Throwable ignored) { }
            }
            File opt = new File(gameDir, "options.txt");
            LinkedHashMap<String, String> map = new LinkedHashMap<>();
            if (opt.exists()) {
                for (String line : readText(opt).split("\\r?\\n")) {
                    int i = line.indexOf(':');
                    if (i > 0) map.put(line.substring(0, i), line.substring(i + 1));
                }
            }
            map.put("renderDistance", String.valueOf(p.renderDistance));
            map.put("simulationDistance", String.valueOf(p.simulationDistance));
            map.put("maxFps", String.valueOf(p.maxFps));
            map.put("enableVsync", "false");
            map.put("graphicsMode", p.fastGraphics ? "0" : "1");
            map.put("fancyGraphics", p.fastGraphics ? "false" : "true");
            map.put("particles", String.valueOf(p.particles));
            map.put("entityShadows", String.valueOf(p.entityShadows));
            map.put("biomeBlendRadius", String.valueOf(p.biomeBlend));
            map.put("mipmapLevels", String.valueOf(p.mipmaps));
            map.put("entityDistanceScaling", String.format(Locale.US, "%.2f", p.entityDistance));
            map.put("useVbo", "true");
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : map.entrySet()) sb.append(e.getKey()).append(':').append(e.getValue()).append('\n');
            writeText(opt, sb.toString());

            JSONObject m = new JSONObject();
            m.put("tier", p.tier);
            m.put("maxFps", p.maxFps);
            m.put("time", System.currentTimeMillis());
            writeText(marker, m.toString());
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "options.txt ayarlanamadı", t);
            return false;
        }
    }

    // ------------------------------------------------------------------ JSON çıktısı (arayüz için)

    public static JSONObject toJson(Device d, Plan p, String perfMode) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("model", d.model);
        o.put("soc", d.soc);
        o.put("gpu", (d.gpuName + "").trim());
        o.put("ram_mb", d.ramMb);
        o.put("cores", d.cores);
        o.put("big_cores", d.bigCores);
        o.put("max_ghz", Math.round(d.maxGhz * 100) / 100.0);
        o.put("refresh_hz", Math.round(d.refreshHz));
        o.put("screen", d.screenMaxPx + "x" + d.screenMinPx);
        o.put("android", d.sdk);
        o.put("vulkan", d.vulkan);
        o.put("abi", d.abi);
        o.put("score", d.score);
        o.put("device_tier", d.tier);
        o.put("mode", perfMode);
        o.put("tier", p.tier);
        JSONObject s = new JSONObject();
        s.put("ram_mb", p.ramMb);
        s.put("resolution_pct", p.resolutionPct);
        s.put("renderer", p.rendererModern == null ? "" : p.rendererModern);
        s.put("renderer_legacy", p.rendererLegacy == null ? "" : p.rendererLegacy);
        s.put("render_distance", p.renderDistance);
        s.put("simulation_distance", p.simulationDistance);
        s.put("max_fps", p.maxFps);
        s.put("sustained", p.sustained);
        s.put("big_core_affinity", p.bigCoreAffinity);
        s.put("sodium", p.useSodium);
        s.put("mods", new JSONArray(p.modSlugs));
        o.put("settings", s);
        return o;
    }

    // ------------------------------------------------------------------ yardımcılar

    /** "1.20.4" gibi sürümleri sayısal karşılaştırır; sayı olmayan parçalar yok sayılır. */
    public static int cmpVersion(String a, String b) {
        int[] x = parseVer(a), y = parseVer(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int xi = i < x.length ? x[i] : 0, yi = i < y.length ? y[i] : 0;
            if (xi != yi) return xi < yi ? -1 : 1;
        }
        return 0;
    }

    private static int[] parseVer(String v) {
        if (v == null) return new int[]{0};
        Matcher m = Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?").matcher(v.trim());
        if (!m.find()) return new int[]{9999};   // 26w.. / snapshot: yeni kabul et
        int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2));
        int c = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
        return new int[]{a, b, c};
    }

    private static String readText(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writeText(File f, String text) throws IOException {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}
