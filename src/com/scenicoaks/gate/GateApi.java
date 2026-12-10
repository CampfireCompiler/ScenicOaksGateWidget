package com.scenicoaks.gate;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * All network calls to the Gate Sentry backend. Blocking; call from a worker thread.
 *
 * Gate open is a single POST to /solo/v2 with the session token in the body.
 * Login is the passwordless email-code flow (/auth/verify/request + /auth/verify/confirm).
 * Account discovery uses the Parse REST API in the JS-SDK POST style.
 */
public class GateApi {
    static final String BASE   = "https://gatesentry.herokuapp.com";
    static final String PARSE  = BASE + "/parse/";
    static final String APP_ID = "iKSHEDKHIQr4rM2tH2NlNQ6Eh5CAdFLgvztTv6Ci";
    static final String JS_KEY = "nEIo4jcgBKldVGXLtAOm13CETimYiBqsua0bEQkH";

    // ---- raw HTTP ----------------------------------------------------------

    private static String post(String urlStr, String body, String[][] headers) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Accept", "application/json");
            if (headers != null) {
                for (String[] h : headers) c.setRequestProperty(h[0], h[1]);
            }
            byte[] out = body.getBytes(StandardCharsets.UTF_8);
            OutputStream os = c.getOutputStream();
            os.write(out);
            os.close();
            int code = c.getResponseCode();
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            StringBuilder sb = new StringBuilder();
            if (is != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
                r.close();
            }
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    // ---- login (passwordless email OTP) ------------------------------------

    public static void requestCode(String email) throws Exception {
        JSONObject b = new JSONObject();
        b.put("identifier", email.trim().toLowerCase());
        b.put("channel", "email");
        String resp = post(BASE + "/auth/verify/request", b.toString(),
                new String[][]{{"X-Client-Type", "mobile"}});
        JSONObject j = new JSONObject(resp);
        if (!j.optBoolean("success", false)) {
            throw new Exception(j.optString("message", "Could not send code"));
        }
    }

    /** Confirms the code; returns {token, userId} and never leaves them in logs. */
    public static String[] confirmCode(String code) throws Exception {
        JSONObject b = new JSONObject();
        b.put("credential", code.trim());
        String resp = post(BASE + "/auth/verify/confirm", b.toString(),
                new String[][]{{"X-Client-Type", "mobile"}});
        JSONObject j = new JSONObject(resp);
        if (!j.optBoolean("success", false)) {
            throw new Exception(j.optString("message", "Invalid code"));
        }
        String token = j.optString("token", "");
        String userId = j.optString("userId", "");
        if (token.isEmpty()) throw new Exception("Login did not return a session token");
        return new String[]{token, userId};
    }

    // ---- Parse REST (JS-SDK POST style) ------------------------------------

    private static JSONObject parseGet(String path, String token, JSONObject extra) throws Exception {
        JSONObject b = new JSONObject();
        b.put("_ApplicationId", APP_ID);
        b.put("_JavaScriptKey", JS_KEY);
        b.put("_SessionToken", token);
        b.put("_method", "GET");
        if (extra != null) {
            java.util.Iterator<String> it = extra.keys();
            while (it.hasNext()) { String k = it.next(); b.put(k, extra.get(k)); }
        }
        String resp = post(PARSE + path, b.toString(), null);
        return new JSONObject(resp);
    }

    private static JSONObject communityPointer(String communityId) throws Exception {
        JSONObject p = new JSONObject();
        p.put("__type", "Pointer");
        p.put("className", "Communities");
        p.put("objectId", communityId);
        return p;
    }

    /**
     * Fills in hostId, communityId and the gate list for the signed-in user.
     * Returns a gates JSONArray string. Also sets a sensible default gate.
     */
    public static DiscoverResult discover(String token) throws Exception {
        // 1. user -> hostId pointer
        JSONObject me = parseGet("users/me", token, null);
        String hostId = me.getJSONObject("hostId").getString("objectId");

        // 2. host -> community
        JSONObject inc = new JSONObject();
        inc.put("include", "pcommunityId");
        JSONObject host = parseGet("classes/Hosts/" + hostId, token, inc);
        String communityId = host.getJSONObject("pcommunityId").getString("objectId");

        // 3. entrances (gates) for that community
        JSONObject where = new JSONObject();
        where.put("communityId", communityPointer(communityId));
        JSONObject q = new JSONObject();
        q.put("where", where);
        q.put("limit", 50);
        JSONObject ent = parseGet("classes/Entrances", token, q);
        JSONArray results = ent.optJSONArray("results");
        if (results == null) results = new JSONArray();

        JSONArray gates = new JSONArray();
        int defaultId = -1;
        String defaultName = "Gate";
        for (int i = 0; i < results.length(); i++) {
            JSONObject e = results.getJSONObject(i);
            if (!e.has("gateId")) continue;
            int gid = e.getInt("gateId");
            String name = e.optString("name", "Gate " + gid);
            boolean visitor = e.optBoolean("visitorGate", false);
            JSONObject g = new JSONObject();
            g.put("gateId", gid);
            g.put("name", name);
            g.put("visitor", visitor);
            gates.put(g);
            if (defaultId == -1 && !visitor) { defaultId = gid; defaultName = name; }
        }
        if (defaultId == -1 && gates.length() > 0) {
            defaultId = gates.getJSONObject(0).getInt("gateId");
            defaultName = gates.getJSONObject(0).getString("name");
        }

        DiscoverResult d = new DiscoverResult();
        d.hostId = hostId;
        d.communityId = communityId;
        d.gatesJson = gates.toString();
        d.defaultGateId = defaultId;
        d.defaultGateName = defaultName;
        return d;
    }

    public static class DiscoverResult {
        public String hostId, communityId, gatesJson, defaultGateName;
        public int defaultGateId;
    }

    /**
     * Checks an imported key without opening the gate: returns null if the
     * token is a live session for hostId, otherwise a reason to show the user.
     */
    public static String checkKey(String token, String hostId) throws Exception {
        JSONObject me = parseGet("users/me", token, null);
        if (!me.has("objectId")) {
            return "This key has expired. Ask the person who shared it to export a fresh one.";
        }
        JSONObject h = me.optJSONObject("hostId");
        if (h == null || !hostId.equals(h.optString("objectId"))) {
            return "This key doesn't match its household.";
        }
        return null;
    }

    // ---- open a gate -------------------------------------------------------

    /** Returns true if the server reported success. */
    public static boolean openGate(Store s, int gateId) throws Exception {
        JSONObject b = new JSONObject();
        b.put("communityId", s.getCommunityId());
        b.put("hostId", s.getHostId());
        b.put("userId", s.getUserId());
        b.put("sessionToken", s.getToken());
        b.put("gateId", gateId);
        b.put("triggerType", "key");
        String resp = post(BASE + "/solo/v2", b.toString(), null);
        try {
            return new JSONObject(resp).optBoolean("success", false);
        } catch (Exception e) {
            return false;
        }
    }
}
