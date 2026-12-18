package com.hussainkhan.droidify.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.hussainkhan.droidify.models.BuildRecord;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.KeystoreInfo;

import java.util.ArrayList;
import java.util.List;

public class ProjectDatabase extends SQLiteOpenHelper {

    private static final String DB_NAME = "droidify.db";
    private static final int DB_VERSION = 1;

    private static volatile ProjectDatabase instance;

    public static ProjectDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (ProjectDatabase.class) {
                if (instance == null) {
                    instance = new ProjectDatabase(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private ProjectDatabase(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE projects (" +
                "id TEXT PRIMARY KEY," +
                "name TEXT NOT NULL," +
                "package_name TEXT NOT NULL," +
                "version_name TEXT," +
                "version_code INTEGER," +
                "description TEXT," +
                "author_name TEXT," +
                "entry_file TEXT," +
                "theme_mode TEXT," +
                "status_bar_color TEXT," +
                "navigation_bar_color TEXT," +
                "orientation TEXT," +
                "fullscreen INTEGER," +
                "edge_to_edge INTEGER," +
                "min_sdk INTEGER," +
                "target_sdk INTEGER," +
                "internet_enabled INTEGER," +
                "hardware_accelerated INTEGER," +
                "js_enabled INTEGER," +
                "dom_storage_enabled INTEGER," +
                "zoom_enabled INTEGER," +
                "back_navigation INTEGER," +
                "external_browser INTEGER," +
                "splash_enabled INTEGER," +
                "splash_title TEXT," +
                "splash_subtitle TEXT," +
                "splash_color TEXT," +
                "splash_duration_ms INTEGER," +
                "icon_path TEXT," +
                "status TEXT," +
                "keystore_id TEXT," +
                "project_dir_path TEXT," +
                "permissions_json TEXT," +
                "created_at INTEGER," +
                "updated_at INTEGER)");

        db.execSQL("CREATE TABLE builds (" +
                "id TEXT PRIMARY KEY," +
                "project_id TEXT," +
                "project_name TEXT," +
                "package_name TEXT," +
                "build_type TEXT," +
                "version_name TEXT," +
                "version_code INTEGER," +
                "build_date INTEGER," +
                "status TEXT," +
                "output_filename TEXT," +
                "output_path TEXT," +
                "file_size_bytes INTEGER," +
                "duration_ms INTEGER," +
                "log_text TEXT," +
                "sha256_digest TEXT," +
                "signed_alias TEXT)");

        db.execSQL("CREATE TABLE keystores (" +
                "id TEXT PRIMARY KEY," +
                "name TEXT NOT NULL," +
                "file_path TEXT NOT NULL," +
                "alias TEXT NOT NULL," +
                "store_type TEXT," +
                "subject_dn TEXT," +
                "sha1 TEXT," +
                "sha256 TEXT," +
                "valid_from INTEGER," +
                "valid_until INTEGER," +
                "created_at INTEGER," +
                "is_default INTEGER)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    public synchronized void upsertProject(DroidifyProject p) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", p.id);
        cv.put("name", p.name);
        cv.put("package_name", p.packageName);
        cv.put("version_name", p.versionName);
        cv.put("version_code", p.versionCode);
        cv.put("description", p.description);
        cv.put("author_name", p.authorName);
        cv.put("entry_file", p.entryFile);
        cv.put("theme_mode", p.themeMode);
        cv.put("status_bar_color", p.statusBarColor);
        cv.put("navigation_bar_color", p.navigationBarColor);
        cv.put("orientation", p.orientation);
        cv.put("fullscreen", p.fullscreen ? 1 : 0);
        cv.put("edge_to_edge", p.edgeToEdge ? 1 : 0);
        cv.put("min_sdk", p.minSdk);
        cv.put("target_sdk", p.targetSdk);
        cv.put("internet_enabled", p.internetEnabled ? 1 : 0);
        cv.put("hardware_accelerated", p.hardwareAccelerated ? 1 : 0);
        cv.put("js_enabled", p.jsEnabled ? 1 : 0);
        cv.put("dom_storage_enabled", p.domStorageEnabled ? 1 : 0);
        cv.put("zoom_enabled", p.zoomEnabled ? 1 : 0);
        cv.put("back_navigation", p.backNavigation ? 1 : 0);
        cv.put("external_browser", p.externalBrowser ? 1 : 0);
        cv.put("splash_enabled", p.splashEnabled ? 1 : 0);
        cv.put("splash_title", p.splashTitle);
        cv.put("splash_subtitle", p.splashSubtitle);
        cv.put("splash_color", p.splashColor);
        cv.put("splash_duration_ms", p.splashDurationMs);
        cv.put("icon_path", p.iconPath);
        cv.put("status", p.status);
        cv.put("keystore_id", p.keystoreId);
        cv.put("project_dir_path", p.projectDirPath);
        cv.put("permissions_json", p.getPermissionsJson());
        cv.put("created_at", p.createdAt);
        cv.put("updated_at", p.updatedAt);
        db.insertWithOnConflict("projects", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized List<DroidifyProject> getAllProjects() {
        List<DroidifyProject> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM projects ORDER BY updated_at DESC", null)) {
            while (c.moveToNext()) {
                list.add(readProject(c));
            }
        }
        return list;
    }

    public synchronized DroidifyProject getProjectById(String id) {
        if (id == null) return null;
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM projects WHERE id = ? LIMIT 1", new String[]{id})) {
            if (c.moveToFirst()) {
                return readProject(c);
            }
        }
        return null;
    }

    public synchronized void deleteProject(String id) {
        if (id == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.delete("projects", "id = ?", new String[]{id});
    }

    public synchronized int getTotalProjectsCount() {
        return queryCount("SELECT COUNT(*) FROM projects");
    }

    private DroidifyProject readProject(Cursor c) {
        DroidifyProject p = new DroidifyProject();
        p.id = c.getString(c.getColumnIndexOrThrow("id"));
        p.name = c.getString(c.getColumnIndexOrThrow("name"));
        p.packageName = c.getString(c.getColumnIndexOrThrow("package_name"));
        p.versionName = c.getString(c.getColumnIndexOrThrow("version_name"));
        p.versionCode = c.getInt(c.getColumnIndexOrThrow("version_code"));
        p.description = c.getString(c.getColumnIndexOrThrow("description"));
        p.authorName = c.getString(c.getColumnIndexOrThrow("author_name"));
        p.entryFile = c.getString(c.getColumnIndexOrThrow("entry_file"));
        p.themeMode = c.getString(c.getColumnIndexOrThrow("theme_mode"));
        p.statusBarColor = c.getString(c.getColumnIndexOrThrow("status_bar_color"));
        p.navigationBarColor = c.getString(c.getColumnIndexOrThrow("navigation_bar_color"));
        p.orientation = c.getString(c.getColumnIndexOrThrow("orientation"));
        p.fullscreen = c.getInt(c.getColumnIndexOrThrow("fullscreen")) == 1;
        p.edgeToEdge = c.getInt(c.getColumnIndexOrThrow("edge_to_edge")) == 1;
        p.minSdk = c.getInt(c.getColumnIndexOrThrow("min_sdk"));
        p.targetSdk = c.getInt(c.getColumnIndexOrThrow("target_sdk"));
        p.internetEnabled = c.getInt(c.getColumnIndexOrThrow("internet_enabled")) == 1;
        p.hardwareAccelerated = c.getInt(c.getColumnIndexOrThrow("hardware_accelerated")) == 1;
        p.jsEnabled = c.getInt(c.getColumnIndexOrThrow("js_enabled")) == 1;
        p.domStorageEnabled = c.getInt(c.getColumnIndexOrThrow("dom_storage_enabled")) == 1;
        p.zoomEnabled = c.getInt(c.getColumnIndexOrThrow("zoom_enabled")) == 1;
        p.backNavigation = c.getInt(c.getColumnIndexOrThrow("back_navigation")) == 1;
        p.externalBrowser = c.getInt(c.getColumnIndexOrThrow("external_browser")) == 1;
        p.splashEnabled = c.getInt(c.getColumnIndexOrThrow("splash_enabled")) == 1;
        p.splashTitle = c.getString(c.getColumnIndexOrThrow("splash_title"));
        p.splashSubtitle = c.getString(c.getColumnIndexOrThrow("splash_subtitle"));
        p.splashColor = c.getString(c.getColumnIndexOrThrow("splash_color"));
        p.splashDurationMs = c.getInt(c.getColumnIndexOrThrow("splash_duration_ms"));
        p.iconPath = c.getString(c.getColumnIndexOrThrow("icon_path"));
        p.status = c.getString(c.getColumnIndexOrThrow("status"));
        p.keystoreId = c.getString(c.getColumnIndexOrThrow("keystore_id"));
        p.projectDirPath = c.getString(c.getColumnIndexOrThrow("project_dir_path"));
        p.setPermissionsFromJson(c.getString(c.getColumnIndexOrThrow("permissions_json")));
        p.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        p.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return p;
    }

    public synchronized void insertBuild(BuildRecord b) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", b.id);
        cv.put("project_id", b.projectId);
        cv.put("project_name", b.projectName);
        cv.put("package_name", b.packageName);
        cv.put("build_type", b.buildType);
        cv.put("version_name", b.versionName);
        cv.put("version_code", b.versionCode);
        cv.put("build_date", b.buildDate);
        cv.put("status", b.status);
        cv.put("output_filename", b.outputFilename);
        cv.put("output_path", b.outputPath);
        cv.put("file_size_bytes", b.fileSizeBytes);
        cv.put("duration_ms", b.durationMs);
        cv.put("log_text", b.logText);
        cv.put("sha256_digest", b.sha256Digest);
        cv.put("signed_alias", b.signedAlias);
        db.insertWithOnConflict("builds", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized List<BuildRecord> getAllBuilds() {
        List<BuildRecord> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM builds ORDER BY build_date DESC", null)) {
            while (c.moveToNext()) {
                list.add(readBuild(c));
            }
        }
        return list;
    }

    public synchronized void deleteBuild(String id) {
        if (id == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.delete("builds", "id = ?", new String[]{id});
    }

    public synchronized int getSuccessfulBuildsCount() {
        return queryCount("SELECT COUNT(*) FROM builds WHERE status = 'SUCCESS'");
    }

    public synchronized int getFailedBuildsCount() {
        return queryCount("SELECT COUNT(*) FROM builds WHERE status = 'FAILED'");
    }

    private BuildRecord readBuild(Cursor c) {
        BuildRecord b = new BuildRecord();
        b.id = c.getString(c.getColumnIndexOrThrow("id"));
        b.projectId = c.getString(c.getColumnIndexOrThrow("project_id"));
        b.projectName = c.getString(c.getColumnIndexOrThrow("project_name"));
        b.packageName = c.getString(c.getColumnIndexOrThrow("package_name"));
        b.buildType = c.getString(c.getColumnIndexOrThrow("build_type"));
        b.versionName = c.getString(c.getColumnIndexOrThrow("version_name"));
        b.versionCode = c.getInt(c.getColumnIndexOrThrow("version_code"));
        b.buildDate = c.getLong(c.getColumnIndexOrThrow("build_date"));
        b.status = c.getString(c.getColumnIndexOrThrow("status"));
        b.outputFilename = c.getString(c.getColumnIndexOrThrow("output_filename"));
        b.outputPath = c.getString(c.getColumnIndexOrThrow("output_path"));
        b.fileSizeBytes = c.getLong(c.getColumnIndexOrThrow("file_size_bytes"));
        b.durationMs = c.getLong(c.getColumnIndexOrThrow("duration_ms"));
        b.logText = c.getString(c.getColumnIndexOrThrow("log_text"));
        b.sha256Digest = c.getString(c.getColumnIndexOrThrow("sha256_digest"));
        b.signedAlias = c.getString(c.getColumnIndexOrThrow("signed_alias"));
        return b;
    }

    public synchronized void upsertKeystore(KeystoreInfo k) {
        SQLiteDatabase db = getWritableDatabase();
        if (k.isDefault) {
            ContentValues reset = new ContentValues();
            reset.put("is_default", 0);
            db.update("keystores", reset, null, null);
        }
        ContentValues cv = new ContentValues();
        cv.put("id", k.id);
        cv.put("name", k.name);
        cv.put("file_path", k.filePath);
        cv.put("alias", k.alias);
        cv.put("store_type", k.storeType);
        cv.put("subject_dn", k.subjectDn);
        cv.put("sha1", k.sha1);
        cv.put("sha256", k.sha256);
        cv.put("valid_from", k.validFrom);
        cv.put("valid_until", k.validUntil);
        cv.put("created_at", k.createdAt);
        cv.put("is_default", k.isDefault ? 1 : 0);
        db.insertWithOnConflict("keystores", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized List<KeystoreInfo> getAllKeystores() {
        List<KeystoreInfo> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM keystores ORDER BY is_default DESC, created_at DESC", null)) {
            while (c.moveToNext()) {
                list.add(readKeystore(c));
            }
        }
        return list;
    }

    public synchronized KeystoreInfo getKeystoreById(String id) {
        if (id == null || id.isEmpty()) return getDefaultKeystore();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM keystores WHERE id = ? LIMIT 1", new String[]{id})) {
            if (c.moveToFirst()) {
                return readKeystore(c);
            }
        }
        return getDefaultKeystore();
    }

    public synchronized KeystoreInfo getDefaultKeystore() {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT * FROM keystores ORDER BY is_default DESC, created_at DESC LIMIT 1", null)) {
            if (c.moveToFirst()) {
                return readKeystore(c);
            }
        }
        return null;
    }

    public synchronized void deleteKeystore(String id) {
        if (id == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.delete("keystores", "id = ?", new String[]{id});
    }

    private KeystoreInfo readKeystore(Cursor c) {
        KeystoreInfo k = new KeystoreInfo();
        k.id = c.getString(c.getColumnIndexOrThrow("id"));
        k.name = c.getString(c.getColumnIndexOrThrow("name"));
        k.filePath = c.getString(c.getColumnIndexOrThrow("file_path"));
        k.alias = c.getString(c.getColumnIndexOrThrow("alias"));
        k.storeType = c.getString(c.getColumnIndexOrThrow("store_type"));
        k.subjectDn = c.getString(c.getColumnIndexOrThrow("subject_dn"));
        k.sha1 = c.getString(c.getColumnIndexOrThrow("sha1"));
        k.sha256 = c.getString(c.getColumnIndexOrThrow("sha256"));
        k.validFrom = c.getLong(c.getColumnIndexOrThrow("valid_from"));
        k.validUntil = c.getLong(c.getColumnIndexOrThrow("valid_until"));
        k.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        k.isDefault = c.getInt(c.getColumnIndexOrThrow("is_default")) == 1;
        return k;
    }

    private int queryCount(String sql) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(sql, null)) {
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
        }
        return 0;
    }
}
