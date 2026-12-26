package com.sarvam.ytmanager;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private static final String PREF_NAME = "yt_sarvam_prefs";

    private static final String K_SARVAM_KEY = "sarvam_api_key";
    private static final String K_SARVAM_MODEL = "sarvam_model";
    private static final String K_TTS_LANG = "tts_lang";
    private static final String K_TTS_SPEAKER = "tts_speaker";
    private static final String K_YT_ACCESS_TOKEN = "yt_access_token";
    private static final String K_YT_CLIENT_ID = "yt_client_id";
    private static final String K_YT_CLIENT_SECRET = "yt_client_secret";
    private static final String K_YT_REFRESH_TOKEN = "yt_refresh_token";
    private static final String K_PRIVACY = "default_privacy";
    private static final String K_NICHE = "daily_niche";

    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        this.sp = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public String getSarvamKey() { return sp.getString(K_SARVAM_KEY, "").trim(); }
    public void setSarvamKey(String v) { sp.edit().putString(K_SARVAM_KEY, v.trim()).apply(); }

    public String getSarvamModel() { return sp.getString(K_SARVAM_MODEL, "sarvam-105b").trim(); }
    public void setSarvamModel(String v) { sp.edit().putString(K_SARVAM_MODEL, v.trim()).apply(); }

    public String getTtsLang() { return sp.getString(K_TTS_LANG, "hi-IN"); }
    public void setTtsLang(String v) { sp.edit().putString(K_TTS_LANG, v).apply(); }

    public String getTtsSpeaker() { return sp.getString(K_TTS_SPEAKER, "shubh"); }
    public void setTtsSpeaker(String v) { sp.edit().putString(K_TTS_SPEAKER, v).apply(); }

    public String getYtAccessToken() { return sp.getString(K_YT_ACCESS_TOKEN, "").trim(); }
    public void setYtAccessToken(String v) { sp.edit().putString(K_YT_ACCESS_TOKEN, v.trim()).apply(); }

    public String getYtClientId() { return sp.getString(K_YT_CLIENT_ID, "").trim(); }
    public void setYtClientId(String v) { sp.edit().putString(K_YT_CLIENT_ID, v.trim()).apply(); }

    public String getYtClientSecret() { return sp.getString(K_YT_CLIENT_SECRET, "").trim(); }
    public void setYtClientSecret(String v) { sp.edit().putString(K_YT_CLIENT_SECRET, v.trim()).apply(); }

    public String getYtRefreshToken() { return sp.getString(K_YT_REFRESH_TOKEN, "").trim(); }
    public void setYtRefreshToken(String v) { sp.edit().putString(K_YT_REFRESH_TOKEN, v.trim()).apply(); }

    public String getPrivacy() { return sp.getString(K_PRIVACY, "private"); }
    public void setPrivacy(String v) { sp.edit().putString(K_PRIVACY, v).apply(); }

    public String getNiche() { return sp.getString(K_NICHE, "auto").trim(); }
    public void setNiche(String v) { sp.edit().putString(K_NICHE, v.trim()).apply(); }
}
