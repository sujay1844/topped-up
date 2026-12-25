package home.batteries;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

/** The shared database and family key baked in by build.sh. Statuses are AES-GCM sealed and bound to their phone id. */
final class Config {
    private final String room;
    private final SecretKeySpec key;

    Config(Context c) throws Exception {
        try (InputStream in = c.getAssets().open("config.json")) {
            JSONObject json = new JSONObject(read(in));
            room = json.getString("url") + "/r/" + json.getString("room");
            key = new SecretKeySpec(Base64.decode(json.getString("key"), Base64.DEFAULT), "AES");
        }
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("app", Context.MODE_PRIVATE);
    }

    static String phoneId(Context c) {
        return Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
    }

    void publish(String id, JSONObject status) throws Exception {
        request("PUT", room + "/" + id + ".json", JSONObject.quote(seal(id, status.toString())));
    }

    /** Everyone's sealed statuses, keyed by phone id. */
    JSONObject fetchAll() throws Exception {
        String body = request("GET", room + ".json", null);
        return body.equals("null") ? new JSONObject() : new JSONObject(body);
    }

    JSONObject open(String id, String sealed) throws Exception {
        byte[] bytes = Base64.decode(sealed, Base64.DEFAULT);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, bytes, 0, 12));
        cipher.updateAAD(id.getBytes(StandardCharsets.UTF_8));
        return new JSONObject(new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8));
    }

    private String seal(String id, String text) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        cipher.updateAAD(id.getBytes(StandardCharsets.UTF_8));
        byte[] sealed = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
        byte[] out = ByteBuffer.allocate(12 + sealed.length).put(cipher.getIV()).put(sealed).array();
        return Base64.encodeToString(out, Base64.NO_WRAP);
    }

    private static String request(String method, String url, String body) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(url).openConnection();
        http.setRequestMethod(method);
        http.setConnectTimeout(8000);
        http.setReadTimeout(8000);
        try {
            if (body != null) {
                http.setDoOutput(true);
                http.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            }
            if (http.getResponseCode() != 200) throw new IOException("Database answered " + http.getResponseCode());
            return read(http.getInputStream());
        } finally {
            http.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        return out.toString("UTF-8");
    }
}
