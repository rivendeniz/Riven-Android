package net.kdt.pojavlaunch.riven;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Modrinth API + instance içerik (mod / resource pack / shader) yönetimi. */
final class RivenModrinth {
    static final String MR = "https://api.modrinth.com/v2";
    private static final String UA = "RivenLauncher-Android/2.5.0 (github.com/rivendeniz/Riven-Launcher-)";

    private RivenModrinth() { }

    // ------------------------------------------------------------------ HTTP

    static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept", "application/json");
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = in == null ? "" : readAll(in);
            if (code >= 400) throw new IOException("HTTP " + code + " (" + url + ")");
            return body;
        } finally {
            c.disconnect();
        }
    }

    static JSONObject getObject(String url) throws IOException, JSONException { return new JSONObject(get(url)); }

    static JSONArray getArray(String url) throws IOException, JSONException { return new JSONArray(get(url)); }

    static void download(String url, File dest, String sha512) throws IOException {
        File dir = dest.getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs()) throw new IOException("Klasör oluşturulamadı: " + dir);
        File tmp = new File(dest.getPath() + ".part");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", UA);
        try {
            int code = c.getResponseCode();
            if (code >= 400) throw new IOException("İndirme hatası HTTP " + code);
            MessageDigest md = null;
            if (sha512 != null && !sha512.isEmpty()) {
                try { md = MessageDigest.getInstance("SHA-512"); } catch (Exception ignored) { }
            }
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (md != null) md.update(buf, 0, n);
                }
            }
            if (md != null) {
                String got = hex(md.digest());
                if (!got.equalsIgnoreCase(sha512)) {
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                    throw new IOException("Dosya doğrulaması başarısız (SHA-512).");
                }
            }
            if (dest.exists() && !dest.delete()) throw new IOException("Eski dosya silinemedi: " + dest);
            if (!tmp.renameTo(dest)) throw new IOException("Dosya yerine taşınamadı: " + dest);
        } finally {
            c.disconnect();
            //noinspection ResultOfMethodCallIgnored
            if (tmp.exists()) tmp.delete();
        }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format(Locale.ROOT, "%02x", x));
        return sb.toString();
    }

    static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new String(bo.toByteArray(), StandardCharsets.UTF_8);
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    // ------------------------------------------------------------------ içerik türleri

    /** "mods" | "resourcepacks" | "shaders" -> klasör adı. */
    static String dirName(String ctype) {
        switch (ctype) {
            case "resourcepacks": return "resourcepacks";
            case "shaders": return "shaderpacks";
            default: return "mods";
        }
    }

    /** Modrinth proje türü -> içerik türü. */
    static String ctypeOf(String ptype) {
        switch (ptype) {
            case "resourcepack": return "resourcepacks";
            case "shader": return "shaders";
            default: return "mods";
        }
    }

    static List<String> exts(String ctype) {
        if ("mods".equals(ctype)) return Arrays.asList(".jar");
        if ("resourcepacks".equals(ctype)) return Arrays.asList(".zip");
        return Arrays.asList(".zip");
    }

    static File contentDir(File gameDir, String ctype) { return new File(gameDir, dirName(ctype)); }

    // ------------------------------------------------------------------ indeks (hangi dosya hangi projeden)

    private static File indexFile(File gameDir) { return new File(gameDir, "riven_index.json"); }

    static synchronized JSONObject loadIndex(File gameDir) {
        try {
            File f = indexFile(gameDir);
            if (!f.exists()) return new JSONObject();
            try (FileInputStream in = new FileInputStream(f)) { return new JSONObject(readAll(in)); }
        } catch (Throwable t) { return new JSONObject(); }
    }

    static synchronized void saveIndex(File gameDir, JSONObject idx) {
        try {
            File f = indexFile(gameDir);
            //noinspection ResultOfMethodCallIgnored
            gameDir.mkdirs();
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(idx.toString().getBytes(StandardCharsets.UTF_8)); }
        } catch (Throwable ignored) { }
    }

    // ------------------------------------------------------------------ yerel içerik listesi

    static JSONArray list(File gameDir, String ctype) throws JSONException {
        JSONArray items = new JSONArray();
        File dir = contentDir(gameDir, ctype);
        File[] files = dir.listFiles();
        if (files == null) return items;
        Arrays.sort(files, (a, b) -> a.getName().toLowerCase(Locale.ROOT).compareTo(b.getName().toLowerCase(Locale.ROOT)));
        JSONObject idx = loadIndex(gameDir);
        for (File p : files) {
            if (!p.isFile()) continue;
            String name = p.getName();
            String bn = name.endsWith(".disabled") ? name.substring(0, name.length() - 9) : name;
            boolean ok = false;
            for (String e : exts(ctype)) if (bn.toLowerCase(Locale.ROOT).endsWith(e)) ok = true;
            if (!ok) continue;
            if ("mods".equals(ctype) && bn.toLowerCase(Locale.ROOT).startsWith("riventag")) continue;
            JSONObject meta = idx.optJSONObject(ctype + "/" + bn);
            String title = meta != null && meta.has("title") ? meta.optString("title") : stripExt(bn);
            JSONObject o = new JSONObject();
            o.put("filename", bn);
            o.put("enabled", name.equals(bn));
            o.put("size", p.length());
            o.put("title", title);
            o.put("icon", meta != null && meta.has("icon") ? meta.optString("icon") : JSONObject.NULL);
            o.put("version", meta != null && meta.has("version") ? meta.optString("version") : JSONObject.NULL);
            o.put("project_id", meta != null && meta.has("project_id") ? meta.optString("project_id") : JSONObject.NULL);
            items.put(o);
        }
        return items;
    }

    static int count(File gameDir, String ctype) {
        File[] files = contentDir(gameDir, ctype).listFiles();
        if (files == null) return 0;
        int n = 0;
        for (File p : files) {
            String bn = p.getName().endsWith(".disabled") ? p.getName().substring(0, p.getName().length() - 9) : p.getName();
            if (!p.isFile()) continue;
            if ("mods".equals(ctype) && bn.toLowerCase(Locale.ROOT).startsWith("riventag")) continue;
            for (String e : exts(ctype)) if (bn.toLowerCase(Locale.ROOT).endsWith(e)) { n++; break; }
        }
        return n;
    }

    private static String stripExt(String f) {
        int i = f.lastIndexOf('.');
        return i > 0 ? f.substring(0, i) : f;
    }

    /** Dosya adı güvenli mi (klasör kaçışı yok, uzantı uygun). */
    static String safeName(String name, String ctype) throws RivenApi.ApiError {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) {
            throw new RivenApi.ApiError(400, "Geçersiz dosya adı.");
        }
        boolean ok = false;
        for (String e : exts(ctype)) if (name.toLowerCase(Locale.ROOT).endsWith(e)) ok = true;
        if (!ok) throw new RivenApi.ApiError(400, "Desteklenmeyen dosya türü.");
        return name;
    }

    static boolean toggle(File gameDir, String ctype, String filename) throws RivenApi.ApiError {
        File dir = contentDir(gameDir, ctype);
        File on = new File(dir, filename), off = new File(dir, filename + ".disabled");
        if (on.exists()) {
            if (!on.renameTo(off)) throw new RivenApi.ApiError(500, "Dosya devre dışı bırakılamadı.");
            return false;
        }
        if (off.exists()) {
            if (!off.renameTo(on)) throw new RivenApi.ApiError(500, "Dosya etkinleştirilemedi.");
            return true;
        }
        throw new RivenApi.ApiError(404, "Dosya bulunamadı.");
    }

    static void delete(File gameDir, String ctype, String filename) {
        File dir = contentDir(gameDir, ctype);
        //noinspection ResultOfMethodCallIgnored
        new File(dir, filename).delete();
        //noinspection ResultOfMethodCallIgnored
        new File(dir, filename + ".disabled").delete();
        JSONObject idx = loadIndex(gameDir);
        idx.remove(ctype + "/" + filename);
        saveIndex(gameDir, idx);
    }

    // ------------------------------------------------------------------ arama

    static JSONObject search(String ptype, String query, String loader, String mcVersion, int offset, String sort, String mcFilter)
            throws IOException, JSONException {
        JSONArray facets = new JSONArray();
        facets.put(new JSONArray().put("project_type:" + ptype));
        if ("modpack".equals(ptype)) {
            if (mcFilter != null && !mcFilter.isEmpty()) facets.put(new JSONArray().put("versions:" + mcFilter));
        } else if (mcVersion != null && !mcVersion.isEmpty()) {
            facets.put(new JSONArray().put("versions:" + mcVersion));
            if ("mod".equals(ptype)) facets.put(new JSONArray().put("categories:" + (loader == null ? "fabric" : loader)));
        }
        if (!Arrays.asList("relevance", "downloads", "updated", "newest").contains(sort)) sort = "relevance";
        if ("relevance".equals(sort) && (query == null || query.isEmpty())) sort = "downloads";
        String url = MR + "/search?query=" + enc(query == null ? "" : query) + "&facets=" + enc(facets.toString())
                + "&limit=20&offset=" + offset + "&index=" + sort;
        JSONObject d = getObject(url);
        JSONArray hits = new JSONArray();
        JSONArray src = d.optJSONArray("hits");
        if (src == null) src = new JSONArray();
        for (int i = 0; i < src.length(); i++) {
            JSONObject h = src.getJSONObject(i);
            String slug = h.optString("slug", "");
            JSONObject o = new JSONObject();
            o.put("project_id", h.optString("project_id"));
            o.put("title", h.optString("title"));
            o.put("author", h.optString("author"));
            o.put("description", h.optString("description"));
            o.put("icon", h.optString("icon_url", "").startsWith("https://cdn.modrinth.com/") ? h.optString("icon_url") : JSONObject.NULL);
            o.put("downloads", h.optLong("downloads", 0));
            o.put("installed", false);
            o.put("url", slug.matches("^[\\w\\-]{1,80}$") ? "https://modrinth.com/" + ptype + "/" + slug : JSONObject.NULL);
            JSONArray cats = new JSONArray();
            JSONArray dc = h.optJSONArray("display_categories");
            if (dc != null) for (int k = 0; k < Math.min(3, dc.length()); k++) cats.put(dc.optString(k));
            o.put("categories", cats);
            hits.put(o);
        }
        JSONObject res = new JSONObject();
        res.put("hits", hits);
        res.put("total", Math.max(0, d.optLong("total_hits", 0)));
        res.put("offset", offset);
        return res;
    }

    /** Aramadaki "kurulu" işaretlerini yerel indekse göre doldurur. */
    static void markInstalled(JSONObject searchResult, File gameDir, String ctype) throws JSONException {
        JSONObject idx = loadIndex(gameDir);
        Set<String> ids = new HashSet<>();
        Iterator<String> it = idx.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (!k.startsWith(ctype + "/")) continue;
            JSONObject m = idx.optJSONObject(k);
            if (m != null && m.has("project_id")) ids.add(m.optString("project_id"));
        }
        JSONArray hits = searchResult.getJSONArray("hits");
        for (int i = 0; i < hits.length(); i++) {
            JSONObject h = hits.getJSONObject(i);
            h.put("installed", ids.contains(h.optString("project_id")));
        }
    }

    // ------------------------------------------------------------------ kurulum

    private static JSONObject pickVersion(String pid, String loader, String mc, String ptype) throws IOException, JSONException {
        String q = "game_versions=" + enc(new JSONArray().put(mc).toString());
        if ("mod".equals(ptype)) q += "&loaders=" + enc(new JSONArray().put(loader == null ? "fabric" : loader).toString());
        JSONArray vs = getArray(MR + "/project/" + enc(pid) + "/version?" + q);
        if (vs.length() == 0) throw new IOException("Bu Minecraft sürümü için uyumlu dosya yok.");
        for (int i = 0; i < vs.length(); i++) {
            JSONObject v = vs.getJSONObject(i);
            if ("release".equals(v.optString("version_type"))) return v;
        }
        return vs.getJSONObject(0);
    }

    /** Projeyi (ve zorunlu bağımlılıklarını) kurar. */
    static JSONObject install(File gameDir, String loader, String mc, String ptype, String pid, String versionId, Set<String> seen)
            throws IOException, JSONException {
        if (seen == null) seen = new HashSet<>();
        JSONObject out = new JSONObject();
        if (!seen.add(pid)) {
            out.put("installed", new JSONArray());
            out.put("skipped", true);
            out.put("manual", new JSONArray());
            return out;
        }
        String ctype = ctypeOf(ptype);
        JSONObject ver = versionId != null ? getObject(MR + "/version/" + enc(versionId)) : pickVersion(pid, loader, mc, ptype);
        JSONArray files = ver.getJSONArray("files");
        if (files.length() == 0) throw new IOException("Sürümde dosya yok.");
        JSONObject file = files.getJSONObject(0);
        for (int i = 0; i < files.length(); i++) if (files.getJSONObject(i).optBoolean("primary")) { file = files.getJSONObject(i); break; }
        String fname = file.getString("filename");
        String url = file.getString("url");
        if (!url.startsWith("https://cdn.modrinth.com/")) throw new IOException("Beklenmeyen indirme adresi.");
        boolean extOk = false;
        for (String e : exts(ctype)) if (fname.toLowerCase(Locale.ROOT).endsWith(e)) extOk = true;
        if (!extOk) throw new IOException("Desteklenmeyen dosya türü: " + fname);
        fname = new File(fname).getName().replaceAll("[^\\w\\-. +()\\[\\]]", "_");
        File dir = contentDir(gameDir, ctype);
        File dest = new File(dir, fname);

        JSONObject idx = loadIndex(gameDir);
        String prevKey = null;
        JSONObject prevMeta = null;
        Iterator<String> it = idx.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONObject m = idx.optJSONObject(k);
            if (k.startsWith(ctype + "/") && m != null && pid.equals(m.optString("project_id"))) { prevKey = k; prevMeta = m; break; }
        }
        if (prevMeta != null && versionId == null && ver.optString("id").equals(prevMeta.optString("version_id"))
                && (dest.exists() || new File(dest.getPath() + ".disabled").exists())) {
            out.put("installed", new JSONArray());
            out.put("skipped", true);
            out.put("manual", new JSONArray());
            return out;
        }
        String sha = file.optJSONObject("hashes") != null ? file.getJSONObject("hashes").optString("sha512", null) : null;
        download(url, dest, sha);
        if (prevKey != null) {
            String old = prevKey.substring(ctype.length() + 1);
            if (!old.equals(fname)) {
                //noinspection ResultOfMethodCallIgnored
                new File(dir, old).delete();
                //noinspection ResultOfMethodCallIgnored
                new File(dir, old + ".disabled").delete();
            }
        }
        String title = fname;
        String icon = null;
        try {
            JSONObject pr = getObject(MR + "/project/" + enc(pid));
            title = pr.optString("title", fname);
            String iu = pr.optString("icon_url", "");
            if (iu.startsWith("https://cdn.modrinth.com/")) icon = iu;
        } catch (Exception ignored) { }
        idx = loadIndex(gameDir);
        if (prevKey != null) idx.remove(prevKey);
        JSONObject meta = new JSONObject();
        meta.put("project_id", pid);
        meta.put("title", title);
        if (icon != null) meta.put("icon", icon);
        meta.put("version", ver.optString("version_number"));
        meta.put("version_id", ver.optString("id"));
        idx.put(ctype + "/" + fname, meta);
        saveIndex(gameDir, idx);

        JSONArray done = new JSONArray().put(title);
        JSONArray deps = ver.optJSONArray("dependencies");
        if (deps != null) {
            for (int i = 0; i < deps.length(); i++) {
                JSONObject dep = deps.getJSONObject(i);
                if (!"required".equals(dep.optString("dependency_type")) || dep.isNull("project_id")) continue;
                try {
                    JSONObject r = install(gameDir, loader, mc, ptype, dep.getString("project_id"), null, seen);
                    JSONArray di = r.optJSONArray("installed");
                    if (di != null) for (int k = 0; k < di.length(); k++) done.put(di.getString(k));
                } catch (Exception e) {
                    RivenApi.log("Bağımlılık kurulamadı (" + dep.optString("project_id") + "): " + e.getMessage());
                }
            }
        }
        out.put("installed", done);
        out.put("skipped", false);
        out.put("manual", new JSONArray());
        return out;
    }

    // ------------------------------------------------------------------ proje bilgisi

    static JSONObject projectInfo(String pid, String ptype, File gameDir, String loader, String mc) throws IOException, JSONException {
        JSONObject p = getObject(MR + "/project/" + enc(pid));
        String type = p.optString("project_type", ptype);
        JSONObject o = new JSONObject();
        o.put("type", type);
        o.put("title", p.optString("title"));
        o.put("summary", p.optString("description"));
        o.put("body", p.optString("body"));
        o.put("body_format", "markdown");
        o.put("icon", p.optString("icon_url", "").startsWith("https://cdn.modrinth.com/") ? p.optString("icon_url") : JSONObject.NULL);
        o.put("downloads", p.optLong("downloads", 0));
        o.put("followers", p.optLong("followers", 0));
        String slug = p.optString("slug", "");
        o.put("url", slug.matches("^[\\w\\-]{1,80}$") ? "https://modrinth.com/" + type + "/" + slug : JSONObject.NULL);
        JSONArray cats = new JSONArray();
        JSONArray pc = p.optJSONArray("categories");
        if (pc != null) for (int i = 0; i < Math.min(6, pc.length()); i++) cats.put(pc.optString(i));
        o.put("categories", cats);
        o.put("author", "");
        JSONArray gal = new JSONArray();
        JSONArray pg = p.optJSONArray("gallery");
        if (pg != null) {
            for (int i = 0; i < pg.length(); i++) {
                String u = pg.getJSONObject(i).optString("url", "");
                if (u.startsWith("https://cdn.modrinth.com/")) gal.put(u);
            }
        }
        o.put("gallery", gal);

        JSONArray versions = new JSONArray();
        String q = "";
        if (mc != null && !mc.isEmpty() && !"modpack".equals(type)) {
            q = "?game_versions=" + enc(new JSONArray().put(mc).toString());
            if ("mod".equals(type)) q += "&loaders=" + enc(new JSONArray().put(loader == null ? "fabric" : loader).toString());
        }
        try {
            JSONArray vs = getArray(MR + "/project/" + enc(pid) + "/version" + q);
            for (int i = 0; i < Math.min(30, vs.length()); i++) {
                JSONObject v = vs.getJSONObject(i);
                JSONArray files = v.optJSONArray("files");
                String fn = "";
                if (files != null && files.length() > 0) fn = files.getJSONObject(0).optString("filename");
                JSONArray gv = v.optJSONArray("game_versions");
                JSONObject vo = new JSONObject();
                vo.put("id", v.optString("id"));
                vo.put("name", v.optString("name"));
                vo.put("number", v.optString("version_number"));
                vo.put("type", v.optString("version_type", "release"));
                vo.put("mc", gv != null && gv.length() > 0 ? gv.optString(gv.length() - 1) : "");
                vo.put("filename", fn);
                vo.put("date", v.optString("date_published"));
                vo.put("restricted", false);
                versions.put(vo);
            }
        } catch (Exception e) { RivenApi.log("Sürüm listesi alınamadı: " + e.getMessage()); }
        o.put("versions", versions);

        Object installed = JSONObject.NULL;
        if (gameDir != null) {
            String ctype = ctypeOf(type);
            JSONObject idx = loadIndex(gameDir);
            Iterator<String> it = idx.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject m = idx.optJSONObject(k);
                if (k.startsWith(ctype + "/") && m != null && pid.equals(m.optString("project_id"))) {
                    String fn = k.substring(ctype.length() + 1);
                    JSONObject cur = new JSONObject();
                    cur.put("filename", fn);
                    cur.put("version_id", m.optString("version_id"));
                    cur.put("version", m.optString("version"));
                    cur.put("enabled", new File(contentDir(gameDir, ctype), fn).exists());
                    installed = cur;
                    break;
                }
            }
        }
        o.put("installed", installed);
        return o;
    }

    /** Modpack için .mrpack indirme adresi + dosya adı. */
    static String[] modpackFile(String pid, String mc) throws IOException, JSONException {
        String q = "";
        if (mc != null && !mc.isEmpty()) q = "?game_versions=" + enc(new JSONArray().put(mc).toString());
        JSONArray vs = getArray(MR + "/project/" + enc(pid) + "/version" + q);
        if (vs.length() == 0) throw new IOException("Bu paket için uygun sürüm bulunamadı.");
        JSONObject v = vs.getJSONObject(0);
        for (int i = 0; i < vs.length(); i++) if ("release".equals(vs.getJSONObject(i).optString("version_type"))) { v = vs.getJSONObject(i); break; }
        JSONArray files = v.getJSONArray("files");
        JSONObject f = files.getJSONObject(0);
        for (int i = 0; i < files.length(); i++) if (files.getJSONObject(i).optBoolean("primary")) { f = files.getJSONObject(i); break; }
        String url = f.getString("url");
        if (!url.startsWith("https://cdn.modrinth.com/")) throw new IOException("Beklenmeyen indirme adresi.");
        return new String[]{url, f.optString("filename", "pack.mrpack")};
    }

    static List<String> slugsToList(String... s) { return new ArrayList<>(Arrays.asList(s)); }
}
