package net.kdt.pojavlaunch.riven;

import android.content.Context;
import android.content.SharedPreferences;

import net.kdt.pojavlaunch.JMinecraftVersionList;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.modloaders.FabricVersion;
import net.kdt.pojavlaunch.modloaders.FabriclikeUtils;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Riven arayüzündeki "instance" kavramını Amethyst'in launcher_profiles.json profillerine bağlar.
 * Böylece Amethyst motorunun kendi ekranlarıyla (Forge kurucu, profil düzenleyici vb.)
 * oluşturulan profiller de Riven listesinde görünür, Riven'de oluşturulanlar da Amethyst'te.
 */
final class RivenInstances {
    static final String[] ICON_KEYS = {"diamond", "star", "heart", "sword", "shield", "skull", "potion", "chest", "bolt", "compass", "pickaxe", "anvil"};
    private static final String PREFS = "riven_inst";

    private RivenInstances() { }

    static final class Inst {
        String key, id, mc, loader;
        MinecraftProfile prof;
        File gameDir;
        JSONObject meta;
    }

    // ------------------------------------------------------------------ meta (renk, simge, son oynama)

    private static SharedPreferences prefs(Context ctx) { return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static JSONObject meta(Context ctx, String key) {
        try {
            String s = prefs(ctx).getString(key, null);
            if (s != null) return new JSONObject(s);
        } catch (Throwable ignored) { }
        return new JSONObject();
    }

    static void saveMeta(Context ctx, String key, JSONObject m) {
        prefs(ctx).edit().putString(key, m.toString()).apply();
    }

    static String idOf(String key) { return key.replace("-", "").substring(0, Math.min(10, key.replace("-", "").length())); }

    // ------------------------------------------------------------------ listeleme

    static synchronized List<Inst> all(Context ctx) {
        LauncherProfiles.load();
        List<Inst> out = new ArrayList<>();
        Map<String, MinecraftProfile> map = LauncherProfiles.mainProfileJson.profiles;
        for (Map.Entry<String, MinecraftProfile> e : map.entrySet()) {
            MinecraftProfile p = e.getValue();
            if (p == null) continue;
            JSONObject meta = meta(ctx, e.getKey());
            // Amethyst'in ilk açılışta yarattığı boş "Default 1.7.10" profilini Riven listesinde gösterme
            if (!meta.has("color") && "Default".equals(p.name) && "1.7.10".equals(p.lastVersionId) && map.size() > 1) continue;
            if (!meta.has("color") && "Default".equals(p.name) && "1.7.10".equals(p.lastVersionId) && p.gameDir == null) continue;
            Inst i = new Inst();
            i.key = e.getKey();
            i.id = idOf(e.getKey());
            i.prof = p;
            i.meta = meta;
            i.gameDir = Tools.getGameDirPath(p);
            String[] v = parseVersion(p.lastVersionId);
            i.mc = v[0];
            i.loader = v[1];
            out.add(i);
        }
        Collections.sort(out, (a, b) -> Double.compare(b.meta.optDouble("created", 0), a.meta.optDouble("created", 0)));
        return out;
    }

    static Inst find(Context ctx, String id) throws RivenApi.ApiError {
        if (id == null || !id.matches("^[a-f0-9]{1,10}$")) throw new RivenApi.ApiError(400, "Geçersiz instance kimliği.");
        for (Inst i : all(ctx)) if (i.id.equals(id)) return i;
        // gizlenmiş varsayılan profil de bulunabilsin
        LauncherProfiles.load();
        for (Map.Entry<String, MinecraftProfile> e : LauncherProfiles.mainProfileJson.profiles.entrySet()) {
            if (idOf(e.getKey()).equals(id)) {
                Inst i = new Inst();
                i.key = e.getKey();
                i.id = id;
                i.prof = e.getValue();
                i.meta = meta(ctx, e.getKey());
                i.gameDir = Tools.getGameDirPath(i.prof);
                String[] v = parseVersion(i.prof.lastVersionId);
                i.mc = v[0];
                i.loader = v[1];
                return i;
            }
        }
        throw new RivenApi.ApiError(404, "Instance bulunamadı.");
    }

    /** [mcVersion, loader] */
    static String[] parseVersion(String versionId) {
        if (versionId == null) return new String[]{"?", "vanilla"};
        String id = versionId;
        if (MinecraftProfile.LATEST_RELEASE.equals(id) || MinecraftProfile.LATEST_SNAPSHOT.equals(id)) {
            try {
                Object t = ExtraCore.getValue(ExtraConstants.RELEASE_TABLE);
                if (t instanceof JMinecraftVersionList && ((JMinecraftVersionList) t).latest != null) {
                    String key = MinecraftProfile.LATEST_RELEASE.equals(id) ? "release" : "snapshot";
                    String r = ((JMinecraftVersionList) t).latest.get(key);
                    if (r != null) return new String[]{r, "vanilla"};
                }
            } catch (Throwable ignored) { }
            return new String[]{"latest", "vanilla"};
        }
        String lower = id.toLowerCase(Locale.ROOT);
        String loader = "vanilla";
        if (lower.contains("fabric-loader")) loader = "fabric";
        else if (lower.contains("quilt-loader")) loader = "quilt";
        else if (lower.contains("neoforge")) loader = "neoforge";
        else if (lower.contains("forge")) loader = "forge";
        else if (lower.contains("optifine")) loader = "optifine";
        String mc = id;
        try {
            File json = new File(Tools.DIR_HOME_VERSION, id + "/" + id + ".json");
            if (json.exists()) {
                JSONObject o = new JSONObject(Tools.read(json.getAbsolutePath()));
                String inh = o.optString("inheritsFrom", "");
                if (!inh.isEmpty()) mc = inh;
            }
        } catch (Throwable ignored) { }
        if (mc.equals(id) && !"vanilla".equals(loader)) {
            // Sürüm json'u yoksa addan tahmin et: "fabric-loader-0.16.9-1.21.1" veya "1.20.1-forge-47.2.0"
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+\\.\\d+(?:\\.\\d+)?)").matcher(id);
            String last = null;
            while (m.find()) last = m.group(1);
            if (last != null) mc = "fabric".equals(loader) || "quilt".equals(loader) ? last : firstMatch(id, last);
        }
        return new String[]{mc, loader};
    }

    private static String firstMatch(String id, String fallback) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d+\\.\\d+(?:\\.\\d+)?)").matcher(id);
        return m.find() ? m.group(1) : fallback;
    }

    // ------------------------------------------------------------------ JSON çıktısı

    static JSONObject toJson(Context ctx, Inst i) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", i.id);
        o.put("name", i.prof.name == null || i.prof.name.isEmpty() ? i.prof.lastVersionId : i.prof.name);
        o.put("mc_version", i.mc);
        o.put("loader", i.loader);
        o.put("ram", LauncherPreferences.PREF_RAM_ALLOCATION);
        o.put("color", i.meta.optInt("color", Math.abs(i.key.hashCode()) % 8));
        o.put("created", i.meta.optDouble("created", 0));
        o.put("last_played", i.meta.optDouble("last_played", 0));
        String ik = i.meta.optString("icon_key", "");
        if (ik.isEmpty()) ik = ICON_KEYS[Math.abs(i.key.hashCode()) % ICON_KEYS.length];
        o.put("icon_key", ik);
        o.put("custom_icon", false);
        o.put("icon_rev", 0);
        JSONObject c = new JSONObject();
        c.put("mods", RivenModrinth.count(i.gameDir, "mods"));
        c.put("resourcepacks", RivenModrinth.count(i.gameDir, "resourcepacks"));
        c.put("shaders", RivenModrinth.count(i.gameDir, "shaders"));
        int worlds = 0;
        File[] saves = new File(i.gameDir, "saves").listFiles();
        if (saves != null) for (File s : saves) if (new File(s, "level.dat").exists()) worlds++;
        c.put("worlds", worlds);
        c.put("servers", 0);
        o.put("counts", c);
        return o;
    }

    // ------------------------------------------------------------------ oluşturma / güncelleme / silme

    static Inst create(Context ctx, String name, String mc, String loader, int color, String iconKey) throws IOException, JSONException, RivenApi.ApiError {
        if (name == null || name.trim().isEmpty()) name = "Yeni instance";
        name = name.trim();
        if (name.length() > 32) name = name.substring(0, 32);
        if (mc == null || !mc.matches("^[0-9A-Za-z._\\-]{1,32}$")) throw new RivenApi.ApiError(400, "Geçersiz sürüm.");
        if (loader == null) loader = "vanilla";
        String versionId;
        switch (loader) {
            case "fabric":
                versionId = installFabric(mc);
                break;
            case "vanilla":
            case "optifine":
                versionId = mc;
                loader = "vanilla";
                break;
            default:
                throw new RivenApi.ApiError(400, "Bu mod yükleyici Android'de Riven arayüzünden kurulamıyor. "
                        + "Ayarlar > \"Gelişmiş kurulum (Forge / NeoForge / Quilt)\" bölümünü kullan; kurulan profil burada otomatik görünür.");
        }
        LauncherProfiles.load();
        String key = LauncherProfiles.getFreeProfileKey();
        String id = idOf(key);
        MinecraftProfile p = new MinecraftProfile();
        p.name = name;
        p.lastVersionId = versionId;
        p.gameDir = "./riven_instances/" + id;
        LauncherProfiles.mainProfileJson.profiles.put(key, p);
        LauncherProfiles.write();

        File gd = Tools.getGameDirPath(p);
        for (String s : new String[]{"mods", "resourcepacks", "shaderpacks", "saves"}) {
            //noinspection ResultOfMethodCallIgnored
            new File(gd, s).mkdirs();
        }
        JSONObject m = new JSONObject();
        m.put("color", ((color % 8) + 8) % 8);
        m.put("icon_key", iconKey != null && java.util.Arrays.asList(ICON_KEYS).contains(iconKey) ? iconKey : ICON_KEYS[new Random().nextInt(ICON_KEYS.length)]);
        m.put("created", System.currentTimeMillis() / 1000.0);
        m.put("last_played", 0);
        saveMeta(ctx, key, m);
        return find(ctx, id);
    }

    /** Fabric sürüm json'unu indirir ve versions klasörüne yazar; sürüm kimliğini döndürür. */
    static String installFabric(String mc) throws IOException, JSONException, RivenApi.ApiError {
        FabricVersion[] vs = FabriclikeUtils.FABRIC_UTILS.downloadLoaderVersions(mc);
        if (vs == null || vs.length == 0) throw new RivenApi.ApiError(400, mc + " için Fabric sürümü bulunamadı.");
        FabricVersion pick = vs[0];
        for (FabricVersion v : vs) if (v != null && v.stable) { pick = v; break; }
        String url = FabriclikeUtils.FABRIC_UTILS.createJsonDownloadUrl(mc, pick.version);
        String json = RivenModrinth.get(url);
        String versionId = new JSONObject(json).getString("id");
        File dir = new File(Tools.DIR_HOME_VERSION, versionId);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Sürüm klasörü oluşturulamadı.");
        Tools.write(new File(dir, versionId + ".json").getAbsolutePath(), json);
        return versionId;
    }

    static Inst update(Context ctx, String id, JSONObject b) throws RivenApi.ApiError, JSONException {
        Inst i = find(ctx, id);
        if (b.has("name")) {
            String n = b.optString("name", "").trim();
            if (n.isEmpty()) throw new RivenApi.ApiError(400, "Ad boş olamaz.");
            if (n.length() > 32) n = n.substring(0, 32);
            LauncherProfiles.load();
            MinecraftProfile p = LauncherProfiles.mainProfileJson.profiles.get(i.key);
            if (p != null) { p.name = n; LauncherProfiles.write(); }
        }
        JSONObject m = meta(ctx, i.key);
        if (b.has("color")) m.put("color", ((b.optInt("color", 0) % 8) + 8) % 8);
        if (b.has("icon_key") && java.util.Arrays.asList(ICON_KEYS).contains(b.optString("icon_key"))) m.put("icon_key", b.optString("icon_key"));
        saveMeta(ctx, i.key, m);
        return find(ctx, id);
    }

    static void remove(Context ctx, Inst i) {
        LauncherProfiles.load();
        LauncherProfiles.mainProfileJson.profiles.remove(i.key);
        LauncherProfiles.write();
        prefs(ctx).edit().remove(i.key).apply();
        try {
            String cur = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "");
            if (i.key.equals(cur)) LauncherPreferences.DEFAULT_PREF.edit().remove(LauncherPreferences.PREF_KEY_CURRENT_PROFILE).apply();
        } catch (Throwable ignored) { }
        // Yalnızca Riven'in kendi klasörünü sil; ortak .minecraft klasörüne asla dokunma
        if (i.prof.gameDir != null && i.prof.gameDir.startsWith("./riven_instances/")) deleteRecursive(i.gameDir);
    }

    static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) {
            // sembolik bağlantıların içine girme
            try { if (!k.getCanonicalPath().equals(new File(k.getParentFile().getCanonicalFile(), k.getName()).getPath())) { k.delete(); continue; } } catch (IOException ignored) { }
            deleteRecursive(k);
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
