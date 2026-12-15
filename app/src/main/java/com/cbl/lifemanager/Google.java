package com.cbl.lifemanager;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.text.TextUtils;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Sign in with Google over OAuth 2.0 PKCE + Google Drive appDataFolder REST client.
 * Pure native framework — no Play Services or external client library needed.
 */
public final class Google {

    private static final String AUTH = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN = "https://oauth2.googleapis.com/token";
    private static final String USERINFO = "https://www.googleapis.com/oauth2/v3/userinfo";
    private static final String DRIVE_SCOPE =
            "openid email profile https://www.googleapis.com/auth/drive.appdata https://www.googleapis.com/auth/drive.file";

    private Google() {
    }

    static boolean isConfigured() {
        return !TextUtils.isEmpty(OAuthConfig.CLIENT_ID);
    }

    static String redirect() {
        if (!TextUtils.isEmpty(OAuthConfig.CLIENT_ID) && OAuthConfig.CLIENT_ID.endsWith(".apps.googleusercontent.com")) {
            String prefix = OAuthConfig.CLIENT_ID.substring(0, OAuthConfig.CLIENT_ID.indexOf(".apps.googleusercontent.com"));
            return "com.googleusercontent.apps." + prefix + ":/oauth2redirect";
        }
        return "cblmanager://oauth2redirect";
    }

    /** 64 characters of URL-safe randomness; lives only for the duration of one sign-in. */
    static String newVerifier() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    static String newNonce() {
        return newVerifier();
    }

    static boolean isOnline(Context context) {
        ConnectivityManager manager =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) {
            return false;
        }
        NetworkInfo info = manager.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    static String signInUrl(String verifier, String state, String nonce) {
        return AUTH + "?" + join(
                "client_id", OAuthConfig.CLIENT_ID,
                "redirect_uri", redirect(),
                "response_type", "code",
                "scope", DRIVE_SCOPE,
                "access_type", "offline",
                "prompt", "select_account consent",
                "code_challenge", challenge(verifier),
                "code_challenge_method", "S256",
                "state", state,
                "nonce", nonce);
    }

    /**
     * Trades the one-time code for the account's profile and tokens.
     */
    static Account exchange(Context context, String code, String verifier, String nonce) throws Exception {
        String form = join(
                "code", code,
                "client_id", OAuthConfig.CLIENT_ID,
                "redirect_uri", redirect(),
                "grant_type", "authorization_code",
                "code_verifier", verifier);
        String body = post(TOKEN, form, null);
        JSONObject json = new JSONObject(body);
        String idToken = json.optString("id_token", "");
        String accessToken = json.optString("access_token", "");
        String refreshToken = json.optString("refresh_token", "");
        long expiresIn = json.optLong("expires_in", 3600);
        long tokenExpiry = System.currentTimeMillis() + (expiresIn * 1000L);

        Account account = null;
        if (!TextUtils.isEmpty(idToken)) {
            account = fromIdToken(idToken, nonce);
        }
        if (account == null && !TextUtils.isEmpty(accessToken)) {
            account = fromUserinfo(new JSONObject(get(USERINFO, accessToken)));
        }
        if (account != null) {
            if (TextUtils.isEmpty(refreshToken)) {
                Account existing = Store.loadAccount(context);
                if (existing != null && !TextUtils.isEmpty(existing.refreshToken)) {
                    refreshToken = existing.refreshToken;
                }
            }
            account.refreshToken = refreshToken;
            account.accessToken = accessToken;
            account.tokenExpiry = tokenExpiry;
        }
        return account;
    }

    /**
     * Validates access token and refreshes it via refresh_token if close to expiry.
     */
    static synchronized String getValidAccessToken(Context context) throws Exception {
        Account account = Store.loadAccount(context);
        if (account == null) {
            return null;
        }
        if (!TextUtils.isEmpty(account.accessToken)
                && System.currentTimeMillis() + 60_000L < account.tokenExpiry) {
            return account.accessToken;
        }
        if (TextUtils.isEmpty(account.refreshToken)) {
            return account.accessToken;
        }

        String form = join(
                "client_id", OAuthConfig.CLIENT_ID,
                "grant_type", "refresh_token",
                "refresh_token", account.refreshToken);
        String body = post(TOKEN, form, null);
        JSONObject json = new JSONObject(body);
        String newAccess = json.optString("access_token", "");
        if (!TextUtils.isEmpty(newAccess)) {
            account.accessToken = newAccess;
            long expiresIn = json.optLong("expires_in", 3600);
            account.tokenExpiry = System.currentTimeMillis() + (expiresIn * 1000L);
            Store.saveAccount(context, account);
            return newAccess;
        }
        return account.accessToken;
    }

    private static Account fromIdToken(String idToken, String nonce) {
        try {
            String[] parts = idToken.split("\\.");
            if (parts.length < 2) {
                return null;
            }
            byte[] payload = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            return fromUserinfo(new JSONObject(new String(payload, StandardCharsets.UTF_8)), nonce);
        } catch (Exception e) {
            return null;
        }
    }

    private static Account fromUserinfo(JSONObject json) {
        return fromUserinfo(json, null);
    }

    private static Account fromUserinfo(JSONObject json, String nonce) {
        if (!TextUtils.isEmpty(nonce) && !nonce.equals(json.optString("nonce", ""))) {
            return null;
        }
        String sub = json.optString("sub", "");
        if (TextUtils.isEmpty(sub)) {
            return null;
        }
        return new Account(sub,
                json.optString("email", ""),
                json.optString("name", ""),
                json.optString("picture", ""));
    }

    private static String challenge(String verifier) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return Base64.encodeToString(digest.digest(verifier.getBytes(StandardCharsets.UTF_8)),
                    Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        } catch (Exception e) {
            return verifier;
        }
    }

    private static String join(String... pairs) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (out.length() > 0) {
                out.append('&');
            }
            out.append(urlEncode(pairs[i])).append('=').append(urlEncode(pairs[i + 1]));
        }
        return out.toString();
    }

    private static String urlEncode(String value) {
        try {
            return java.net.URLEncoder.encode(value, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    static String get(String endpoint, String bearer) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        connection.setRequestMethod("GET");
        if (bearer != null) {
            connection.setRequestProperty("Authorization", "Bearer " + bearer);
        }
        try {
            return read(connection.getInputStream());
        } catch (Exception e) {
            InputStream error = connection.getErrorStream();
            if (error != null) {
                throw new Exception(read(error));
            }
            throw e;
        } finally {
            connection.disconnect();
        }
    }

    static String post(String endpoint, String form, String bearer) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        connection.setRequestMethod("POST");
        if (bearer != null) {
            connection.setRequestProperty("Authorization", "Bearer " + bearer);
        }
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        connection.setDoOutput(true);
        OutputStream out = connection.getOutputStream();
        try {
            out.write(form.getBytes(StandardCharsets.UTF_8));
        } finally {
            out.close();
        }
        try {
            return read(connection.getInputStream());
        } catch (Exception e) {
            InputStream error = connection.getErrorStream();
            if (error != null) {
                throw new Exception(read(error));
            }
            throw e;
        } finally {
            connection.disconnect();
        }
    }

    static String postMultipart(String endpoint, String metadataJson, byte[] fileBytes, String bearer) throws Exception {
        String boundary = "cbl_part_" + System.currentTimeMillis();
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(20000);
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Authorization", "Bearer " + bearer);
        connection.setRequestProperty("Content-Type", "multipart/related; boundary=" + boundary);
        connection.setDoOutput(true);

        OutputStream out = connection.getOutputStream();
        try {
            String part1 = "--" + boundary + "\r\n"
                    + "Content-Type: application/json; charset=UTF-8\r\n\r\n"
                    + metadataJson + "\r\n--" + boundary + "\r\n"
                    + "Content-Type: application/json; charset=UTF-8\r\n\r\n";
            out.write(part1.getBytes(StandardCharsets.UTF_8));
            out.write(fileBytes);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        } finally {
            out.close();
        }

        try {
            return read(connection.getInputStream());
        } catch (Exception e) {
            InputStream error = connection.getErrorStream();
            if (error != null) {
                throw new Exception(read(error));
            }
            throw e;
        } finally {
            connection.disconnect();
        }
    }

    static String patchMedia(String endpoint, byte[] fileBytes, String bearer) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(20000);
        connection.setRequestMethod("POST");
        connection.setRequestProperty("X-HTTP-Method-Override", "PATCH");
        connection.setRequestProperty("Authorization", "Bearer " + bearer);
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        connection.setDoOutput(true);

        OutputStream out = connection.getOutputStream();
        try {
            out.write(fileBytes);
            out.flush();
        } finally {
            out.close();
        }

        try {
            return read(connection.getInputStream());
        } catch (Exception e) {
            InputStream error = connection.getErrorStream();
            if (error != null) {
                throw new Exception(read(error));
            }
            throw e;
        } finally {
            connection.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder();
        String line;
        try {
            while ((line = reader.readLine()) != null) {
                out.append(line);
            }
        } finally {
            reader.close();
        }
        return out.toString();
    }
}
