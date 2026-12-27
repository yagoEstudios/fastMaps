package com.yago.mapsrapido;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Texto o link de Google Maps -> {lat, lon}, sin cargar nunca la pagina de Maps. */
class Resolver {
    private static final String N = "(-?\\d{1,3}\\.\\d+)";
    private static final String SEP = ",[\\s+]*";
    private static final Pattern LINK = Pattern.compile("https?://\\S+");
    private static final Pattern PLAIN = Pattern.compile(N + SEP + N);
    private static final Pattern PIN = Pattern.compile("!3d" + N + "!4d" + N);
    private static final Pattern PARAM =
            Pattern.compile("(?:[?&](?:q|ll|query|destination)=|/(?:search|place)/)" + N + SEP + N);
    private static final Pattern VIEW = Pattern.compile("@" + N + "," + N);
    private static final Pattern ROUTE_DATA = Pattern.compile("!1d" + N + "!2d" + N); // lon, lat
    private static final Pattern ROUTE_PATH = Pattern.compile("/" + N + SEP + N + "(?=/|\\?|$)");
    private static final Pattern FTID = Pattern.compile("0x[0-9a-f]+:0x[0-9a-f]+");
    private static final Pattern NAME = Pattern.compile("[?&]q=([^&]+)|/place/([^/?]+)");
    // ["0x..:0x..","nombre, direccion",[lat,lon]]
    private static final Pattern EMBED = Pattern.compile(
            "\"0x[0-9a-f]+:0x[0-9a-f]+\",\"(?:[^\"\\\\]|\\\\.)*+\",\\[" + N + "," + N + "\\]");

    static double[] resolve(String text) throws IOException {
        Matcher link = LINK.matcher(text);
        if (!link.find()) return first(PLAIN, text);
        String url = link.group();
        for (int i = 0; i < 6; i++) {
            double[] c = fromUrl(url);
            if (c != null) return c;
            HttpURLConnection con = open(url);
            String next = con.getHeaderField("Location");
            if (next == null) {
                con.disconnect();
                return null;
            }
            body(con); // vaciar el cuerpo permite reusar la conexion
            url = new URL(new URL(url), next).toString();
        }
        return null;
    }

    private static double[] fromUrl(String raw) throws IOException {
        String url;
        try {
            url = URLDecoder.decode(raw, "UTF-8");
        } catch (IllegalArgumentException e) {
            url = raw;
        }
        if (url.contains("/dir/")) { // en una ruta interesa el destino: el ultimo punto
            double[] c = last(ROUTE_DATA, url);
            return c != null ? new double[]{c[1], c[0]} : last(ROUTE_PATH, url);
        }
        double[] c = first(PIN, url);
        if (c == null) c = first(PARAM, url);
        if (c != null) return c;

        // Link de movil: solo trae el ID del lugar. El mapa embebido pesa ~3 KB.
        Matcher id = FTID.matcher(url);
        Matcher name = NAME.matcher(raw);
        if (id.find()) {
            c = first(EMBED, body(open("https://www.google.com/maps/embed?pb=!1m3!3m2!1m1!1s" + id.group())));
        } else if (name.find()) {
            String q = URLDecoder.decode(name.group(1) != null ? name.group(1) : name.group(2), "UTF-8");
            c = first(EMBED, body(open("https://www.google.com/maps/embed?pb=!1m2!2m1!1s" + URLEncoder.encode(q, "UTF-8"))));
        }
        return c != null ? c : first(VIEW, url);
    }

    /** Abre la conexion con Google por adelantado, mientras se expande el link corto. */
    static void warmUp() {
        try {
            body(open("https://www.google.com/generate_204"));
        } catch (IOException ignored) {
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setInstanceFollowRedirects(false);
        con.setConnectTimeout(8000);
        con.setReadTimeout(8000);
        con.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
        // Salta la pagina de consentimiento de cookies.
        con.setRequestProperty("Cookie", "SOCS=CAISHAgBEhJnd3NfMjAyMzA4MTAtMF9SQzIaAmVuIAEaBgiA_LyrBg");
        return con;
    }

    private static String body(HttpURLConnection con) throws IOException {
        InputStream in = con.getResponseCode() >= 400 ? con.getErrorStream() : con.getInputStream();
        if (in == null) return "";
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = s.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }

    private static double[] first(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? pair(m) : null;
    }

    private static double[] last(Pattern p, String s) {
        double[] c = null;
        for (Matcher m = p.matcher(s); m.find(); ) c = pair(m);
        return c;
    }

    private static double[] pair(Matcher m) {
        return new double[]{Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))};
    }
}
