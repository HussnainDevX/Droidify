package com.hussainkhan.droidify.fragments;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.databinding.FragmentFilesBinding;
import com.hussainkhan.droidify.activities.CodeEditorActivity;
import com.hussainkhan.droidify.adapters.FileAdapter;
import com.hussainkhan.droidify.managers.HTMLImporter;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.storage.FileManager;

import java.io.File;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FilesFragment extends Fragment {

    private FragmentFilesBinding binding;
    private ProjectManager projectManager;
    private FileManager fileManager;
    private List<DroidifyProject> projects = new ArrayList<>();
    private DroidifyProject activeProject;
    private File wwwRoot;
    private File currentDir;
    private File clipboardCopyFile;

    private ActivityResultLauncher<String[]> importFileLauncher;
    private ActivityResultLauncher<String> exportZipLauncher;
    private ActivityResultLauncher<String[]> restoreZipLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        projectManager = new ProjectManager(requireContext());
        fileManager = new FileManager(requireContext());

        importFileLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null && currentDir != null) {
                try {
                    String name = new HTMLImporter(requireContext()).queryDisplayName(uri);
                    if (name == null || name.isEmpty()) name = "asset_" + System.currentTimeMillis();
                    File dest = fileManager.resolveSafeChild(currentDir, name);
                    fileManager.copyUriToFile(uri, dest);
                    refreshFiles();
                    Toast.makeText(requireContext(), "Imported " + name, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "Import failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        exportZipLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), uri -> {
            if (uri != null && activeProject != null) {
                try (OutputStream os = requireContext().getContentResolver().openOutputStream(uri)) {
                    if (os != null) {
                        fileManager.zipDirectory(new File(activeProject.projectDirPath), os);
                        Toast.makeText(requireContext(), "Project backup ZIP exported.", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        restoreZipLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) {
                try {
                    File tmp = File.createTempFile("restore", ".zip", requireContext().getCacheDir());
                    fileManager.copyUriToFile(uri, tmp);
                    DroidifyProject restored = projectManager.restoreProjectBackup(tmp);
                    tmp.delete();
                    Toast.makeText(requireContext(), "Restored: " + restored.name, Toast.LENGTH_SHORT).show();
                    loadProjects();
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "Restore failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentFilesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.rvFileBrowser.setLayoutManager(new LinearLayoutManager(requireContext()));

        binding.btnLevelUp.setOnClickListener(v -> {
            if (currentDir != null && wwwRoot != null && !currentDir.equals(wwwRoot)) {
                File parent = currentDir.getParentFile();
                if (parent != null && parent.getAbsolutePath().startsWith(wwwRoot.getAbsolutePath())) {
                    currentDir = parent;
                    refreshFiles();
                }
            }
        });

        binding.btnNewFile.setOnClickListener(v -> showCreateDialog(false));
        binding.btnNewFolder.setOnClickListener(v -> showCreateDialog(true));
        binding.btnImportAssetFile.setOnClickListener(v -> importFileLauncher.launch(new String[]{"*/*"}));
        binding.btnExportBackupZip.setOnClickListener(v -> {
            if (activeProject != null) {
                exportZipLauncher.launch(activeProject.name.replaceAll("\\s+", "_") + "_backup.zip");
            }
        });
        binding.btnRestoreProjectZip.setOnClickListener(v ->
                restoreZipLauncher.launch(new String[]{"application/zip", "application/octet-stream"}));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadProjects();
    }

    private void loadProjects() {
        projects = projectManager.getAllProjects();
        if (projects.isEmpty()) {
            binding.tvEmptyFiles.setVisibility(View.VISIBLE);
            binding.rvFileBrowser.setVisibility(View.GONE);
            binding.spinnerFileProject.setAdapter(null);
            return;
        }
        binding.tvEmptyFiles.setVisibility(View.GONE);
        binding.rvFileBrowser.setVisibility(View.VISIBLE);

        List<String> names = new ArrayList<>();
        for (DroidifyProject p : projects) names.add(p.name + " (" + p.packageName + ")");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, names);
        binding.spinnerFileProject.setAdapter(adapter);
        binding.spinnerFileProject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                activeProject = projects.get(pos);
                wwwRoot = fileManager.getWebRoot(activeProject.projectDirPath);
                currentDir = wwwRoot;
                refreshFiles();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void refreshFiles() {
        if (wwwRoot == null || currentDir == null) return;
        String rel = currentDir.getAbsolutePath().substring(wwwRoot.getAbsolutePath().length());
        binding.tvBreadcrumb.setText("/www" + (rel.isEmpty() ? "" : rel));

        List<ProjectFileItem> list = fileManager.listFiles(wwwRoot, currentDir);
        binding.rvFileBrowser.setAdapter(new FileAdapter(list, new FileAdapter.OnFileClickListener() {
            @Override
            public void onFileClick(ProjectFileItem item) {
                if (item.isDirectory) {
                    currentDir = new File(item.absolutePath);
                    refreshFiles();
                } else if (isImageExt(item.extension)) {
                    showImagePreview(new File(item.absolutePath));
                } else {
                    Intent i = new Intent(requireContext(), CodeEditorActivity.class);
                    i.putExtra("project_id", activeProject.id);
                    i.putExtra("file_path", item.absolutePath);
                    startActivity(i);
                }
            }

            @Override
            public void onFileOptions(ProjectFileItem item, View anchor) {
                showFileOptionsMenu(item, anchor);
            }
        }));
    }

    private void showFileOptionsMenu(ProjectFileItem item, View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        if (!item.isDirectory) menu.getMenu().add("Open / Edit");
        menu.getMenu().add("Rename");
        menu.getMenu().add("Copy");
        if (clipboardCopyFile != null) menu.getMenu().add("Paste Here");
        menu.getMenu().add("Properties");
        menu.getMenu().add("Delete");
        menu.setOnMenuItemClickListener(m -> {
            String t = m.getTitle().toString();
            File f = new File(item.absolutePath);
            if ("Open / Edit".equals(t)) {
                if (isImageExt(item.extension)) showImagePreview(f);
                else {
                    Intent i = new Intent(requireContext(), CodeEditorActivity.class);
                    i.putExtra("project_id", activeProject.id);
                    i.putExtra("file_path", item.absolutePath);
                    startActivity(i);
                }
            } else if ("Rename".equals(t)) {
                showRenameDialog(f);
            } else if ("Copy".equals(t)) {
                clipboardCopyFile = f;
                Toast.makeText(requireContext(), "Copied " + f.getName(), Toast.LENGTH_SHORT).show();
            } else if ("Paste Here".equals(t) && clipboardCopyFile != null) {
                try {
                    File dest = new File(currentDir, "copy_" + clipboardCopyFile.getName());
                    fileManager.copyRecursive(clipboardCopyFile, dest);
                    refreshFiles();
                } catch (Exception e) {
                    Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            } else if ("Properties".equals(t)) {
                SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
                new AlertDialog.Builder(requireContext())
                        .setTitle(item.name)
                        .setMessage("Path: " + item.relativePath + "\nSize: " + FileManager.formatSize(item.sizeBytes)
                                + "\nModified: " + df.format(new Date(item.lastModified)))
                        .setPositiveButton("OK", null)
                        .show();
            } else if ("Delete".equals(t)) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Delete " + item.name + "?")
                        .setPositiveButton("Delete", (d, w) -> {
                            fileManager.deleteRecursive(f);
                            refreshFiles();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
            return true;
        });
        menu.show();
    }

    private void showCreateDialog(boolean folder) {
        if (currentDir == null) return;
        EditText et = new EditText(requireContext());
        et.setHint(folder ? "Folder name (e.g. assets)" : "File name (e.g. page2.html)");
        new AlertDialog.Builder(requireContext())
                .setTitle(folder ? "Create Folder" : "Create File")
                .setView(et)
                .setPositiveButton("Create", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) return;
                    try {
                        if (folder) fileManager.createFolder(currentDir, name);
                        else fileManager.createFile(currentDir, name, "");
                        refreshFiles();
                    } catch (Exception e) {
                        Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showRenameDialog(File file) {
        EditText et = new EditText(requireContext());
        et.setText(file.getName());
        new AlertDialog.Builder(requireContext())
                .setTitle("Rename")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        fileManager.renameFile(file, et.getText().toString().trim());
                        refreshFiles();
                    } catch (Exception e) {
                        Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showImagePreview(File imageFile) {
        ImageView iv = new ImageView(requireContext());
        iv.setPadding(24, 24, 24, 24);
        iv.setAdjustViewBounds(true);
        Bitmap bmp = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
        iv.setImageBitmap(bmp);
        new AlertDialog.Builder(requireContext())
                .setTitle(imageFile.getName())
                .setView(iv)
                .setPositiveButton("Close", null)
                .show();
    }

    private boolean isImageExt(String ext) {
        return "png".equals(ext) || "jpg".equals(ext) || "jpeg".equals(ext) || "webp".equals(ext) || "gif".equals(ext);
    }
}
