package com.hussainkhan.droidify.managers;

import android.content.Context;

import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.TemplateItem;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.ValidationUtils;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ProjectManager {

    private final Context context;
    private final ProjectDatabase db;
    private final FileManager fileManager;

    public ProjectManager(Context context) {
        this.context = context.getApplicationContext();
        this.db = ProjectDatabase.getInstance(this.context);
        this.fileManager = new FileManager(this.context);
    }

    public DroidifyProject createProject(String name,
                                         String packageName,
                                         String versionName,
                                         int versionCode,
                                         String description,
                                         String authorName,
                                         String entryFile,
                                         String themeMode,
                                         boolean splashEnabled,
                                         String templateId,
                                         String iconPath) throws IOException {
        DroidifyProject p = new DroidifyProject();
        p.id = UUID.randomUUID().toString();
        p.name = name.trim();
        p.packageName = packageName.trim();
        p.versionName = (versionName == null || versionName.trim().isEmpty()) ? "1.0.0" : versionName.trim();
        p.versionCode = Math.max(1, versionCode);
        p.description = description == null ? "" : description.trim();
        p.authorName = (authorName == null || authorName.trim().isEmpty()) ? "Hussain Khan" : authorName.trim();
        p.entryFile = (entryFile == null || entryFile.trim().isEmpty()) ? "index.html" : entryFile.trim();
        p.themeMode = (themeMode == null || themeMode.trim().isEmpty()) ? "light" : themeMode.trim();
        p.splashEnabled = splashEnabled;
        p.splashTitle = p.name;
        p.splashSubtitle = "By " + p.authorName;
        p.status = "Draft";
        p.createdAt = System.currentTimeMillis();
        p.updatedAt = p.createdAt;
        p.selectedPermissions.add("INTERNET");
        p.selectedPermissions.add("NETWORK_STATE");

        File projDir = new File(fileManager.getProjectsRoot(), p.id);
        File wwwDir = fileManager.getWebRoot(projDir.getAbsolutePath());
        p.projectDirPath = projDir.getAbsolutePath();

        if (iconPath != null && !iconPath.isEmpty()) {
            File srcIcon = new File(iconPath);
            if (srcIcon.exists()) {
                File dstIcon = new File(projDir, "app_icon.png");
                fileManager.copyRecursive(srcIcon, dstIcon);
                p.iconPath = dstIcon.getAbsolutePath();
            }
        }

        TemplateItem tpl = TemplateManager.findById(templateId);
        for (Map.Entry<String, String> entry : tpl.files.entrySet()) {
            String rel = entry.getKey();
            if ("index.html".equals(rel) && !"index.html".equals(p.entryFile)) {
                rel = p.entryFile;
            }
            File target = fileManager.resolveSafeChild(wwwDir, rel);
            fileManager.writeTextFile(target, entry.getValue().replace("My Droidify App", p.name));
        }

        saveProjectMetadataFile(p);
        db.upsertProject(p);
        return p;
    }

    public DroidifyProject duplicateProject(DroidifyProject source) throws IOException {
        DroidifyProject copy = new DroidifyProject();
        copy.id = UUID.randomUUID().toString();
        copy.name = source.name + " Copy";
        copy.packageName = ValidationUtils.suggestPackageName(copy.name, source.authorName);
        copy.versionName = source.versionName;
        copy.versionCode = source.versionCode;
        copy.description = source.description;
        copy.authorName = source.authorName;
        copy.entryFile = source.entryFile;
        copy.themeMode = source.themeMode;
        copy.statusBarColor = source.statusBarColor;
        copy.navigationBarColor = source.navigationBarColor;
        copy.orientation = source.orientation;
        copy.fullscreen = source.fullscreen;
        copy.edgeToEdge = source.edgeToEdge;
        copy.minSdk = source.minSdk;
        copy.targetSdk = source.targetSdk;
        copy.internetEnabled = source.internetEnabled;
        copy.hardwareAccelerated = source.hardwareAccelerated;
        copy.jsEnabled = source.jsEnabled;
        copy.domStorageEnabled = source.domStorageEnabled;
        copy.zoomEnabled = source.zoomEnabled;
        copy.backNavigation = source.backNavigation;
        copy.externalBrowser = source.externalBrowser;
        copy.splashEnabled = source.splashEnabled;
        copy.splashTitle = copy.name;
        copy.splashSubtitle = source.splashSubtitle;
        copy.splashColor = source.splashColor;
        copy.splashDurationMs = source.splashDurationMs;
        copy.status = "Draft";
        copy.keystoreId = source.keystoreId;
        copy.selectedPermissions.addAll(source.selectedPermissions);
        copy.createdAt = System.currentTimeMillis();
        copy.updatedAt = copy.createdAt;

        File dstDir = new File(fileManager.getProjectsRoot(), copy.id);
        copy.projectDirPath = dstDir.getAbsolutePath();
        fileManager.copyRecursive(new File(source.projectDirPath), dstDir);

        File copiedIcon = new File(dstDir, "app_icon.png");
        if (copiedIcon.exists()) {
            copy.iconPath = copiedIcon.getAbsolutePath();
        }
        saveProjectMetadataFile(copy);
        db.upsertProject(copy);
        return copy;
    }

    public void updateProject(DroidifyProject project) {
        project.updatedAt = System.currentTimeMillis();
        saveProjectMetadataFile(project);
        db.upsertProject(project);
    }

    public void deleteProject(DroidifyProject project) {
        if (project == null) return;
        db.deleteProject(project.id);
        if (project.projectDirPath != null && !project.projectDirPath.isEmpty()) {
            fileManager.deleteRecursive(new File(project.projectDirPath));
        }
    }

    public List<DroidifyProject> getAllProjects() {
        return db.getAllProjects();
    }

    public DroidifyProject getProjectById(String id) {
        return db.getProjectById(id);
    }

    public void exportProjectBackup(DroidifyProject project, File outZip) throws IOException {
        saveProjectMetadataFile(project);
        try (FileOutputStream fos = new FileOutputStream(outZip)) {
            fileManager.zipDirectory(new File(project.projectDirPath), fos);
        }
    }

    public DroidifyProject restoreProjectBackup(File zipFile) throws IOException {
        String id = UUID.randomUUID().toString();
        File projDir = new File(fileManager.getProjectsRoot(), id);
        try (FileInputStream fis = new FileInputStream(zipFile)) {
            fileManager.unzipToDirectory(fis, projDir);
        }
        DroidifyProject p = new DroidifyProject();
        p.id = id;
        p.projectDirPath = projDir.getAbsolutePath();
        File metaFile = new File(projDir, "droidify_project.json");
        if (metaFile.exists()) {
            try {
                JSONObject obj = new JSONObject(fileManager.readTextFile(metaFile));
                p.name = obj.optString("appName", "Restored App");
                p.packageName = obj.optString("packageName", "com.hussainkhan.restored");
                p.versionName = obj.optString("versionName", "1.0.0");
                p.versionCode = obj.optInt("versionCode", 1);
                p.entryFile = obj.optString("entryFile", "index.html");
                p.themeMode = obj.optString("themeMode", "light");
                p.orientation = obj.optString("orientation", "portrait");
                p.splashColor = obj.optString("splashColor", "#1919C8");
                p.setPermissionsFromJson(obj.optJSONArray("permissions") != null ? obj.optJSONArray("permissions").toString() : "[]");
            } catch (Exception ignored) {
                p.name = "Restored App";
                p.packageName = "com.hussainkhan.restored";
            }
        } else {
            p.name = "Restored App";
            p.packageName = "com.hussainkhan.restored";
        }
        File icon = new File(projDir, "app_icon.png");
        if (icon.exists()) p.iconPath = icon.getAbsolutePath();
        p.status = "Draft";
        p.createdAt = System.currentTimeMillis();
        p.updatedAt = p.createdAt;
        db.upsertProject(p);
        return p;
    }

    private void saveProjectMetadataFile(DroidifyProject project) {
        try {
            File metaFile = new File(project.projectDirPath, "droidify_project.json");
            fileManager.writeTextFile(metaFile, project.toRuntimeConfigJson().toString(2));
        } catch (Exception ignored) {
        }
    }
}
