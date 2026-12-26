package home.batteries;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.util.Base64;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Locale;
import java.util.function.Consumer;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

/** The shared database, with a room and key made from the family code. Statuses are AES-GCM sealed and bound to their phone id. */
final class Config {
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no I, O, 0 or 1
    private static final int CODE_LENGTH = 12;
    static final String PING = "ping-";

    private final String room;
    private final SecretKeySpec key;

    Config(Context c) throws Exception {
        this(c, prefs(c).getString("room", ""), prefs(c).getString("key", ""));
    }

    private Config(Context c, String room, String key) throws Exception {
        this.room = url(c) + "/r/" + room;
        this.key = new SecretKeySpec(Base64.decode(key, Base64.DEFAULT), "AES");
    }

    static String url(Context c) throws Exception {
        try (InputStream in = c.getAssets().open("config.json")) {
            return new JSONObject(read(in)).getString("url");
        }
    }

    static boolean paired(Context c) {
        return prefs(c).contains("room");
    }

    static void start(Context c) throws Exception {
        SecureRandom random = new SecureRandom();
        StringBuilder code = new StringBuilder();
        while (code.length() < CODE_LENGTH) code.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
        String[] secret = roomAndKey(code.toString());
        remember(c, code.toString(), secret).putBoolean("viewer", true).commit();
    }

    /** Joins the family with this code if it unlocks at least one phone's status. Returns the problem, or "". */
    static String join(Context c, String typed) throws Exception {
        String code = typed.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (code.length() != CODE_LENGTH) return "The code has " + CODE_LENGTH + " letters and numbers. This one has " + code.length() + ".";
        String[] secret = roomAndKey(code);
        if (!new Config(c, secret[0], secret[1]).opensAny()) return "That code doesn’t match a family. Check it, and make sure the first phone has finished its setup.";
        remember(c, code, secret).commit();
        return "";
    }

    private static SharedPreferences.Editor remember(Context c, String code, String[] secret) {
        return prefs(c).edit().putString("code", code).putString("room", secret[0]).putString("key", secret[1]);
    }

    /** Both come from the code, so the database never sees anything that reveals it. */
    private static String[] roomAndKey(String code) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(code.toCharArray(), "topped-up".getBytes(StandardCharsets.UTF_8), 200_000, 384);
        byte[] secret = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        StringBuilder room = new StringBuilder();
        for (int i = 0; i < 16; i++) room.append(String.format("%02x", secret[i]));
        return new String[] {room.toString(), Base64.encodeToString(Arrays.copyOfRange(secret, 16, 48), Base64.NO_WRAP)};
    }

    private boolean opensAny() throws Exception {
        JSONObject all = fetchAll();
        for (Iterator<String> ids = all.keys(); ids.hasNext(); ) {
            String id = ids.next();
            try {
                open(id, all.getString(id));
                return true;
            } catch (GeneralSecurityException e) {
                // sealed with another code
            }
        }
        return false;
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

    /** Holds a connection open and passes on each check request for this phone until the connection drops. */
    void listen(String id, Consumer<String> onPing) throws Exception {
        HttpURLConnection http = (HttpURLConnection) new URL(room + "/" + PING + id + ".json").openConnection();
        http.setRequestProperty("Accept", "text/event-stream");
        http.setConnectTimeout(8000);
        http.setReadTimeout(90_000); // the database sends a keep-alive every 30 seconds
        try {
            if (http.getResponseCode() != 200) throw new IOException("Database answered " + http.getResponseCode());
            BufferedReader lines = new BufferedReader(new InputStreamReader(http.getInputStream(), StandardCharsets.UTF_8));
            for (String line; (line = lines.readLine()) != null; ) {
                if (!line.startsWith("data: {")) continue;
                Object sealed = new JSONObject(line.substring(6)).opt("data");
                if (!(sealed instanceof String)) continue;
                open(PING + id, (String) sealed); // throws unless a family phone sent it
                onPing.accept((String) sealed);
            }
        } finally {
            http.disconnect();
        }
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
