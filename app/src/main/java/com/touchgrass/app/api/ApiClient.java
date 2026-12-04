package com.touchgrass.app.api;

import com.touchgrass.app.model.AuthSession;
import com.touchgrass.app.session.SessionManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Blocking JSON client for the Touch Grass API. Call it from a background thread
 * (see {@code async.Tasks}). It adds the bearer token and transparently refreshes once
 * on 401. It never logs tokens or bodies.
 */
public final class ApiClient implements SessionManager.Refresher {

    public enum Auth {
        /** No Authorization header (login, register, refresh). */
        NONE,
        /** Must be signed in. */
        REQUIRED,
        /** Send the token if signed in (public catalog that adds per-user state). */
        OPTIONAL
    }

    private final String baseUrl;
    private final HttpTransport transport;
    private final SessionManager session;

    public ApiClient(String baseUrl, HttpTransport transport, SessionManager session) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.transport = transport;
        this.session = session;
    }

    public JSONObject get(String path, Auth auth) throws ApiException {
        return send("GET", path, null, auth);
    }

    public JSONObject post(String path, JSONObject body, Auth auth) throws ApiException {
        return send("POST", path, body, auth);
    }

    public JSONObject patch(String path, JSONObject body, Auth auth) throws ApiException {
        return send("PATCH", path, body, auth);
    }

    public JSONObject delete(String path, JSONObject body, Auth auth) throws ApiException {
        return send("DELETE", path, body, auth);
    }

    @Override
    public AuthSession refresh(String refreshToken) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("refreshToken", refreshToken);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        JSONObject res = send("POST", "api/v1/auth/refresh", body, Auth.NONE);
        return JsonMapper.authSession(res);
    }

    private JSONObject send(String method, String path, JSONObject body, Auth auth) throws ApiException {
        String token = null;
        if (auth == Auth.REQUIRED || (auth == Auth.OPTIONAL && session.hasSession())) {
            token = session.accessToken(this);
        }
        HttpTransport.Response res = execute(method, path, body, token);
        if (res.status == 401 && token != null) {
            String fresh = session.refreshAfterRejection(token, this);
            res = execute(method, path, body, fresh);
            if (res.status == 401) {
                session.expire();
            }
        }
        return parse(res);
    }

    /**
     * The JSON body to send, or null for GET/HEAD. Every other method always carries JSON, `{}` when
     * the call has no input: the API's contract for no-input actions (check in, join or leave a
     * challenge, start or stop the timer). A bodyless POST/DELETE is not an option, because
     * Android's HttpURLConnection then labels it `application/x-www-form-urlencoded`, which the
     * API rejects with 415.
     */
    public static String requestBody(String method, JSONObject body) {
        if ("GET".equals(method) || "HEAD".equals(method)) return null;
        return body == null ? "{}" : body.toString();
    }

    private HttpTransport.Response execute(String method, String path, JSONObject body, String token) throws ApiException {
        Map<String, String> headers = new HashMap<>();
        headers.put("Accept", "application/json");
        String json = requestBody(method, body);
        if (json != null) headers.put("Content-Type", "application/json; charset=utf-8");
        if (token != null) headers.put("Authorization", "Bearer " + token);
        try {
            return transport.execute(new HttpTransport.Request(method, baseUrl + path, headers, json));
        } catch (IOException e) {
            throw ApiException.network(e);
        }
    }

    private static JSONObject parse(HttpTransport.Response res) throws ApiException {
        if (res.status >= 200 && res.status < 300) {
            if (res.body == null || res.body.isEmpty()) return new JSONObject();
            try {
                return new JSONObject(res.body);
            } catch (JSONException e) {
                throw new ApiException(res.status, ApiException.INVALID_RESPONSE, "Unexpected response from server.", null, res.requestId);
            }
        }
        throw errorFrom(res);
    }

    static ApiException errorFrom(HttpTransport.Response res) {
        try {
            JSONObject root = new JSONObject(res.body);
            JSONObject error = root.getJSONObject("error");
            Map<String, String> fields = new LinkedHashMap<>();
            JSONArray details = error.optJSONArray("details");
            if (details != null) {
                for (int i = 0; i < details.length(); i++) {
                    JSONObject d = details.getJSONObject(i);
                    String field = d.isNull("field") ? null : d.optString("field", null);
                    if (field != null && !fields.containsKey(field)) fields.put(field, d.optString("message"));
                }
            }
            return new ApiException(res.status, error.getString("code"), error.optString("message"), fields,
                    root.optString("requestId", res.requestId));
        } catch (JSONException | NullPointerException e) {
            return new ApiException(res.status, res.status >= 500 ? "INTERNAL" : ApiException.INVALID_RESPONSE,
                    "Unexpected response from server.", null, res.requestId);
        }
    }

    /** Builds "path?key=value&..." with URL-encoding; null values are skipped. */
    public static String withQuery(String path, Map<String, String> query) {
        StringBuilder sb = new StringBuilder(path);
        char sep = '?';
        for (Map.Entry<String, String> e : query.entrySet()) {
            if (e.getValue() == null) continue;
            sb.append(sep).append(encode(e.getKey())).append('=').append(encode(e.getValue()));
            sep = '&';
        }
        return sb.toString();
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
