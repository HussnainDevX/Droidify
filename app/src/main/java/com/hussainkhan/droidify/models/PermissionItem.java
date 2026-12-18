package com.hussainkhan.droidify.models;

public class PermissionItem {
    public final String key;
    public final String category;
    public final String title;
    public final String description;
    public final String[] manifestPermissions;
    public final boolean requiresRuntimePrompt;
    public final String sensitiveNote;

    public PermissionItem(String key,
                          String category,
                          String title,
                          String description,
                          String[] manifestPermissions,
                          boolean requiresRuntimePrompt,
                          String sensitiveNote) {
        this.key = key;
        this.category = category;
        this.title = title;
        this.description = description;
        this.manifestPermissions = manifestPermissions;
        this.requiresRuntimePrompt = requiresRuntimePrompt;
        this.sensitiveNote = sensitiveNote;
    }
}
