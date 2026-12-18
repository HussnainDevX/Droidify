package com.hussainkhan.droidify.storage;

import android.content.Context;
import android.net.Uri;

import com.hussainkhan.droidify.models.ProjectFileItem;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class FileManager {

    private final Context context;

    public FileManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public File getProjectsRoot() {
        File dir = new File(context.getFilesDir(), "projects");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getBuildsRoot() {
        File dir = new File(context.getFilesDir(), "builds");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getKeystoresRoot() {
        File dir = new File(context.getFilesDir(), "keystores");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public File getWebRoot(String projectDirPath) {
        File www = new File(projectDirPath, "www");
        if (!www.exists()) www.mkdirs();
        return www;
    }

    public File resolveSafeChild(File baseDir, String relativePath) throws IOException {
        if (relativePath == null) relativePath = "";
        String clean = relativePath.replace("\\", "/");
        while (clean.startsWith("/")) clean = clean.substring(1);
        File target = clean.isEmpty() ? baseDir : new File(baseDir, clean);
        String baseCanonical = baseDir.getCanonicalPath();
        String targetCanonical = target.getCanonicalPath();
        if (!targetCanonical.equals(baseCanonical) && !targetCanonical.startsWith(baseCanonical + File.separator)) {
            throw new IOException("Unsafe path traversal blocked: " + relativePath);
        }
        return target;
    }

    public List<ProjectFileItem> listFiles(File baseRoot, File currentDir) {
        List<ProjectFileItem> result = new ArrayList<>();
        if (currentDir == null || !currentDir.exists() || !currentDir.isDirectory()) {
            return result;
        }
        File[] children = currentDir.listFiles();
        if (children == null) return result;

        Arrays.sort(children, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
            return a.getName().compareToIgnoreCase(b.getName());
        });

        String rootPath = baseRoot.getAbsolutePath();
        for (File f : children) {
            ProjectFileItem item = new ProjectFileItem();
            item.name = f.getName();
            item.absolutePath = f.getAbsolutePath();
            String rel = f.getAbsolutePath().startsWith(rootPath)
                    ? f.getAbsolutePath().substring(rootPath.length())
                    : f.getName();
            if (rel.startsWith(File.separator)) rel = rel.substring(1);
            item.relativePath = rel.replace(File.separatorChar, '/');
            item.isDirectory = f.isDirectory();
            item.lastModified = f.lastModified();
            if (f.isDirectory()) {
                File[] sub = f.listFiles();
                item.childCount = sub == null ? 0 : sub.length;
                item.sizeBytes = calculateDirSize(f);
                item.extension = "";
            } else {
                item.sizeBytes = f.length();
                int dot = f.getName().lastIndexOf('.');
                item.extension = dot >= 0 ? f.getName().substring(dot + 1).toLowerCase(Locale.US) : "";
            }
            result.add(item);
        }
        return result;
    }

    public List<ProjectFileItem> listAllFilesFlat(File baseRoot) {
        List<ProjectFileItem> result = new ArrayList<>();
        collectFlat(baseRoot, baseRoot, result);
        return result;
    }

    private void collectFlat(File baseRoot, File dir, List<ProjectFileItem> out) {
        File[] children = dir.listFiles();
        if (children == null) return;
        Arrays.sort(children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        String rootPath = baseRoot.getAbsolutePath();
        for (File f : children) {
            if (f.isDirectory()) {
                collectFlat(baseRoot, f, out);
            } else {
                ProjectFileItem item = new ProjectFileItem();
                item.name = f.getName();
                item.absolutePath = f.getAbsolutePath();
                String rel = f.getAbsolutePath().substring(rootPath.length());
                if (rel.startsWith(File.separator)) rel = rel.substring(1);
                item.relativePath = rel.replace(File.separatorChar, '/');
                item.isDirectory = false;
                item.sizeBytes = f.length();
                item.lastModified = f.lastModified();
                int dot = f.getName().lastIndexOf('.');
                item.extension = dot >= 0 ? f.getName().substring(dot + 1).toLowerCase(Locale.US) : "";
                out.add(item);
            }
        }
    }

    public String readTextFile(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            return new String(readAllBytes(fis), StandardCharsets.UTF_8);
        }
    }

    public void writeTextFile(File file, String content) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    public boolean createFolder(File parentDir, String folderName) throws IOException {
        File target = resolveSafeChild(parentDir, folderName);
        return target.exists() || target.mkdirs();
    }

    public boolean createFile(File parentDir, String fileName, String initialContent) throws IOException {
        File target = resolveSafeChild(parentDir, fileName);
        if (target.exists()) return false;
        writeTextFile(target, initialContent == null ? "" : initialContent);
        return true;
    }

    public boolean renameFile(File file, String newName) throws IOException {
        if (file == null || !file.exists() || newName == null || newName.trim().isEmpty()) return false;
        File parent = file.getParentFile();
        if (parent == null) return false;
        File dest = resolveSafeChild(parent, newName.trim());
        return file.renameTo(dest);
    }

    public void copyRecursive(File src, File dst) throws IOException {
        if (src.isDirectory()) {
            if (!dst.exists()) dst.mkdirs();
            File[] files = src.listFiles();
            if (files != null) {
                for (File child : files) {
                    copyRecursive(child, new File(dst, child.getName()));
                }
            }
        } else {
            File parent = dst.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
                copyStream(in, out);
            }
        }
    }

    public boolean moveFile(File src, File targetDir) throws IOException {
        if (!targetDir.exists()) targetDir.mkdirs();
        File dest = resolveSafeChild(targetDir, src.getName());
        if (src.renameTo(dest)) return true;
        copyRecursive(src, dest);
        deleteRecursive(src);
        return true;
    }

    public void deleteRecursive(File target) {
        if (target == null || !target.exists()) return;
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        target.delete();
    }

    public void zipDirectory(File sourceDir, OutputStream outStream) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(outStream)) {
            zipRecursive(sourceDir, sourceDir, zos);
        }
    }

    private void zipRecursive(File root, File current, ZipOutputStream zos) throws IOException {
        File[] files = current.listFiles();
        if (files == null) return;
        String rootPath = root.getCanonicalPath();
        for (File f : files) {
            String rel = f.getCanonicalPath().substring(rootPath.length());
            if (rel.startsWith(File.separator)) rel = rel.substring(1);
            rel = rel.replace(File.separatorChar, '/');
            if (f.isDirectory()) {
                if (!rel.isEmpty()) {
                    zos.putNextEntry(new ZipEntry(rel + "/"));
                    zos.closeEntry();
                }
                zipRecursive(root, f, zos);
            } else {
                zos.putNextEntry(new ZipEntry(rel));
                try (FileInputStream fis = new FileInputStream(f)) {
                    copyStream(fis, zos);
                }
                zos.closeEntry();
            }
        }
    }

    public int unzipToDirectory(InputStream zipInput, File destDir) throws IOException {
        if (!destDir.exists()) destDir.mkdirs();
        String destCanonical = destDir.getCanonicalPath();
        int count = 0;
        try (ZipInputStream zis = new ZipInputStream(zipInput)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (name == null || name.isEmpty() || name.startsWith("__MACOSX")) {
                    zis.closeEntry();
                    continue;
                }
                File outFile = new File(destDir, name);
                String outCanonical = outFile.getCanonicalPath();
                if (!outCanonical.startsWith(destCanonical + File.separator) && !outCanonical.equals(destCanonical)) {
                    throw new IOException("Blocked unsafe ZIP entry path: " + name);
                }
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        copyStream(zis, fos);
                    }
                    count++;
                }
                zis.closeEntry();
            }
        }
        return count;
    }

    public void copyUriToFile(Uri uri, File dest) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new IOException("Cannot open input stream for URI");
            copyStream(in, out);
        }
    }

    public void copyFileToUri(File src, Uri destUri) throws IOException {
        try (InputStream in = new FileInputStream(src);
             OutputStream out = context.getContentResolver().openOutputStream(destUri)) {
            if (out == null) throw new IOException("Cannot open output stream for URI");
            copyStream(in, out);
        }
    }

    public long calculateDirSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        if (dir.isFile()) return dir.length();
        long total = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                total += f.isDirectory() ? calculateDirSize(f) : f.length();
            }
        }
        return total;
    }

    public long getTotalAppStorageBytes() {
        return calculateDirSize(getProjectsRoot())
                + calculateDirSize(getBuildsRoot())
                + calculateDirSize(getKeystoresRoot());
    }

    public void clearCache() {
        deleteRecursive(context.getCacheDir());
        context.getCacheDir().mkdirs();
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb);
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.2f GB", gb);
    }

    public static byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        copyStream(in, baos);
        return baos.toByteArray();
    }

    public static void copyStream(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        int len;
        while ((len = in.read(buf)) != -1) {
            out.write(buf, 0, len);
        }
    }
}
