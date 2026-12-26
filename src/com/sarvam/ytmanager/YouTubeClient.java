package com.sarvam.ytmanager;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class YouTubeClient {
    private static final String YT_API = "https://www.googleapis.com/youtube/v3";
    private static final String YT_UPLOAD = "https://www.googleapis.com/upload/youtube/v3/videos";

    public static class CommentItem {
        public final String parentId;
        public final String author;
        public final String text;
        public String draftReply = "";

        public CommentItem(String parentId, String author, String text) {
            this.parentId = parentId;
            this.author = author;
            this.text = text;
        }
    }

    public static String ensureAccessToken(Prefs prefs) throws Exception {
        String token = prefs.getYtAccessToken();
        if (!token.isEmpty()) {
            return token;
        }
        return refreshAccessToken(prefs);
    }

    public static String refreshAccessToken(Prefs prefs) throws Exception {
        String clientId = prefs.getYtClientId();
        String clientSecret = prefs.getYtClientSecret();
        String refreshToken = prefs.getYtRefreshToken();
        if (clientId.isEmpty() || clientSecret.isEmpty() || refreshToken.isEmpty()) {
            throw new IllegalStateException(
                    "Set your YouTube Access Token (or Client ID + Secret + Refresh Token) in Settings.");
        }

        String form = "client_id=" + enc(clientId)
                + "&client_secret=" + enc(clientSecret)
                + "&refresh_token=" + enc(refreshToken)
                + "&grant_type=refresh_token";

        HttpURLConnection conn = (HttpURLConnection) new URL("https://oauth2.googleapis.com/token").openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(form.getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            String resp = readAll(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
            if (code < 200 || code >= 300) {
                throw new RuntimeException("OAuth refresh HTTP " + code + ": " + resp);
            }
            JSONObject obj = new JSONObject(resp);
            String accessToken = obj.getString("access_token");
            prefs.setYtAccessToken(accessToken);
            return accessToken;
        } finally {
            conn.disconnect();
        }
    }

    public static JSONObject fetchChannelSnapshot(Prefs prefs) throws Exception {
        String chRaw = getWithAutoRefresh(prefs, YT_API + "/channels?part=snippet,statistics,contentDetails&mine=true");
        JSONObject chResp = new JSONObject(chRaw);
        JSONArray items = chResp.optJSONArray("items");
        if (items == null || items.length() == 0) {
            throw new RuntimeException("No YouTube channel found for this account.");
        }

        JSONObject ch = items.getJSONObject(0);
        String channelId = ch.getString("id");
        JSONObject snippet = ch.getJSONObject("snippet");
        JSONObject stats = ch.optJSONObject("statistics");
        if (stats == null) stats = new JSONObject();

        String uploadsId = ch.getJSONObject("contentDetails")
                .getJSONObject("relatedPlaylists")
                .getString("uploads");

        String plRaw = getWithAutoRefresh(prefs,
                YT_API + "/playlistItems?part=contentDetails&maxResults=15&playlistId=" + enc(uploadsId));
        JSONArray plItems = new JSONObject(plRaw).optJSONArray("items");

        JSONArray videos = new JSONArray();
        if (plItems != null && plItems.length() > 0) {
            StringBuilder ids = new StringBuilder();
            for (int i = 0; i < plItems.length(); i++) {
                if (i > 0) ids.append(',');
                ids.append(plItems.getJSONObject(i).getJSONObject("contentDetails").getString("videoId"));
            }
            String vRaw = getWithAutoRefresh(prefs,
                    YT_API + "/videos?part=snippet,statistics,status&id=" + enc(ids.toString()));
            JSONArray vItems = new JSONObject(vRaw).optJSONArray("items");
            if (vItems != null) {
                for (int i = 0; i < vItems.length(); i++) {
                    JSONObject v = vItems.getJSONObject(i);
                    JSONObject vs = v.optJSONObject("statistics");
                    if (vs == null) vs = new JSONObject();
                    long views = parseLong(vs.optString("viewCount", "0"));
                    long likes = parseLong(vs.optString("likeCount", "0"));
                    long comments = parseLong(vs.optString("commentCount", "0"));
                    double eng = views > 0 ? Math.round(((likes + comments) * 10000.0) / views) / 100.0 : 0.0;

                    JSONObject vo = new JSONObject();
                    vo.put("id", v.getString("id"));
                    vo.put("title", v.getJSONObject("snippet").optString("title", ""));
                    vo.put("views", views);
                    vo.put("likes", likes);
                    vo.put("comments", comments);
                    vo.put("engagement_pct", eng);
                    vo.put("privacy", v.optJSONObject("status") != null
                            ? v.getJSONObject("status").optString("privacyStatus", "") : "");
                    videos.put(vo);
                }
            }
        }

        JSONObject snapshot = new JSONObject();
        snapshot.put("channel_id", channelId);
        snapshot.put("title", snippet.optString("title", "My Channel"));
        snapshot.put("subscribers", parseLong(stats.optString("subscriberCount", "0")));
        snapshot.put("total_views", parseLong(stats.optString("viewCount", "0")));
        snapshot.put("video_count", parseLong(stats.optString("videoCount", "0")));
        snapshot.put("videos", videos);
        return snapshot;
    }

    public static List<CommentItem> fetchUnrepliedComments(Prefs prefs) throws Exception {
        String chRaw = getWithAutoRefresh(prefs, YT_API + "/channels?part=id&mine=true");
        JSONArray chItems = new JSONObject(chRaw).optJSONArray("items");
        if (chItems == null || chItems.length() == 0) {
            throw new RuntimeException("No YouTube channel found.");
        }
        String channelId = chItems.getJSONObject(0).getString("id");

        String tRaw = getWithAutoRefresh(prefs,
                YT_API + "/commentThreads?part=snippet,replies&maxResults=25&order=time&allThreadsRelatedToChannelId=" + enc(channelId));
        JSONArray threads = new JSONObject(tRaw).optJSONArray("items");
        List<CommentItem> result = new ArrayList<>();
        if (threads == null) return result;

        for (int i = 0; i < threads.length(); i++) {
            JSONObject th = threads.getJSONObject(i);
            JSONObject top = th.getJSONObject("snippet").getJSONObject("topLevelComment");
            String topId = top.getString("id");
            JSONObject topSn = top.getJSONObject("snippet");
            String authorId = topSn.optJSONObject("authorChannelId") != null
                    ? topSn.getJSONObject("authorChannelId").optString("value", "") : "";
            if (channelId.equals(authorId)) continue;

            boolean alreadyReplied = false;
            JSONObject repliesObj = th.optJSONObject("replies");
            if (repliesObj != null) {
                JSONArray comments = repliesObj.optJSONArray("comments");
                if (comments != null) {
                    for (int j = 0; j < comments.length(); j++) {
                        JSONObject rsn = comments.getJSONObject(j).getJSONObject("snippet");
                        String rAuthId = rsn.optJSONObject("authorChannelId") != null
                                ? rsn.getJSONObject("authorChannelId").optString("value", "") : "";
                        if (channelId.equals(rAuthId)) {
                            alreadyReplied = true;
                            break;
                        }
                    }
                }
            }
            if (alreadyReplied) continue;

            String author = topSn.optString("authorDisplayName", "Viewer");
            String text = topSn.optString("textOriginal", "").trim();
            if (!text.isEmpty()) {
                result.add(new CommentItem(topId, author, text));
            }
        }
        return result;
    }

    public static void postCommentReply(Prefs prefs, String parentId, String replyText) throws Exception {
        JSONObject body = new JSONObject();
        JSONObject snippet = new JSONObject();
        snippet.put("parentId", parentId);
        snippet.put("textOriginal", replyText);
        body.put("snippet", snippet);

        postJsonWithAutoRefresh(prefs, YT_API + "/comments?part=snippet", body.toString());
    }

    public static String uploadVideo(
            Prefs prefs,
            ContentResolver resolver,
            Uri videoUri,
            String title,
            String description,
            String commaTags,
            String privacy
    ) throws Exception {
        String token = ensureAccessToken(prefs);

        JSONArray tagsArr = new JSONArray();
        if (commaTags != null && !commaTags.trim().isEmpty()) {
            for (String t : commaTags.split(",")) {
                String clean = t.trim();
                if (!clean.isEmpty()) tagsArr.put(clean);
            }
        }

        JSONObject snippet = new JSONObject();
        snippet.put("title", title.length() > 100 ? title.substring(0, 100) : title);
        snippet.put("description", description.length() > 5000 ? description.substring(0, 5000) : description);
        snippet.put("tags", tagsArr);
        snippet.put("categoryId", "22");

        JSONObject status = new JSONObject();
        status.put("privacyStatus", (privacy == null || privacy.isEmpty()) ? "private" : privacy);
        status.put("selfDeclaredMadeForKids", false);

        JSONObject metadata = new JSONObject();
        metadata.put("snippet", snippet);
        metadata.put("status", status);

        String mimeType = resolver.getType(videoUri);
        if (mimeType == null || mimeType.isEmpty()) mimeType = "video/mp4";
        long fileSize = queryFileSize(resolver, videoUri);

        // Step 1: Start resumable upload session
        HttpURLConnection initConn = (HttpURLConnection) new URL(
                YT_UPLOAD + "?uploadType=resumable&part=snippet,status").openConnection();
        String uploadUrl;
        try {
            initConn.setRequestMethod("POST");
            initConn.setDoOutput(true);
            initConn.setConnectTimeout(25000);
            initConn.setReadTimeout(60000);
            initConn.setRequestProperty("Authorization", "Bearer " + token);
            initConn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            initConn.setRequestProperty("X-Upload-Content-Type", mimeType);
            if (fileSize > 0) {
                initConn.setRequestProperty("X-Upload-Content-Length", String.valueOf(fileSize));
            }

            byte[] metaBytes = metadata.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = initConn.getOutputStream()) {
                os.write(metaBytes);
            }

            int initCode = initConn.getResponseCode();
            if (initCode < 200 || initCode >= 300) {
                String err = readAll(initConn.getErrorStream());
                throw new RuntimeException("Upload init HTTP " + initCode + ": " + err);
            }
            uploadUrl = initConn.getHeaderField("Location");
            if (uploadUrl == null || uploadUrl.isEmpty()) {
                throw new RuntimeException("YouTube did not return an upload Location header.");
            }
        } finally {
            initConn.disconnect();
        }

        // Step 2: Stream video bytes
        HttpURLConnection putConn = (HttpURLConnection) new URL(uploadUrl).openConnection();
        try {
            putConn.setRequestMethod("PUT");
            putConn.setDoOutput(true);
            putConn.setConnectTimeout(30000);
            putConn.setReadTimeout(300000);
            putConn.setRequestProperty("Content-Type", mimeType);
            if (fileSize > 0) {
                putConn.setFixedLengthStreamingMode(fileSize);
            } else {
                putConn.setChunkedStreamingMode(256 * 1024);
            }

            try (InputStream in = resolver.openInputStream(videoUri);
                 OutputStream out = putConn.getOutputStream()) {
                if (in == null) throw new RuntimeException("Could not open selected video file.");
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                }
            }

            int putCode = putConn.getResponseCode();
            String resp = readAll(putCode >= 200 && putCode < 300 ? putConn.getInputStream() : putConn.getErrorStream());
            if (putCode < 200 || putCode >= 300) {
                throw new RuntimeException("Upload HTTP " + putCode + ": " + resp);
            }
            JSONObject obj = new JSONObject(resp);
            return obj.getString("id");
        } finally {
            putConn.disconnect();
        }
    }

    private static long queryFileSize(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) {
                    return cursor.getLong(idx);
                }
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    private static String getWithAutoRefresh(Prefs prefs, String urlStr) throws Exception {
        String token = ensureAccessToken(prefs);
        try {
            return doRequest("GET", urlStr, token, null);
        } catch (UnauthorizedException e) {
            if (!prefs.getYtRefreshToken().isEmpty()) {
                token = refreshAccessToken(prefs);
                return doRequest("GET", urlStr, token, null);
            }
            throw e;
        }
    }

    private static String postJsonWithAutoRefresh(Prefs prefs, String urlStr, String body) throws Exception {
        String token = ensureAccessToken(prefs);
        try {
            return doRequest("POST", urlStr, token, body);
        } catch (UnauthorizedException e) {
            if (!prefs.getYtRefreshToken().isEmpty()) {
                token = refreshAccessToken(prefs);
                return doRequest("POST", urlStr, token, body);
            }
            throw e;
        }
    }

    private static String doRequest(String method, String urlStr, String token, String jsonBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(45000);
            conn.setRequestProperty("Authorization", "Bearer " + token);
            if (jsonBody != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            String resp = readAll(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
            if (code == 401) {
                throw new UnauthorizedException("YouTube OAuth token expired (HTTP 401). Refresh or update it in Settings.");
            }
            if (code < 200 || code >= 300) {
                throw new RuntimeException("YouTube HTTP " + code + ": " + resp);
            }
            return resp;
        } finally {
            conn.disconnect();
        }
    }

    private static class UnauthorizedException extends Exception {
        UnauthorizedException(String msg) { super(msg); }
    }

    private static long parseLong(String s) {
        try { return Long.parseLong(s); } catch (Exception e) { return 0L; }
    }

    private static String enc(String s) throws Exception {
        return URLEncoder.encode(s, "UTF-8");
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
