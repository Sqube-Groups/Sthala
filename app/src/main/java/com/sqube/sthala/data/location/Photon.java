package com.sqube.sthala.data.location;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.LinkedHashSet;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

/** Optional labels from OpenStreetMap via Photon. Never replace the selected coordinates. */
final class Photon {
    private static String previousQuery;
    private static String previousLabel;
    private static long nextRequest;

    private Photon() {}

    static synchronized String reverse(double lat, double lon) throws IOException {
        if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180)) return null;
        String query = String.format(Locale.US, "lat=%.5f&lon=%.5f", lat, lon);
        if (query.equals(previousQuery)) return previousLabel;
        long wait = nextRequest - android.os.SystemClock.elapsedRealtime();
        if (wait > 1000) return null;
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        nextRequest = android.os.SystemClock.elapsedRealtime() + 1000;
        URL url = new URL("https://photon.komoot.io/reverse?limit=1&lang=en&" + query);
        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(6000);
            connection.setUseCaches(false);
            connection.setRequestProperty("User-Agent", "Sthala Android (hello@sqube.in)");
            int status = connection.getResponseCode();
            if (status == 429 || status == 503) nextRequest = android.os.SystemClock.elapsedRealtime() + 60000;
            if (status != 200) return null;
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int n; (n = input.read(buffer)) != -1; ) {
                    if (data.size() + n > 65536) return null;
                    data.write(buffer, 0, n);
                }
                String label = parse(data.toString("UTF-8"));
                if (label != null) {
                    previousQuery = query;
                    previousLabel = label;
                }
                return label;
            }
        } finally {
            connection.disconnect();
        }
    }

    static String parse(String body) {
        try {
            JSONArray results = new JSONObject(body).getJSONArray("features");
            if (results.length() == 0) return null;
            JSONObject p = results.getJSONObject(0).getJSONObject("properties");
            LinkedHashSet<String> parts = new LinkedHashSet<>();
            String street = value(p, "street");
            if (!street.isEmpty()) parts.add((value(p, "housenumber") + " " + street).trim());
            else if (!"house".equals(value(p, "type"))) parts.add(value(p, "name"));
            for (String key : new String[]{"locality", "district", "city", "county", "state", "postcode", "country"})
                parts.add(value(p, key));
            parts.remove("");
            return parts.isEmpty() ? null : String.join(", ", parts);
        } catch (JSONException ignored) {
            return null;
        }
    }

    private static String value(JSONObject p, String key) {
        return p.isNull(key) ? "" : p.optString(key).trim();
    }
}
