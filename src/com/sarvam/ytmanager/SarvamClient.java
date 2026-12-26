package com.sarvam.ytmanager;

import android.content.Context;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class SarvamClient {
    private static final String BASE_URL = "https://api.sarvam.ai";

    public static String chatCompletion(String apiKey, String model, String systemPrompt, String userPrompt) throws Exception {
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("Please set your Sarvam API key in Settings.");
        }
        String chosenModel = (model == null || model.isEmpty()) ? "sarvam-105b" : model;

        JSONArray messages = new JSONArray();
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            JSONObject sys = new JSONObject();
            sys.put("role", "system");
            sys.put("content", systemPrompt);
            messages.put(sys);
        }
        JSONObject user = new JSONObject();
        user.put("role", "user");
        user.put("content", userPrompt);
        messages.put(user);

        JSONObject body = new JSONObject();
        body.put("model", chosenModel);
        body.put("messages", messages);
        body.put("max_tokens", 1200);
        body.put("temperature", 0.7);

        String raw = postJson(BASE_URL + "/v2/chat/completions", apiKey, body.toString());
        JSONObject resp = new JSONObject(raw);
        JSONArray choices = resp.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            throw new RuntimeException("Sarvam API returned no choices: " + raw);
        }
        JSONObject msg = choices.getJSONObject(0).getJSONObject("message");
        return msg.optString("content", "").trim();
    }

    public static File generateSpeech(Context ctx, String apiKey, String text, String langCode, String speaker) throws Exception {
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("Please set your Sarvam API key in Settings.");
        }
        String trimmed = text.trim();
        if (trimmed.length() > 2400) {
            trimmed = trimmed.substring(0, 2400);
        }

        JSONObject body = new JSONObject();
        JSONArray inputs = new JSONArray();
        inputs.put(trimmed);
        body.put("inputs", inputs);
        body.put("target_language_code", (langCode == null || langCode.isEmpty()) ? "hi-IN" : langCode);
        body.put("speaker", (speaker == null || speaker.isEmpty()) ? "shubh" : speaker);
        body.put("model", "bulbul:v4-flash");

        String raw = postJson(BASE_URL + "/text-to-speech", apiKey, body.toString());
        JSONObject resp = new JSONObject(raw);
        JSONArray audios = resp.optJSONArray("audios");
        if (audios == null || audios.length() == 0) {
            throw new RuntimeException("Sarvam TTS returned no audio: " + raw);
        }
        String b64 = audios.getString(0);
        byte[] audioBytes = Base64.decode(b64, Base64.DEFAULT);

        File outDir = new File(ctx.getFilesDir(), "voiceovers");
        if (!outDir.exists()) {
            outDir.mkdirs();
        }
        File outFile = new File(outDir, "sarvam_vo_" + System.currentTimeMillis() + ".wav");
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(audioBytes);
        }
        return outFile;
    }

    public static JSONObject extractJsonObject(String text) throws Exception {
        String cleaned = text.trim();
        int fenceStart = cleaned.indexOf("```");
        if (fenceStart >= 0) {
            int brace = cleaned.indexOf('{', fenceStart);
            int lastBrace = cleaned.lastIndexOf('}');
            if (brace >= 0 && lastBrace > brace) {
                cleaned = cleaned.substring(brace, lastBrace + 1);
            }
        } else {
            int brace = cleaned.indexOf('{');
            int lastBrace = cleaned.lastIndexOf('}');
            if (brace >= 0 && lastBrace > brace) {
                cleaned = cleaned.substring(brace, lastBrace + 1);
            }
        }
        return new JSONObject(cleaned);
    }

    private static String postJson(String urlStr, String apiKey, String jsonBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(25000);
            conn.setReadTimeout(90000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("api-subscription-key", apiKey);

            byte[] payload = jsonBody.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }

            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String response = readAll(is);
            if (code < 200 || code >= 300) {
                throw new RuntimeException("Sarvam HTTP " + code + ": " + response);
            }
            return response;
        } finally {
            conn.disconnect();
        }
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
