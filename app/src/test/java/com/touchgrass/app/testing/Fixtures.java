package com.touchgrass.app.testing;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Real API responses captured by backend/test/android-fixtures.test.ts. */
public final class Fixtures {

    private Fixtures() { }

    public static String text(String name) {
        try (InputStream in = Fixtures.class.getClassLoader().getResourceAsStream("api/" + name + ".json")) {
            if (in == null) throw new IllegalStateException("Missing fixture api/" + name + ".json");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static JSONObject json(String name) {
        try {
            return new JSONObject(text(name));
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
