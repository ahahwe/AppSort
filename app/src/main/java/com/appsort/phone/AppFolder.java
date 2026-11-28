package com.appsort.phone;

import android.content.pm.ApplicationInfo;
import java.util.Locale;

enum AppFolder {
    MONEY("Finance", "bdo online|bdo pay|cimb bank ph|uniondigital|maribank|seabank|gcash|maya|bpi|unionbank|fineasy|paypal|gotyme"),
    SOCIAL("Social & chat", "messages|phone|contacts|meet|whatsapp|wa business|snapchat|bondee|fake chat|facebook|messenger|telegram|discord|viber|instagram|tiktok|x"),
    GAMES("Games", "games|roblox|chess|wemix play|riot mobile|mechastick|mobile legends|mir4"),
    MEDIA("Music & video", "music|yt music|shazam|netflix|youtube|spotify|videos"),
    CREATE("AI & creative", "grok|dola|hailuo|chatgpt|gemini|capcut|canva|xrecorder|camera|photos|gallery"),
    WORK("Work & files", "camscanner|terabox|sheets|inventify|notes|files|drive|gmail|docs|calendar"),
    DAILY("Daily services", "egovph|my meralco|joyride|weather|maps|grab"),
    TOOLS("Phone & tools", "my oppo|microg settings|deco|qr scanner|turbo vpn|oc auto clicker|phone manager|settings|theme store|app market|play store|internet|clock|calculator|chrome|brave|appsort"),
    OTHER("Other apps", "");

    final String title;
    private final String[] labels;

    AppFolder(String title, String words) {
        this.title = title;
        labels = words.isEmpty() ? new String[0] : words.split("\\|");
    }

    static AppFolder classify(String label, int category, boolean game) {
        String name = label.trim().toLowerCase(Locale.ROOT);
        for (AppFolder folder : values()) {
            for (String word : folder.labels) {
                if (name.equals(word) || name.startsWith(word + " ") || name.startsWith(word + ":")
                        || name.startsWith(word + " -")) return folder;
            }
        }
        if (name.startsWith("mechastick")) return GAMES;
        if (name.startsWith("uniondigital")) return MONEY;
        if (game) return GAMES;
        switch (category) {
            case ApplicationInfo.CATEGORY_GAME: return GAMES;
            case ApplicationInfo.CATEGORY_AUDIO:
            case ApplicationInfo.CATEGORY_VIDEO: return MEDIA;
            case ApplicationInfo.CATEGORY_IMAGE: return CREATE;
            case ApplicationInfo.CATEGORY_SOCIAL: return SOCIAL;
            case ApplicationInfo.CATEGORY_MAPS: return DAILY;
            case ApplicationInfo.CATEGORY_PRODUCTIVITY: return WORK;
            default: return OTHER;
        }
    }
}
