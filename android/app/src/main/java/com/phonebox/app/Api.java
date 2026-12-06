package com.phonebox.app;

import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Talks to the PhoneBox program on the PC. */
final class Api {
    static volatile String base = "http://localhost:8765";
    static volatile String token = "";

    static Object get(String path) throws Exception {
        return call("GET", path, null);
    }

    static Object post(String path, JSONObject body) throws Exception {
        return call("POST", path, body);
    }

    private static Object call(String method, String path, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(2500);
            c.setReadTimeout(6000);
            c.setRequestProperty("X-PhoneBox", "1");
            if (!token.isEmpty()) c.setRequestProperty("X-Token", token);
            if (body != null) {
                byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.setFixedLengthStreamingMode(data.length);
                OutputStream o = c.getOutputStream();
                o.write(data);
                o.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
            }
            if (code >= 400) throw new IOException("HTTP " + code);
            return new JSONTokener(bo.toString("UTF-8")).nextValue();
        } finally {
            c.disconnect();
        }
    }

    static void async(Runnable r) {
        Thread t = new Thread(r);
        t.setDaemon(true);
        t.start();
    }
}
