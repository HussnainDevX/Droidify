package com.hussainkhan.droidify.models;

import java.util.LinkedHashMap;
import java.util.Map;

public class TemplateItem {
    public final String id;
    public final String title;
    public final String subtitle;
    public final String category;
    public final String badgeText;
    public final String accentHex;
    public final Map<String, String> files = new LinkedHashMap<>();

    public TemplateItem(String id, String title, String subtitle, String category, String badgeText, String accentHex) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.category = category;
        this.badgeText = badgeText;
        this.accentHex = accentHex;
    }
}
