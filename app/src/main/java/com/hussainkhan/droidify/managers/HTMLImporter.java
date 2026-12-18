package com.hussainkhan.droidify.managers;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.storage.FileManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HTMLImporter {

    public static class ImportScanResult {
        public int totalFiles;
        public int htmlCount;
        public int cssCount;
        public int jsCount;
        public int assetCount;
        public String detectedEntryFile = "index.html";
        public final List<String> htmlFiles = new ArrayList<>();
    }

    private final Context context;
    private final FileManager fileManager;
    private final ProjectManager projectManager;

    public HTMLImporter(Context context) {
        this.context = context.getApplicationContext();
        this.fileManager = new FileManager(this.context);
        this.projectManager = new ProjectManager(this.context);
    }

    public DroidifyProject importFromZip(Uri zipUri, String projectName, String packageName) throws IOException {
        DroidifyProject project = projectManager.createProject(
                projectName, packageName, "1.0.0", 1,
                "Imported HTML ZIP project", "Hussain Khan",
                "index.html", "light", true, "blank", "");

        File wwwDir = fileManager.getWebRoot(project.projectDirPath);
        fileManager.deleteRecursive(wwwDir);
        wwwDir.mkdirs();

        try (InputStream is = context.getContentResolver().openInputStream(zipUri)) {
            if (is == null) throw new IOException("Unable to read ZIP file");
            fileManager.unzipToDirectory(is, wwwDir);
        }

        unwrapSingleRootFolderIfPresent(wwwDir);
        ImportScanResult scan = scanDirectory(wwwDir);
        project.entryFile = scan.detectedEntryFile;
        projectManager.updateProject(project);
        return project;
    }

    public DroidifyProject importFromFiles(List<Uri> fileUris, String projectName, String packageName) throws IOException {
        DroidifyProject project = projectManager.createProject(
                projectName, packageName, "1.0.0", 1,
                "Imported HTML files project", "Hussain Khan",
                "index.html", "light", true, "blank", "");

        File wwwDir = fileManager.getWebRoot(project.projectDirPath);
        fileManager.deleteRecursive(wwwDir);
        wwwDir.mkdirs();

        for (Uri uri : fileUris) {
            String name = queryDisplayName(uri);
            if (name == null || name.isEmpty()) name = "file_" + System.currentTimeMillis();
            File dest = fileManager.resolveSafeChild(wwwDir, name);
            fileManager.copyUriToFile(uri, dest);
        }

        ImportScanResult scan = scanDirectory(wwwDir);
        project.entryFile = scan.detectedEntryFile;
        projectManager.updateProject(project);
        return project;
    }

    public DroidifyProject importFromFolderTree(Uri treeUri, String projectName, String packageName) throws IOException {
        DroidifyProject project = projectManager.createProject(
                projectName, packageName, "1.0.0", 1,
                "Imported folder web project", "Hussain Khan",
                "index.html", "light", true, "blank", "");

        File wwwDir = fileManager.getWebRoot(project.projectDirPath);
        fileManager.deleteRecursive(wwwDir);
        wwwDir.mkdirs();

        String rootDocId = DocumentsContract.getTreeDocumentId(treeUri);
        copyDocumentTreeRecursive(treeUri, rootDocId, wwwDir);

        ImportScanResult scan = scanDirectory(wwwDir);
        project.entryFile = scan.detectedEntryFile;
        projectManager.updateProject(project);
        return project;
    }

    private void copyDocumentTreeRecursive(Uri treeUri, String parentDocId, File destDir) throws IOException {
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
        String[] projection = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };
        try (Cursor c = context.getContentResolver().query(childrenUri, projection, null, null, null)) {
            if (c == null) return;
            while (c.moveToNext()) {
                String docId = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                if (name == null || name.startsWith(".")) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    File subDir = fileManager.resolveSafeChild(destDir, name);
                    subDir.mkdirs();
                    copyDocumentTreeRecursive(treeUri, docId, subDir);
                } else {
                    Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                    File destFile = fileManager.resolveSafeChild(destDir, name);
                    fileManager.copyUriToFile(docUri, destFile);
                }
            }
        }
    }

    private void unwrapSingleRootFolderIfPresent(File wwwDir) throws IOException {
        File[] children = wwwDir.listFiles();
        if (children != null && children.length == 1 && children[0].isDirectory()) {
            File inner = children[0];
            File[] innerFiles = inner.listFiles();
            if (innerFiles != null) {
                for (File f : innerFiles) {
                    fileManager.moveFile(f, wwwDir);
                }
                inner.delete();
            }
        }
    }

    public ImportScanResult scanDirectory(File wwwDir) {
        ImportScanResult res = new ImportScanResult();
        List<ProjectFileItem> files = fileManager.listAllFilesFlat(wwwDir);
        res.totalFiles = files.size();
        for (ProjectFileItem item : files) {
            String ext = item.extension.toLowerCase(Locale.US);
            if ("html".equals(ext) || "htm".equals(ext)) {
                res.htmlCount++;
                res.htmlFiles.add(item.relativePath);
            } else if ("css".equals(ext)) {
                res.cssCount++;
            } else if ("js".equals(ext) || "mjs".equals(ext)) {
                res.jsCount++;
            } else {
                res.assetCount++;
            }
        }
        if (res.htmlFiles.contains("index.html")) {
            res.detectedEntryFile = "index.html";
        } else if (!res.htmlFiles.isEmpty()) {
            res.detectedEntryFile = res.htmlFiles.get(0);
        }
        return res;
    }

    public String queryDisplayName(Uri uri) {
        try (Cursor c = context.getContentResolver().query(uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (Exception ignored) {
        }
        String last = uri.getLastPathSegment();
        if (last != null && last.contains("/")) {
            last = last.substring(last.lastIndexOf('/') + 1);
        }
        return last;
    }
}
