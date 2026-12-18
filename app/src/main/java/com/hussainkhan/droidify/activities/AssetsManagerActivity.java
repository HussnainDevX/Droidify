package com.hussainkhan.droidify.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.databinding.ActivityAssetsManagerBinding;
import com.hussainkhan.droidify.adapters.FileAdapter;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.storage.FileManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class AssetsManagerActivity extends AppCompatActivity {

    private ActivityAssetsManagerBinding binding;
    private ProjectManager projectManager;
    private FileManager fileManager;
    private List<DroidifyProject> projects = new ArrayList<>();
    private DroidifyProject currentProject;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    importUrisIntoAssets(uris);
                }
            });

    private final ActivityResultLauncher<String[]> anyAssetPicker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    importUrisIntoAssets(uris);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityAssetsManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        projectManager = new ProjectManager(this);
        fileManager = new FileManager(this);

        binding.toolbarAssets.setNavigationOnClickListener(v -> finish());
        binding.rvAssets.setLayoutManager(new LinearLayoutManager(this));

        projects = projectManager.getAllProjects();
        if (projects.isEmpty()) {
            Toast.makeText(this, "Create a project first to manage assets.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, CreateProjectActivity.class));
            finish();
            return;
        }

        List<String> names = new ArrayList<>();
        for (DroidifyProject p : projects) {
            names.add(p.name + " (" + p.packageName + ")");
        }
        binding.spinnerAssetProject.setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));

        String requestedId = getIntent().getStringExtra("project_id");
        if (requestedId != null) {
            for (int i = 0; i < projects.size(); i++) {
                if (requestedId.equals(projects.get(i).id)) {
                    binding.spinnerAssetProject.setSelection(i);
                    break;
                }
            }
        }

        binding.spinnerAssetProject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                currentProject = projects.get(pos);
                loadAssetsList();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        binding.btnImportPhotoAsset.setOnClickListener(v -> photoPicker.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()
        ));

        binding.btnImportAnyAsset.setOnClickListener(v ->
                anyAssetPicker.launch(new String[]{"*/*"}));

        currentProject = projects.get(Math.max(0, binding.spinnerAssetProject.getSelectedItemPosition()));
        loadAssetsList();
    }

    private void importUrisIntoAssets(List<Uri> uris) {
        if (currentProject == null) return;
        File assetsDir = new File(fileManager.getWebRoot(currentProject.projectDirPath), "assets");
        if (!assetsDir.exists()) assetsDir.mkdirs();

        int count = 0;
        for (Uri uri : uris) {
            try {
                String name = queryDisplayName(uri);
                if (name == null || name.trim().isEmpty()) {
                    name = "asset_" + System.currentTimeMillis();
                }
                File target = fileManager.resolveSafeChild(assetsDir, name);
                fileManager.copyUriToFile(uri, target);
                count++;
            } catch (Exception ignored) {
            }
        }
        loadAssetsList();
        Toast.makeText(this, "Imported " + count + " asset(s) into assets/.", Toast.LENGTH_SHORT).show();
    }

    private void loadAssetsList() {
        if (currentProject == null) return;
        File wwwDir = fileManager.getWebRoot(currentProject.projectDirPath);
        File assetsDir = new File(wwwDir, "assets");
        if (!assetsDir.exists()) assetsDir.mkdirs();

        List<ProjectFileItem> allFiles = fileManager.listAllFilesFlat(wwwDir);
        List<ProjectFileItem> assetItems = new ArrayList<>();
        for (ProjectFileItem item : allFiles) {
            String ext = item.extension;
            if (!"html".equals(ext) && !"htm".equals(ext) && !"css".equals(ext) && !"js".equals(ext)) {
                assetItems.add(item);
            } else if (item.relativePath.startsWith("assets/")) {
                assetItems.add(item);
            }
        }

        binding.rvAssets.setAdapter(new FileAdapter(assetItems, new FileAdapter.OnFileClickListener() {
            @Override
            public void onFileClick(ProjectFileItem item) {
                previewAsset(item);
            }

            @Override
            public void onFileOptions(ProjectFileItem item, View anchor) {
                showAssetOptions(item, anchor);
            }
        }));
    }

    private void previewAsset(ProjectFileItem item) {
        if ("png".equals(item.extension) || "jpg".equals(item.extension)
                || "jpeg".equals(item.extension) || "webp".equals(item.extension)) {
            Bitmap bmp = BitmapFactory.decodeFile(item.absolutePath);
            if (bmp != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(bmp);
                iv.setAdjustViewBounds(true);
                iv.setPadding(32, 32, 32, 32);
                new AlertDialog.Builder(this)
                        .setTitle(item.relativePath)
                        .setView(iv)
                        .setPositiveButton("Close", null)
                        .show();
                return;
            }
        }
        Toast.makeText(this, item.relativePath + " (" + FileManager.formatSize(item.sizeBytes) + ")", Toast.LENGTH_SHORT).show();
    }

    private void showAssetOptions(ProjectFileItem item, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Rename");
        menu.getMenu().add("Delete");
        menu.setOnMenuItemClickListener(m -> {
            String title = m.getTitle().toString();
            if ("Rename".equals(title)) {
                EditText et = new EditText(this);
                et.setText(item.name);
                new AlertDialog.Builder(this)
                        .setTitle("Rename Asset")
                        .setView(et)
                        .setPositiveButton("Save", (d, w) -> {
                            try {
                                String nn = et.getText() == null ? "" : et.getText().toString().trim();
                                if (!nn.isEmpty()) {
                                    fileManager.renameFile(new File(item.absolutePath), nn);
                                    loadAssetsList();
                                }
                            } catch (Exception e) {
                                Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            } else if ("Delete".equals(title)) {
                fileManager.deleteRecursive(new File(item.absolutePath));
                loadAssetsList();
            }
            return true;
        });
        menu.show();
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) {
        }
        return uri.getLastPathSegment();
    }
}
