package com.cbl.lifemanager;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public final class OcrHelper {
    public static final String API_KEY = "K8128190590889288957";
    public static final String ENDPOINT = "https://api.ocr.space/parse/image";

    public interface OcrCallback {
        void onSuccess(String extractedText);
        void onError(String errorMessage);
    }

    private OcrHelper() {}

    /**
     * Sends the image bytes to OCR.space API and parses the extracted text.
     */
    public static void extractText(final Bitmap sourceBitmap, final OcrCallback callback) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (sourceBitmap == null) {
                        if (callback != null) callback.onError("Invalid image source.");
                        return;
                    }

                    // Compress bitmap to JPEG (max dimension 1600px to ensure fast upload and high OCR accuracy)
                    Bitmap scaled = scaleBitmap(sourceBitmap, 1600);
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                    byte[] imageBytes = baos.toByteArray();

                    String boundary = "===" + System.currentTimeMillis() + "===";
                    String lineEnd = "\r\n";
                    String twoHyphens = "--";

                    URL url = new URL(ENDPOINT);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setDoInput(true);
                    conn.setDoOutput(true);
                    conn.setUseCaches(false);
                    conn.setRequestMethod("POST");
                    conn.setConnectTimeout(25000);
                    conn.setReadTimeout(35000);
                    conn.setRequestProperty("Connection", "Keep-Alive");
                    conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
                    conn.setRequestProperty("apikey", API_KEY);

                    DataOutputStream dos = new DataOutputStream(conn.getOutputStream());

                    // Parameter 1: apikey
                    addFormField(dos, boundary, "apikey", API_KEY);
                    // Parameter 2: language
                    addFormField(dos, boundary, "language", "eng");
                    // Parameter 3: isOverlayRequired
                    addFormField(dos, boundary, "isOverlayRequired", "false");
                    // Parameter 4: OCREngine (Engine 2 is faster and more accurate for photos and receipts)
                    addFormField(dos, boundary, "OCREngine", "2");

                    // File Data
                    dos.writeBytes(twoHyphens + boundary + lineEnd);
                    dos.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"scan.jpg\"" + lineEnd);
                    dos.writeBytes("Content-Type: image/jpeg" + lineEnd);
                    dos.writeBytes(lineEnd);
                    dos.write(imageBytes);
                    dos.writeBytes(lineEnd);
                    dos.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd);
                    dos.flush();
                    dos.close();

                    int responseCode = conn.getResponseCode();
                    InputStream is = (responseCode >= 200 && responseCode < 300)
                            ? conn.getInputStream() : conn.getErrorStream();

                    BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();
                    conn.disconnect();

                    JSONObject json = new JSONObject(response.toString());
                    if (json.optBoolean("IsErroredOnProcessing", false)) {
                        String err = json.optString("ErrorMessage", "OCR extraction error.");
                        if (callback != null) callback.onError(err);
                        return;
                    }

                    JSONArray parsedResults = json.optJSONArray("ParsedResults");
                    if (parsedResults != null && parsedResults.length() > 0) {
                        JSONObject first = parsedResults.getJSONObject(0);
                        String text = first.optString("ParsedText", "").trim();
                        if (text.isEmpty()) {
                            if (callback != null) callback.onError("No text found in the image. Please try capturing closer with better lighting.");
                        } else {
                            if (callback != null) callback.onSuccess(text);
                        }
                    } else {
                        if (callback != null) callback.onError("No text recognized in image.");
                    }
                } catch (Exception e) {
                    Warn.log("OcrHelper.extractText", e);
                    if (callback != null) callback.onError("Failed to connect to OCR service: " + e.getMessage());
                }
            }
        }).start();
    }

    private static void addFormField(DataOutputStream dos, String boundary, String name, String value) throws Exception {
        String lineEnd = "\r\n";
        String twoHyphens = "--";
        dos.writeBytes(twoHyphens + boundary + lineEnd);
        dos.writeBytes("Content-Disposition: form-data; name=\"" + name + "\"" + lineEnd);
        dos.writeBytes(lineEnd);
        dos.writeBytes(value + lineEnd);
    }

    private static Bitmap scaleBitmap(Bitmap src, int maxDimension) {
        int width = src.getWidth();
        int height = src.getHeight();
        if (width <= maxDimension && height <= maxDimension) return src;
        float ratio = Math.min((float) maxDimension / width, (float) maxDimension / height);
        int newWidth = Math.round(width * ratio);
        int newHeight = Math.round(height * ratio);
        return Bitmap.createScaledBitmap(src, newWidth, newHeight, true);
    }
}
