package com.hussainkhan.droidify.utils;

import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.KeystoreInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class ValidationUtils {

    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$");

    public static boolean isValidPackageName(String pkg) {
        if (pkg == null) return false;
        String trimmed = pkg.trim();
        return !trimmed.isEmpty() && PACKAGE_PATTERN.matcher(trimmed).matches();
    }

    public static String suggestPackageName(String projectName, String authorName) {
        String authorSlug = slugify(authorName);
        if (authorSlug.isEmpty()) authorSlug = "hussainkhan";
        String appSlug = slugify(projectName);
        if (appSlug.isEmpty()) appSlug = "myapp";
        if (Character.isDigit(appSlug.charAt(0))) appSlug = "app" + appSlug;
        if (Character.isDigit(authorSlug.charAt(0))) authorSlug = "dev" + authorSlug;
        return "com." + authorSlug + "." + appSlug;
    }

    public static String slugify(String input) {
        if (input == null) return "";
        return input.toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "");
    }

    public static List<String> lintCode(String fileName, String code) {
        List<String> issues = new ArrayList<>();
        if (code == null || code.trim().isEmpty()) {
            issues.add("File is empty.");
            return issues;
        }
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.US);
        if (lower.endsWith(".html") || lower.endsWith(".htm")) {
            String lc = code.toLowerCase(Locale.US);
            if (!lc.contains("<html")) issues.add("Tip: Add an <html> root element.");
            if (!lc.contains("viewport")) issues.add("Tip: Add <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"> for mobile scaling.");
            int openScripts = countOccurrences(lc, "<script");
            int closeScripts = countOccurrences(lc, "</script>");
            if (openScripts != closeScripts) issues.add("Warning: Mismatched <script> / </script> tags (" + openScripts + " vs " + closeScripts + ").");
            int openStyles = countOccurrences(lc, "<style");
            int closeStyles = countOccurrences(lc, "</style>");
            if (openStyles != closeStyles) issues.add("Warning: Mismatched <style> / </style> tags.");
        } else if (lower.endsWith(".css")) {
            int openBraces = countChar(code, '{');
            int closeBraces = countChar(code, '}');
            if (openBraces != closeBraces) {
                issues.add("CSS Syntax: Unbalanced curly braces '{' (" + openBraces + ") vs '}' (" + closeBraces + ").");
            }
        } else if (lower.endsWith(".js") || lower.endsWith(".mjs")) {
            int openBraces = countChar(code, '{');
            int closeBraces = countChar(code, '}');
            int openParens = countChar(code, '(');
            int closeParens = countChar(code, ')');
            if (openBraces != closeBraces) {
                issues.add("JS Syntax: Unbalanced '{' (" + openBraces + ") vs '}' (" + closeBraces + ").");
            }
            if (openParens != closeParens) {
                issues.add("JS Syntax: Unbalanced '(' (" + openParens + ") vs ')' (" + closeParens + ").");
            }
        }
        return issues;
    }

    public static class ChecklistItem {
        public final String title;
        public final String detail;
        public final boolean passed;
        public final boolean isReminder;

        public ChecklistItem(String title, String detail, boolean passed, boolean isReminder) {
            this.title = title;
            this.detail = detail;
            this.passed = passed;
            this.isReminder = isReminder;
        }
    }

    public static List<ChecklistItem> evaluatePlayReadiness(DroidifyProject project, KeystoreInfo keystore, boolean hasAabBuild) {
        List<ChecklistItem> items = new ArrayList<>();
        items.add(new ChecklistItem(
                "Package ID Validation",
                isValidPackageName(project.packageName) ? "Valid: " + project.packageName : "Invalid package ID format",
                isValidPackageName(project.packageName), false));
        items.add(new ChecklistItem(
                "Version Code & Name",
                "Version " + project.versionName + " (Code " + project.versionCode + ")",
                project.versionCode >= 1 && project.versionName != null && !project.versionName.trim().isEmpty(), false));
        items.add(new ChecklistItem(
                "Target SDK Compatibility",
                "Target SDK " + project.targetSdk + (project.targetSdk >= 35 ? " (Play compliant)" : " (Recommend API 36+)"),
                project.targetSdk >= 35, false));
        items.add(new ChecklistItem(
                "Upload Key Signing",
                keystore != null ? "Keystore ready: " + keystore.alias : "No upload keystore configured",
                keystore != null, false));
        items.add(new ChecklistItem(
                "App Bundle (.aab) Generated",
                hasAabBuild ? "Signed .aab bundle built & verified" : "Build a Release AAB before Play Console upload",
                hasAabBuild, false));
        boolean hasIcon = project.iconPath != null && !project.iconPath.isEmpty() && new File(project.iconPath).exists();
        items.add(new ChecklistItem(
                "App Icon Validation",
                hasIcon ? "Custom icon ready" : "Using Droidify default icon (custom 512x512 PNG recommended)",
                true, !hasIcon));
        items.add(new ChecklistItem(
                "Permissions Review",
                project.selectedPermissions.size() + " permission(s) selected — minimal least-privilege check",
                true, false));
        items.add(new ChecklistItem(
                "Privacy Policy URL",
                "Prepare a hosted Privacy Policy link for Play Console Store Listing",
                true, true));
        items.add(new ChecklistItem(
                "Data Safety & Content Rating",
                "Complete Play Console Data Safety & IARC Content Rating questionnaires",
                true, true));
        items.add(new ChecklistItem(
                "Store Screenshots & Feature Graphic",
                "Prepare phone/tablet screenshots and 1024x500 feature graphic",
                true, true));
        return items;
    }

    private static int countOccurrences(String haystack, String needle) {
        int count = 0;
        int idx = 0;
        while ((idx = haystack.indexOf(needle, idx)) != -1) {
            count++;
            idx += needle.length();
        }
        return count;
    }

    private static int countChar(String s, char c) {
        int count = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) count++;
        }
        return count;
    }
}
