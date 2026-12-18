package com.hussainkhan.droidify.activities;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.R;
import com.example.databinding.ActivityPermissionManagerBinding;
import com.hussainkhan.droidify.DroidifyApp;
import com.hussainkhan.droidify.adapters.PermissionAdapter;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.PermissionItem;
import com.hussainkhan.droidify.permissions.PermissionManager;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PermissionManagerActivity extends AppCompatActivity {

    private ActivityPermissionManagerBinding binding;
    private ProjectManager projectManager;
    private DroidifyProject project;
    private final Set<String> selectedKeys = new LinkedHashSet<>();
    private String currentCategory = "All";
    private PermissionItem pendingRuntimeItem;

    private final ActivityResultLauncher<String[]> runtimeLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), res -> {
                if (pendingRuntimeItem != null && pendingRuntimeItem.manifestPermissions.length > 0) {
                    String first = pendingRuntimeItem.manifestPermissions[0];
                    boolean granted = PermissionManager.isPermissionGranted(this, first);
                    if (!granted && PermissionManager.isPermanentlyDenied(this, first, true)) {
                        new AlertDialog.Builder(this)
                                .setTitle("Permission Permanently Denied")
                                .setMessage("Please enable this permission in Android App Settings to test it inside Droidify.")
                                .setPositiveButton("Open Settings", (d, w) -> PermissionManager.openAppSettings(this))
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                }
                renderList();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityPermissionManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        projectManager = new ProjectManager(this);
        project = projectManager.getProjectById(getIntent().getStringExtra("project_id"));
        if (project == null) {
            List<DroidifyProject> all = projectManager.getAllProjects();
            if (!all.isEmpty()) project = all.get(0);
        }
        if (project == null) {
            Toast.makeText(this, "Create a project first.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        selectedKeys.addAll(project.selectedPermissions);
        binding.toolbarPermissions.setNavigationOnClickListener(v -> finish());
        binding.rvPermissions.setLayoutManager(new LinearLayoutManager(this));

        binding.chipGroupPermCat.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipCatCamera)) currentCategory = "Camera";
            else if (checkedIds.contains(R.id.chipCatMic)) currentCategory = "Microphone";
            else if (checkedIds.contains(R.id.chipCatLocation)) currentCategory = "Location";
            else if (checkedIds.contains(R.id.chipCatNetwork)) currentCategory = "Network";
            else if (checkedIds.contains(R.id.chipCatFirebase)) currentCategory = "Firebase";
            else if (checkedIds.contains(R.id.chipCatOther)) currentCategory = "Other Features";
            else currentCategory = "All";
            renderList();
        });

        binding.btnSavePermissions.setOnClickListener(v -> {
            project.selectedPermissions.clear();
            project.selectedPermissions.addAll(selectedKeys);
            projectManager.updateProject(project);
            Toast.makeText(this, "Permissions saved to " + project.name, Toast.LENGTH_SHORT).show();
            finish();
        });

        renderList();
        updateSummary();
    }

    private void renderList() {
        List<PermissionItem> catalog = PermissionManager.getCatalog();
        List<PermissionItem> filtered = new ArrayList<>();
        for (PermissionItem item : catalog) {
            if ("All".equals(currentCategory) || currentCategory.equals(item.category)) {
                filtered.add(item);
            }
        }
        binding.rvPermissions.setAdapter(new PermissionAdapter(filtered, selectedKeys, new PermissionAdapter.Listener() {
            @Override
            public void onToggle(PermissionItem item, boolean enabled) {
                updateSummary();
            }

            @Override
            public void onRequestRuntime(PermissionItem item) {
                pendingRuntimeItem = item;
                if (item.manifestPermissions.length > 0) {
                    SharedPreferences prefs = getSharedPreferences(DroidifyApp.PREFS_NAME, MODE_PRIVATE);
                    prefs.edit().putBoolean("asked_" + item.manifestPermissions[0], true).apply();
                    runtimeLauncher.launch(item.manifestPermissions);
                }
            }
        }));
    }

    private void updateSummary() {
        List<String> keys = new ArrayList<>(selectedKeys);
        binding.tvPermSummary.setText(keys.size() + " permissions enabled — only selected permissions are compiled");
        binding.tvManifestPreview.setText(PermissionManager.generateManifestSnippet(keys));
    }
}
