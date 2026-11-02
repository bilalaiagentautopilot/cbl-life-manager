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
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Sign in with Google over the OAuth 2.0 authorization-code + PKCE flow, using only the
 * framework: the consent page opens in the browser and comes back on the cblmanager:// redirect.
 * PKCE is what lets a native app do this without a client secret — none may ever ship in the APK.
 */
public final class Google {

    private static final String AUTH = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN = "https://oauth2.googleapis.com/token";
    private static final String USERINFO = "https://www.googleapis.com/oauth2/v3/userinfo";

    private Google() {
    }

    static boolean isConfigured() {
        return !TextUtils.isEmpty(OAuthConfig.CLIENT_ID);
    }

    static String redirect() {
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
                "scope", "openid email profile",
                "code_challenge", challenge(verifier),
                "code_challenge_method", "S256",
                "state", state,
                "nonce", nonce,
                "prompt", "select_account");
    }

    /**
     * Trades the one-time code for the account's profile. Returns null when Google refuses,
     * which the caller turns into a message — never a partial account.
     */
    static Account exchange(String code, String verifier, String nonce) throws Exception {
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

        if (!TextUtils.isEmpty(idToken)) {
            Account account = fromIdToken(idToken, nonce);
            if (account != null) {
                return account;
            }
        }
        if (TextUtils.isEmpty(accessToken)) {
            return null;
        }
        return fromUserinfo(new JSONObject(post(USERINFO, null, accessToken)));
    }

    private static Account fromIdToken(String idToken, String nonce) {
        try {
            String[] parts = idToken.split("\\.");
            if (parts.length < 2) {
                return null;
            }
            byte[] payload = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            return fromUserinfo(new JSONObject(new String(payload, "UTF-8")), nonce);
        } catch (Exception e) {
            return null;
        }
    }

    private static Account fromUserinfo(JSONObject json) {
        return fromUserinfo(json, null);
    }

    /**
     * The nonce ties the token back to the request this app started. A mismatch means the
     * assertion came from somewhere else, so it is rejected rather than trusted.
     */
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
            return Base64.encodeToString(digest.digest(verifier.getBytes("UTF-8")),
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

    private static String post(String endpoint, String form, String bearer) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        if (bearer != null) {
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Authorization", "Bearer " + bearer);
        } else {
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            connection.setDoOutput(true);
            OutputStream out = connection.getOutputStream();
            try {
                out.write(form.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        }
        try {
            return read(connection.getInputStream());
        } catch (Exception e) {
            InputStream error = connection.getErrorStream();
            if (error == null) {
                throw e;
            }
            throw new Exception(read(error));
        } finally {
            connection.disconnect();
        }
    }

    private static String read(InputStream in) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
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
