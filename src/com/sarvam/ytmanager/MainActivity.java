package com.sarvam.ytmanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.NumberFormat;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQ_PICK_VIDEO = 1001;

    private static final int C_BG = Color.parseColor("#0D0F14");
    private static final int C_CARD = Color.parseColor("#161B26");
    private static final int C_INPUT = Color.parseColor("#1F2635");
    private static final int C_BORDER = Color.parseColor("#2A3347");
    private static final int C_ACCENT = Color.parseColor("#FF2D55");
    private static final int C_ACCENT_2 = Color.parseColor("#FF6B35");
    private static final int C_GREEN = Color.parseColor("#22C55E");
    private static final int C_TEXT = Color.parseColor("#F4F6FA");
    private static final int C_MUTED = Color.parseColor("#9BA3B4");

    private static final String[] TTS_LANGS = {
            "hi-IN", "en-IN", "ta-IN", "te-IN", "bn-IN", "mr-IN",
            "gu-IN", "kn-IN", "ml-IN", "pa-IN", "od-IN"
    };
    private static final String[] TTS_VOICES = {"shubh", "ritu", "simran", "ishita"};
    private static final String[] PRIVACIES = {"private", "unlisted", "public"};

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Prefs prefs;
    private MediaPlayer mediaPlayer;
    private File lastVoiceoverFile;
    private Uri selectedVideoUri;
    private JSONObject lastChannelSnapshot;

    private LinearLayout contentContainer;
    private ProgressBar progressBar;
    private TextView statusText;
    private TextView[] tabButtons = new TextView[5];
    private View[] tabPages = new View[5];

    // Channel tab views
    private TextView tvChannelTitle, tvSubCount, tvViewCount, tvVideoCount, tvAnalysis;
    private LinearLayout videosListContainer;

    // Create / Upload tab views
    private EditText etTopic, etTitle, etDesc, etTags, etScript;
    private TextView tvSelectedFile, tvVoStatus;
    private Spinner spUploadPrivacy;
    private Button btnPlayVo;

    // Comments tab views
    private LinearLayout commentsListContainer;
    private List<YouTubeClient.CommentItem> loadedComments;

    // Daily tab views
    private TextView tvDailyPlan;
    private JSONObject lastDailyPlan;

    // Settings tab views
    private EditText etSarvamKey, etSarvamModel, etYtToken, etYtClientId, etYtClientSecret, etYtRefresh, etNiche;
    private Spinner spLang, spVoice, spDefaultPrivacy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(10));
        header.setBackgroundColor(Color.parseColor("#11151E"));

        TextView logo = makeText("▶", 18, C_ACCENT, true);
        logo.setPadding(0, 0, dp(8), 0);
        header.addView(logo);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.addView(makeText("YT Sarvam Manager", 18, C_TEXT, true));
        titleCol.addView(makeText("YouTube + Sarvam AI (105B & Bulbul v4)", 11, C_MUTED, false));
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        progressBar.setVisibility(View.GONE);
        header.addView(progressBar);
        root.addView(header);

        statusText = makeText("", 11, C_MUTED, false);
        statusText.setPadding(dp(16), dp(2), dp(16), dp(6));
        statusText.setBackgroundColor(Color.parseColor("#11151E"));
        statusText.setVisibility(View.GONE);
        root.addView(statusText);

        // Main content area
        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(contentContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        tabPages[0] = buildChannelTab();
        tabPages[1] = buildCreateTab();
        tabPages[2] = buildCommentsTab();
        tabPages[3] = buildDailyTab();
        tabPages[4] = buildSettingsTab();

        for (View p : tabPages) {
            contentContainer.addView(p, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        // Bottom tab bar
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Color.parseColor("#151922"));
        nav.setPadding(dp(4), dp(8), dp(4), dp(10));

        String[] labels = {"Channel", "Create", "Comments", "Daily", "Settings"};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView tv = makeText(labels[i], 12, C_MUTED, true);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(4), dp(8), dp(4), dp(8));
            tv.setOnClickListener(v -> showTab(idx));
            tabButtons[i] = tv;
            nav.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        root.addView(nav);

        setContentView(root);
        showTab(prefs.getSarvamKey().isEmpty() ? 4 : 0);
    }

    private void showTab(int index) {
        for (int i = 0; i < tabPages.length; i++) {
            tabPages[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
            tabButtons[i].setTextColor(i == index ? C_ACCENT : C_MUTED);
        }
    }

    // -----------------------------------------------------------------------
    // Tab 1: Channel Analytics
    // -----------------------------------------------------------------------

    private View buildChannelTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = makePageColumn();

        LinearLayout statsCard = makeCard();
        tvChannelTitle = makeText("No channel loaded", 17, C_TEXT, true);
        statsCard.addView(tvChannelTitle);
        statsCard.addView(spacer(10));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        tvSubCount = makeStatTile(row, "SUBSCRIBERS", "-");
        tvViewCount = makeStatTile(row, "TOTAL VIEWS", "-");
        tvVideoCount = makeStatTile(row, "VIDEOS", "-");
        statsCard.addView(row);
        statsCard.addView(spacer(12));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnRefresh = makeButton("Refresh Stats", C_INPUT, C_TEXT);
        btnRefresh.setOnClickListener(v -> loadChannelStats(false));
        Button btnAnalyze = makeButton("AI Analyze (Sarvam)", C_ACCENT, Color.WHITE);
        btnAnalyze.setOnClickListener(v -> loadChannelStats(true));
        addRowButtons(btnRow, btnRefresh, btnAnalyze);
        statsCard.addView(btnRow);
        col.addView(statsCard);
        col.addView(spacer(12));

        LinearLayout aiCard = makeCard();
        aiCard.addView(makeText("Sarvam AI Growth Analysis", 15, C_TEXT, true));
        aiCard.addView(spacer(6));
        tvAnalysis = makeText("Tap 'AI Analyze (Sarvam)' to get insights based on your channel's top videos.", 13, C_MUTED, false);
        tvAnalysis.setTextIsSelectable(true);
        aiCard.addView(tvAnalysis);
        col.addView(aiCard);
        col.addView(spacer(12));

        LinearLayout vCard = makeCard();
        vCard.addView(makeText("Recent Videos", 15, C_TEXT, true));
        vCard.addView(spacer(6));
        videosListContainer = new LinearLayout(this);
        videosListContainer.setOrientation(LinearLayout.VERTICAL);
        vCard.addView(videosListContainer);
        col.addView(vCard);

        sv.addView(col);
        return sv;
    }

    private void loadChannelStats(boolean runAi) {
        setBusy(true, runAi ? "Fetching channel & asking Sarvam AI..." : "Fetching YouTube channel stats...");
        executor.execute(() -> {
            try {
                JSONObject snap = YouTubeClient.fetchChannelSnapshot(prefs);
                lastChannelSnapshot = snap;
                String aiText = null;
                if (runAi) {
                    aiText = SarvamClient.chatCompletion(
                            prefs.getSarvamKey(),
                            prefs.getSarvamModel(),
                            "You are a concise, practical YouTube growth strategist.",
                            "Analyze this YouTube channel data. Give:\n1) What is working best\n2) Weak spots\n3) 3 strong next video ideas with catchy titles.\n\n" + snap.toString()
                    );
                }
                final String finalAi = aiText;
                runOnUiThread(() -> {
                    renderChannelSnapshot(snap);
                    if (finalAi != null) tvAnalysis.setText(finalAi);
                    setBusy(false, "Channel stats updated.");
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    private void renderChannelSnapshot(JSONObject snap) {
        NumberFormat nf = NumberFormat.getIntegerInstance();
        tvChannelTitle.setText(snap.optString("title", "My Channel"));
        tvSubCount.setText(nf.format(snap.optLong("subscribers", 0)));
        tvViewCount.setText(nf.format(snap.optLong("total_views", 0)));
        tvVideoCount.setText(nf.format(snap.optLong("video_count", 0)));

        videosListContainer.removeAllViews();
        JSONArray videos = snap.optJSONArray("videos");
        if (videos == null || videos.length() == 0) {
            videosListContainer.addView(makeText("No uploaded videos found yet.", 13, C_MUTED, false));
            return;
        }
        for (int i = 0; i < videos.length(); i++) {
            JSONObject v = videos.optJSONObject(i);
            if (v == null) continue;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(0, dp(8), 0, dp(8));
            item.addView(makeText(v.optString("title"), 14, C_TEXT, true));
            String meta = nf.format(v.optLong("views")) + " views  •  "
                    + nf.format(v.optLong("likes")) + " likes  •  "
                    + nf.format(v.optLong("comments")) + " comments  •  "
                    + v.optDouble("engagement_pct", 0.0) + "% eng";
            item.addView(makeText(meta, 11, C_MUTED, false));
            videosListContainer.addView(item);
        }
    }

    // -----------------------------------------------------------------------
    // Tab 2: Create & Upload Video
    // -----------------------------------------------------------------------

    private View buildCreateTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = makePageColumn();

        LinearLayout aiCard = makeCard();
        aiCard.addView(makeText("Sarvam AI Script & SEO Studio", 16, C_TEXT, true));
        aiCard.addView(makeText("Generate title, description, tags, script & Bulbul v4 voiceover.", 11, C_MUTED, false));
        aiCard.addView(spacer(8));

        etTopic = makeInput("Enter video topic (e.g. '5 AI tools for students in Hindi')");
        aiCard.addView(etTopic);
        aiCard.addView(spacer(8));

        Button btnGenSeo = makeButton("Generate Script & SEO (Sarvam)", C_ACCENT, Color.WHITE);
        btnGenSeo.setOnClickListener(v -> generateScriptAndSeo());
        aiCard.addView(btnGenSeo);
        col.addView(aiCard);
        col.addView(spacer(12));

        LinearLayout metaCard = makeCard();
        metaCard.addView(makeText("Video Metadata", 15, C_TEXT, true));
        metaCard.addView(spacer(6));
        etTitle = makeInput("Video Title (max 100 chars)");
        etDesc = makeMultilineInput("Description & hashtags", 3);
        etTags = makeInput("Tags (comma separated)");
        etScript = makeMultilineInput("Voiceover Script (for Sarvam Bulbul v4 TTS)", 4);
        metaCard.addView(etTitle);
        metaCard.addView(spacer(6));
        metaCard.addView(etDesc);
        metaCard.addView(spacer(6));
        metaCard.addView(etTags);
        metaCard.addView(spacer(6));
        metaCard.addView(etScript);
        metaCard.addView(spacer(10));

        tvVoStatus = makeText("Note: Sarvam AI generates scripts & voiceovers (not raw MP4 video). Pick a video file from your phone below to upload.", 11, C_MUTED, false);
        metaCard.addView(tvVoStatus);
        metaCard.addView(spacer(8));

        LinearLayout voRow = new LinearLayout(this);
        voRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnGenVo = makeButton("Generate Voiceover", C_ACCENT_2, Color.WHITE);
        btnGenVo.setOnClickListener(v -> generateVoiceover());
        btnPlayVo = makeButton("Play Audio", C_INPUT, C_TEXT);
        btnPlayVo.setEnabled(false);
        btnPlayVo.setOnClickListener(v -> playVoiceover());
        addRowButtons(voRow, btnGenVo, btnPlayVo);
        metaCard.addView(voRow);
        col.addView(metaCard);
        col.addView(spacer(12));

        LinearLayout upCard = makeCard();
        upCard.addView(makeText("Upload to YouTube", 15, C_TEXT, true));
        upCard.addView(spacer(6));
        tvSelectedFile = makeText("No video selected yet.", 12, C_MUTED, false);
        upCard.addView(tvSelectedFile);
        upCard.addView(spacer(6));

        spUploadPrivacy = makeSpinner(PRIVACIES, indexOf(PRIVACIES, prefs.getPrivacy()));
        upCard.addView(makeText("Privacy:", 12, C_MUTED, false));
        upCard.addView(spUploadPrivacy);
        upCard.addView(spacer(8));

        LinearLayout upRow = new LinearLayout(this);
        upRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnPick = makeButton("Pick Video", C_INPUT, C_TEXT);
        btnPick.setOnClickListener(v -> pickVideoFile());
        Button btnUpload = makeButton("Upload to YouTube", C_GREEN, Color.BLACK);
        btnUpload.setOnClickListener(v -> uploadSelectedVideo());
        addRowButtons(upRow, btnPick, btnUpload);
        upCard.addView(upRow);
        col.addView(upCard);

        sv.addView(col);
        return sv;
    }

    private void generateScriptAndSeo() {
        String topic = etTopic.getText().toString().trim();
        if (topic.isEmpty()) {
            toast("Please enter a video topic first.");
            return;
        }
        String lang = prefs.getTtsLang();
        setBusy(true, "Generating script & SEO with Sarvam 105B...");
        executor.execute(() -> {
            try {
                String prompt = "Create a high-retention YouTube video package for topic: \"" + topic + "\".\n"
                        + "Preferred voiceover language code: " + lang + ".\n"
                        + "Return ONLY valid JSON with keys:\n"
                        + "{\"title\":\"under 90 chars\",\"description\":\"engaging description with 3 hashtags\","
                        + "\"tags\":\"tag1,tag2,tag3,tag4,tag5\",\"script\":\"30-45 second voiceover script\"}";
                String raw = SarvamClient.chatCompletion(
                        prefs.getSarvamKey(), prefs.getSarvamModel(),
                        "You are an expert YouTube content strategist. Output valid JSON only.", prompt);
                JSONObject obj = SarvamClient.extractJsonObject(raw);
                runOnUiThread(() -> {
                    etTitle.setText(obj.optString("title", topic));
                    etDesc.setText(obj.optString("description", ""));
                    etTags.setText(obj.optString("tags", ""));
                    etScript.setText(obj.optString("script", ""));
                    setBusy(false, "Script & SEO generated.");
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    private void generateVoiceover() {
        String script = etScript.getText().toString().trim();
        if (script.isEmpty()) {
            toast("Write or generate a script first.");
            return;
        }
        setBusy(true, "Generating voiceover with Sarvam Bulbul v4...");
        executor.execute(() -> {
            try {
                File f = SarvamClient.generateSpeech(
                        this, prefs.getSarvamKey(), script, prefs.getTtsLang(), prefs.getTtsSpeaker());
                lastVoiceoverFile = f;
                runOnUiThread(() -> {
                    tvVoStatus.setText("Voiceover ready: " + f.getName() + " (" + (f.length() / 1024) + " KB)");
                    btnPlayVo.setEnabled(true);
                    setBusy(false, "Voiceover generated!");
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    private void playVoiceover() {
        if (lastVoiceoverFile == null || !lastVoiceoverFile.exists()) {
            toast("No voiceover generated yet.");
            return;
        }
        try {
            if (mediaPlayer != null) {
                mediaPlayer.release();
                mediaPlayer = null;
            }
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(lastVoiceoverFile.getAbsolutePath());
            mediaPlayer.prepare();
            mediaPlayer.start();
            toast("Playing voiceover...");
        } catch (Exception e) {
            toast("Audio playback error: " + e.getMessage());
        }
    }

    private void pickVideoFile() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Select Video for YouTube"), REQ_PICK_VIDEO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_VIDEO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            selectedVideoUri = data.getData();
            tvSelectedFile.setText("Selected: " + selectedVideoUri.getLastPathSegment());
        }
    }

    private void uploadSelectedVideo() {
        if (selectedVideoUri == null) {
            toast("Tap 'Pick Video' first.");
            return;
        }
        String title = etTitle.getText().toString().trim();
        if (title.isEmpty()) {
            toast("Please enter a video title.");
            return;
        }
        String desc = etDesc.getText().toString().trim();
        String tags = etTags.getText().toString().trim();
        String privacy = (String) spUploadPrivacy.getSelectedItem();

        setBusy(true, "Uploading video to YouTube (" + privacy + ")...");
        executor.execute(() -> {
            try {
                String videoId = YouTubeClient.uploadVideo(
                        prefs, getContentResolver(), selectedVideoUri, title, desc, tags, privacy);
                runOnUiThread(() -> {
                    setBusy(false, "Uploaded! https://youtu.be/" + videoId);
                    toast("Upload complete! ID: " + videoId);
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    // -----------------------------------------------------------------------
    // Tab 3: Auto-Reply Comments
    // -----------------------------------------------------------------------

    private View buildCommentsTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = makePageColumn();

        LinearLayout topCard = makeCard();
        topCard.addView(makeText("Smart Comment Auto-Reply", 16, C_TEXT, true));
        topCard.addView(makeText("Load unreplied comments, generate Sarvam AI replies, edit & post.", 11, C_MUTED, false));
        topCard.addView(spacer(8));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button btnLoad = makeButton("Load Comments", C_INPUT, C_TEXT);
        btnLoad.setOnClickListener(v -> loadComments());
        Button btnDraftAll = makeButton("Draft All (Sarvam)", C_ACCENT, Color.WHITE);
        btnDraftAll.setOnClickListener(v -> draftAllReplies());
        addRowButtons(row, btnLoad, btnDraftAll);
        topCard.addView(row);
        col.addView(topCard);
        col.addView(spacer(10));

        commentsListContainer = new LinearLayout(this);
        commentsListContainer.setOrientation(LinearLayout.VERTICAL);
        commentsListContainer.addView(makeText("Tap 'Load Comments' to fetch unreplied comments.", 13, C_MUTED, false));
        col.addView(commentsListContainer);

        sv.addView(col);
        return sv;
    }

    private void loadComments() {
        setBusy(true, "Loading unreplied comments...");
        executor.execute(() -> {
            try {
                loadedComments = YouTubeClient.fetchUnrepliedComments(prefs);
                runOnUiThread(() -> {
                    renderComments();
                    setBusy(false, "Found " + loadedComments.size() + " unreplied comment(s).");
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    private void draftAllReplies() {
        if (loadedComments == null || loadedComments.isEmpty()) {
            toast("Load comments first.");
            return;
        }
        setBusy(true, "Generating AI replies with Sarvam...");
        executor.execute(() -> {
            try {
                for (YouTubeClient.CommentItem c : loadedComments) {
                    if (c.draftReply != null && !c.draftReply.isEmpty()) continue;
                    String reply = SarvamClient.chatCompletion(
                            prefs.getSarvamKey(),
                            prefs.getSarvamModel(),
                            "You are a friendly YouTube creator. Reply in one short, warm sentence with no hashtags or quotes.",
                            "Viewer (" + c.author + "): " + c.text
                    );
                    c.draftReply = reply;
                }
                runOnUiThread(() -> {
                    renderComments();
                    setBusy(false, "Draft replies ready! Review and tap Post.");
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    private void renderComments() {
        commentsListContainer.removeAllViews();
        if (loadedComments == null || loadedComments.isEmpty()) {
            commentsListContainer.addView(makeText("No unreplied comments found!", 13, C_GREEN, false));
            return;
        }
        for (YouTubeClient.CommentItem c : loadedComments) {
            LinearLayout card = makeCard();
            card.addView(makeText(c.author, 13, C_ACCENT_2, true));
            card.addView(makeText(c.text, 13, C_TEXT, false));
            card.addView(spacer(6));

            EditText etReply = makeMultilineInput("AI reply draft...", 2);
            etReply.setText(c.draftReply);
            card.addView(etReply);
            card.addView(spacer(6));

            Button btnPost = makeButton("Post Reply", C_GREEN, Color.BLACK);
            btnPost.setOnClickListener(v -> {
                String txt = etReply.getText().toString().trim();
                if (txt.isEmpty()) {
                    toast("Write or draft a reply first.");
                    return;
                }
                setBusy(true, "Posting reply to YouTube...");
                executor.execute(() -> {
                    try {
                        YouTubeClient.postCommentReply(prefs, c.parentId, txt);
                        runOnUiThread(() -> {
                            btnPost.setEnabled(false);
                            btnPost.setText("Posted ✓");
                            setBusy(false, "Reply posted!");
                        });
                    } catch (Exception e) {
                        showError(e);
                    }
                });
            });
            card.addView(btnPost);
            commentsListContainer.addView(card);
            commentsListContainer.addView(spacer(8));
        }
    }

    // -----------------------------------------------------------------------
    // Tab 4: Daily Best-Video Plan
    // -----------------------------------------------------------------------

    private View buildDailyTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = makePageColumn();

        LinearLayout card = makeCard();
        card.addView(makeText("Daily Best Video Planner", 16, C_TEXT, true));
        card.addView(makeText("Analyzes your channel (if connected) and uses Sarvam 105B to pick today's highest-performing video idea, SEO tags & script.", 12, C_MUTED, false));
        card.addView(spacer(10));

        Button btnRun = makeButton("Generate Today's Best Plan", C_ACCENT, Color.WHITE);
        btnRun.setOnClickListener(v -> runDailyPlan());
        card.addView(btnRun);
        card.addView(spacer(8));

        Button btnSend = makeButton("Send Plan to Create Tab", C_ACCENT_2, Color.WHITE);
        btnSend.setOnClickListener(v -> {
            if (lastDailyPlan == null) {
                toast("Generate a daily plan first.");
                return;
            }
            etTitle.setText(lastDailyPlan.optString("title", ""));
            etDesc.setText(lastDailyPlan.optString("description", ""));
            etTags.setText(lastDailyPlan.optString("tags", ""));
            etScript.setText(lastDailyPlan.optString("script", ""));
            showTab(1);
            toast("Copied to Create tab!");
        });
        card.addView(btnSend);
        col.addView(card);
        col.addView(spacer(12));

        LinearLayout outCard = makeCard();
        outCard.addView(makeText("Today's Recommendation", 15, C_TEXT, true));
        outCard.addView(spacer(6));
        tvDailyPlan = makeText("No daily plan generated yet.", 13, C_MUTED, false);
        tvDailyPlan.setTextIsSelectable(true);
        outCard.addView(tvDailyPlan);
        col.addView(outCard);

        sv.addView(col);
        return sv;
    }

    private void runDailyPlan() {
        setBusy(true, "Planning today's best video with Sarvam AI...");
        executor.execute(() -> {
            try {
                String context = "Niche: " + prefs.getNiche();
                if (!prefs.getYtAccessToken().isEmpty() || !prefs.getYtRefreshToken().isEmpty()) {
                    try {
                        if (lastChannelSnapshot == null) {
                            lastChannelSnapshot = YouTubeClient.fetchChannelSnapshot(prefs);
                        }
                        context += "\nChannel Data: " + lastChannelSnapshot.toString();
                    } catch (Exception ignored) {
                    }
                }
                String prompt = "Pick ONE high-retention YouTube video idea for today.\n"
                        + "Preferred voiceover language code: " + prefs.getTtsLang() + ".\n"
                        + context + "\n\n"
                        + "Return ONLY valid JSON:\n"
                        + "{\"title\":\"under 90 chars\",\"reason\":\"why it wins today\","
                        + "\"description\":\"description with 3 hashtags\",\"tags\":\"t1,t2,t3,t4,t5\","
                        + "\"script\":\"30-45s voiceover script\"}";
                String raw = SarvamClient.chatCompletion(
                        prefs.getSarvamKey(), prefs.getSarvamModel(),
                        "You are a YouTube growth strategist. Output valid JSON only.", prompt);
                JSONObject obj = SarvamClient.extractJsonObject(raw);
                lastDailyPlan = obj;
                String display = "TITLE: " + obj.optString("title") + "\n\n"
                        + "WHY TODAY: " + obj.optString("reason") + "\n\n"
                        + "TAGS: " + obj.optString("tags") + "\n\n"
                        + "DESCRIPTION:\n" + obj.optString("description") + "\n\n"
                        + "SCRIPT:\n" + obj.optString("script");
                runOnUiThread(() -> {
                    tvDailyPlan.setText(display);
                    tvDailyPlan.setTextColor(C_TEXT);
                    setBusy(false, "Daily plan ready!");
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    // -----------------------------------------------------------------------
    // Tab 5: Settings
    // -----------------------------------------------------------------------

    private View buildSettingsTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = makePageColumn();

        LinearLayout sCard = makeCard();
        sCard.addView(makeText("Sarvam AI Settings", 16, C_TEXT, true));
        sCard.addView(spacer(6));
        etSarvamKey = makePasswordInput("Sarvam API Key (sk_...)");
        etSarvamKey.setText(prefs.getSarvamKey());
        sCard.addView(makeText("API Subscription Key", 11, C_MUTED, false));
        sCard.addView(etSarvamKey);
        sCard.addView(spacer(6));

        etSarvamModel = makeInput("Model (default: sarvam-105b)");
        etSarvamModel.setText(prefs.getSarvamModel());
        sCard.addView(makeText("Chat Model", 11, C_MUTED, false));
        sCard.addView(etSarvamModel);
        sCard.addView(spacer(6));

        spLang = makeSpinner(TTS_LANGS, indexOf(TTS_LANGS, prefs.getTtsLang()));
        sCard.addView(makeText("TTS Language (Bulbul v4 Flash)", 11, C_MUTED, false));
        sCard.addView(spLang);
        sCard.addView(spacer(6));

        spVoice = makeSpinner(TTS_VOICES, indexOf(TTS_VOICES, prefs.getTtsSpeaker()));
        sCard.addView(makeText("TTS Voice Speaker", 11, C_MUTED, false));
        sCard.addView(spVoice);
        col.addView(sCard);
        col.addView(spacer(12));

        LinearLayout yCard = makeCard();
        yCard.addView(makeText("YouTube Data API OAuth", 16, C_TEXT, true));
        yCard.addView(makeText("Paste your OAuth Access Token, OR fill Client ID + Secret + Refresh Token for auto-refresh.", 11, C_MUTED, false));
        yCard.addView(spacer(6));

        etYtToken = makePasswordInput("YouTube Access Token (ya29...)");
        etYtToken.setText(prefs.getYtAccessToken());
        yCard.addView(etYtToken);
        yCard.addView(spacer(6));

        etYtClientId = makeInput("OAuth Client ID (optional)");
        etYtClientId.setText(prefs.getYtClientId());
        yCard.addView(etYtClientId);
        yCard.addView(spacer(6));

        etYtClientSecret = makePasswordInput("OAuth Client Secret (optional)");
        etYtClientSecret.setText(prefs.getYtClientSecret());
        yCard.addView(etYtClientSecret);
        yCard.addView(spacer(6));

        etYtRefresh = makePasswordInput("OAuth Refresh Token (optional)");
        etYtRefresh.setText(prefs.getYtRefreshToken());
        yCard.addView(etYtRefresh);
        yCard.addView(spacer(8));

        spDefaultPrivacy = makeSpinner(PRIVACIES, indexOf(PRIVACIES, prefs.getPrivacy()));
        yCard.addView(makeText("Default Upload Privacy", 11, C_MUTED, false));
        yCard.addView(spDefaultPrivacy);
        yCard.addView(spacer(6));

        etNiche = makeInput("Daily niche (e.g. 'Tech Shorts Hindi' or 'auto')");
        etNiche.setText(prefs.getNiche());
        yCard.addView(makeText("Daily Topic Niche", 11, C_MUTED, false));
        yCard.addView(etNiche);
        col.addView(yCard);
        col.addView(spacer(12));

        Button btnSave = makeButton("Save Settings", C_ACCENT, Color.WHITE);
        btnSave.setOnClickListener(v -> {
            prefs.setSarvamKey(etSarvamKey.getText().toString());
            prefs.setSarvamModel(etSarvamModel.getText().toString());
            prefs.setTtsLang((String) spLang.getSelectedItem());
            prefs.setTtsSpeaker((String) spVoice.getSelectedItem());
            prefs.setYtAccessToken(etYtToken.getText().toString());
            prefs.setYtClientId(etYtClientId.getText().toString());
            prefs.setYtClientSecret(etYtClientSecret.getText().toString());
            prefs.setYtRefreshToken(etYtRefresh.getText().toString());
            prefs.setPrivacy((String) spDefaultPrivacy.getSelectedItem());
            prefs.setNiche(etNiche.getText().toString());
            toast("Settings saved!");
        });
        col.addView(btnSave);

        sv.addView(col);
        return sv;
    }

    // -----------------------------------------------------------------------
    // UI Helpers
    // -----------------------------------------------------------------------

    private void setBusy(boolean busy, String message) {
        progressBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (message != null && !message.isEmpty()) {
            statusText.setText(message);
            statusText.setVisibility(View.VISIBLE);
        }
    }

    private void showError(Exception e) {
        String msg = e.getMessage() != null ? e.getMessage() : e.toString();
        runOnUiThread(() -> {
            setBusy(false, "Error: " + msg);
            toast(msg);
        });
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private LinearLayout makePageColumn() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(12), dp(14), dp(24));
        return col;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_CARD);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), C_BORDER);
        card.setBackground(bg);
        return card;
    }

    private TextView makeStatTile(LinearLayout parent, String label, String value) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(6), dp(10), dp(6), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_INPUT);
        bg.setCornerRadius(dp(10));
        tile.setBackground(bg);

        TextView tvVal = makeText(value, 16, C_TEXT, true);
        TextView tvLbl = makeText(label, 9, C_MUTED, true);
        tile.addView(tvVal);
        tile.addView(tvLbl);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(tile, lp);
        return tvVal;
    }

    private TextView makeText(String text, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private EditText makeInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(C_MUTED);
        et.setTextColor(C_TEXT);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_INPUT);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), C_BORDER);
        et.setBackground(bg);
        return et;
    }

    private EditText makePasswordInput(String hint) {
        EditText et = makeInput(hint);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return et;
    }

    private EditText makeMultilineInput(String hint, int lines) {
        EditText et = makeInput(hint);
        et.setSingleLine(false);
        et.setMinLines(lines);
        et.setGravity(Gravity.TOP | Gravity.START);
        return et;
    }

    private Button makeButton(String text, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        return b;
    }

    private Spinner makeSpinner(String[] items, int selectedIdx) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        sp.setAdapter(adapter);
        if (selectedIdx >= 0 && selectedIdx < items.length) {
            sp.setSelection(selectedIdx);
        }
        return sp;
    }

    private void addRowButtons(LinearLayout row, Button left, Button right) {
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp1.setMarginEnd(dp(5));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp2.setMarginStart(dp(5));
        row.addView(left, lp1);
        row.addView(right, lp2);
    }

    private View spacer(int heightDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
        return v;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int indexOf(String[] arr, String target) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equals(target)) return i;
        }
        return 0;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
        executor.shutdownNow();
    }
}
