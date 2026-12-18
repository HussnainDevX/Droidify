package com.hussainkhan.droidify.models;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class DroidifyProject {
    public String id;
    public String name;
    public String packageName;
    public String versionName = "1.0.0";
    public int versionCode = 1;
    public String description = "";
    public String authorName = "Hussain Khan";
    public String entryFile = "index.html";
    public String themeMode = "light"; // light, dark, system
    public String statusBarColor = "#1919C8";
    public String navigationBarColor = "#FFFFFF";
    public String orientation = "portrait"; // portrait, landscape, auto
    public boolean fullscreen = false;
    public boolean edgeToEdge = true;
    public int minSdk = 24;
    public int targetSdk = 36;
    public boolean internetEnabled = true;
    public boolean hardwareAccelerated = true;
    public boolean jsEnabled = true;
    public boolean domStorageEnabled = true;
    public boolean zoomEnabled = false;
    public boolean backNavigation = true;
    public boolean externalBrowser = true;
    public boolean splashEnabled = true;
    public String splashTitle = "";
    public String splashSubtitle = "Built with Droidify";
    public String splashColor = "#1919C8";
    public int splashDurationMs = 1400;
    public String iconPath = "";
    public String status = "Draft"; // Draft, Built, Ready
    public String keystoreId = "";
    public String projectDirPath = "";
    public long createdAt;
    public long updatedAt;
    public List<String> selectedPermissions = new ArrayList<>();

    public JSONObject toRuntimeConfigJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("appName", name);
            obj.put("packageName", packageName);
            obj.put("versionName", versionName);
            obj.put("versionCode", versionCode);
            obj.put("entryFile", entryFile);
            obj.put("themeMode", themeMode);
            obj.put("statusBarColor", statusBarColor);
            obj.put("navigationBarColor", navigationBarColor);
            obj.put("orientation", orientation);
            obj.put("fullscreen", fullscreen);
            obj.put("edgeToEdge", edgeToEdge);
            obj.put("minSdk", minSdk);
            obj.put("targetSdk", targetSdk);
            obj.put("internetEnabled", internetEnabled);
            obj.put("hardwareAcceleration", hardwareAccelerated);
            obj.put("javaScriptEnabled", jsEnabled);
            obj.put("domStorageEnabled", domStorageEnabled);
            obj.put("zoomEnabled", zoomEnabled);
            obj.put("backNavigation", backNavigation);
            obj.put("externalBrowser", externalBrowser);
            obj.put("splashEnabled", splashEnabled);
            obj.put("splashTitle", splashTitle.isEmpty() ? name : splashTitle);
            obj.put("splashSubtitle", splashSubtitle);
            obj.put("splashColor", splashColor);
            obj.put("splashDurationMs", splashDurationMs);
            JSONArray perms = new JSONArray();
            for (String p : selectedPermissions) {
                perms.put(p);
            }
            obj.put("permissions", perms);
        } catch (Exception ignored) {
        }
        return obj;
    }

    public String getPermissionsJson() {
        JSONArray arr = new JSONArray();
        for (String p : selectedPermissions) {
            arr.put(p);
        }
        return arr.toString();
    }

    public void setPermissionsFromJson(String json) {
        selectedPermissions.clear();
        if (json == null || json.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                selectedPermissions.add(arr.getString(i));
            }
        } catch (Exception ignored) {
        }
    }
}
