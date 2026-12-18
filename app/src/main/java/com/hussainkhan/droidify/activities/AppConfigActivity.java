package com.hussainkhan.droidify.activities;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.ArrayAdapter;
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

import com.example.R;
import com.example.databinding.ActivityAppConfigBinding;
import com.hussainkhan.droidify.adapters.ChecklistAdapter;
import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.BuildRecord;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.KeystoreInfo;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.ValidationUtils;

import java.io.File;
import java.util.List;

public class AppConfigActivity extends AppCompatActivity {

    private ActivityAppConfigBinding binding;
    private ProjectManager projectManager;
    private ProjectDatabase db;
    private FileManager fileManager;
    private DroidifyProject project;

    private final ActivityResultLauncher<PickVisualMediaRequest> iconPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null && project != null) {
                    try {
                        File dst = new File(project.projectDirPath, "app_icon.png");
                        fileManager.copyUriToFile(uri, dst);
                        Bitmap bmp = BitmapFactory.decodeFile(dst.getAbsolutePath());
                        if (bmp != null) {
                            project.iconPath = dst.getAbsolutePath();
                            binding.ivConfigIcon.setPadding(0, 0, 0, 0);
                            binding.ivConfigIcon.setImageBitmap(bmp);
                            projectManager.updateProject(project);
                            refreshChecklist();
                            Toast.makeText(this, "App icon updated.", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Failed to load icon: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityAppConfigBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        projectManager = new ProjectManager(this);
        db = ProjectDatabase.getInstance(this);
        fileManager = new FileManager(this);

        binding.toolbarAppConfig.setNavigationOnClickListener(v -> finish());

        String projectId = getIntent().getStringExtra("project_id");
        project = projectManager.getProjectById(projectId);
        if (project == null) {
            List<DroidifyProject> all = projectManager.getAllProjects();
            if (!all.isEmpty()) project = all.get(0);
        }
        if (project == null) {
            Toast.makeText(this, "Create a project first to configure app settings.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String[] orientations = {"portrait", "landscape", "auto"};
        binding.spinnerCfgOrientation.setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, orientations));

        String[] themes = {"light", "dark", "system"};
        binding.spinnerCfgTheme.setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, themes));

        binding.rvConfigChecklist.setLayoutManager(new LinearLayoutManager(this));

        bindProjectValues();

        binding.btnPickConfigIcon.setOnClickListener(v -> iconPicker.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()
        ));

        binding.btnSaveAppConfig.setOnClickListener(v -> saveConfiguration());
    }

    private void bindProjectValues() {
        binding.etCfgAppName.setText(project.name);
        binding.etCfgPackage.setText(project.packageName);
        binding.etCfgVerName.setText(project.versionName);
        binding.etCfgVerCode.setText(String.valueOf(project.versionCode));
        binding.etCfgMinSdk.setText(String.valueOf(project.minSdk));
        binding.etCfgTargetSdk.setText(String.valueOf(project.targetSdk));
        binding.etCfgStatusColor.setText(project.statusBarColor);
        binding.etCfgNavColor.setText(project.navigationBarColor);
        binding.etCfgSplashColor.setText(project.splashColor);

        if ("landscape".equalsIgnoreCase(project.orientation)) {
            binding.spinnerCfgOrientation.setSelection(1);
        } else if ("auto".equalsIgnoreCase(project.orientation)) {
            binding.spinnerCfgOrientation.setSelection(2);
        } else {
            binding.spinnerCfgOrientation.setSelection(0);
        }

        if ("dark".equalsIgnoreCase(project.themeMode)) {
            binding.spinnerCfgTheme.setSelection(1);
        } else if ("system".equalsIgnoreCase(project.themeMode)) {
            binding.spinnerCfgTheme.setSelection(2);
        } else {
            binding.spinnerCfgTheme.setSelection(0);
        }

        binding.swCfgSplash.setChecked(project.splashEnabled);
        binding.swCfgFullscreen.setChecked(project.fullscreen);
        binding.swCfgEdgeToEdge.setChecked(project.edgeToEdge);
        binding.swCfgHwAccel.setChecked(project.hardwareAccelerated);
        binding.swCfgJs.setChecked(project.jsEnabled);
        binding.swCfgDom.setChecked(project.domStorageEnabled);
        binding.swCfgZoom.setChecked(project.zoomEnabled);
        binding.swCfgBackNav.setChecked(project.backNavigation);
        binding.swCfgExtBrowser.setChecked(project.externalBrowser);

        if (project.iconPath != null && !project.iconPath.isEmpty()) {
            File iconFile = new File(project.iconPath);
            if (iconFile.exists()) {
                Bitmap bmp = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
                if (bmp != null) {
                    binding.ivConfigIcon.setPadding(0, 0, 0, 0);
                    binding.ivConfigIcon.setImageBitmap(bmp);
                }
            }
        }

        refreshChecklist();
    }

    private void saveConfiguration() {
        String name = textOf(binding.etCfgAppName);
        String pkg = textOf(binding.etCfgPackage);
        String verName = textOf(binding.etCfgVerName);
        if (name.isEmpty()) {
            binding.etCfgAppName.setError("Required");
            return;
        }
        if (!ValidationUtils.isValidPackageName(pkg)) {
            binding.etCfgPackage.setError(getString(R.string.error_invalid_package));
            return;
        }

        project.name = name;
        project.packageName = pkg;
        project.versionName = verName.isEmpty() ? "1.0.0" : verName;
        project.versionCode = parseIntBounded(textOf(binding.etCfgVerCode), 1, 1, 99999999);
        project.minSdk = parseIntBounded(textOf(binding.etCfgMinSdk), 24, 21, 36);
        project.targetSdk = parseIntBounded(textOf(binding.etCfgTargetSdk), 36, project.minSdk, 36);

        String sc = textOf(binding.etCfgStatusColor);
        if (isHexColor(sc)) project.statusBarColor = sc;
        String nc = textOf(binding.etCfgNavColor);
        if (isHexColor(nc)) project.navigationBarColor = nc;
        String spc = textOf(binding.etCfgSplashColor);
        if (isHexColor(spc)) project.splashColor = spc;

        project.orientation = String.valueOf(binding.spinnerCfgOrientation.getSelectedItem());
        project.themeMode = String.valueOf(binding.spinnerCfgTheme.getSelectedItem());
        project.splashEnabled = binding.swCfgSplash.isChecked();
        project.fullscreen = binding.swCfgFullscreen.isChecked();
        project.edgeToEdge = binding.swCfgEdgeToEdge.isChecked();
        project.hardwareAccelerated = binding.swCfgHwAccel.isChecked();
        project.jsEnabled = binding.swCfgJs.isChecked();
        project.domStorageEnabled = binding.swCfgDom.isChecked();
        project.zoomEnabled = binding.swCfgZoom.isChecked();
        project.backNavigation = binding.swCfgBackNav.isChecked();
        project.externalBrowser = binding.swCfgExtBrowser.isChecked();

        projectManager.updateProject(project);
        refreshChecklist();
        Toast.makeText(this, "App configuration saved.", Toast.LENGTH_SHORT).show();
    }

    private void refreshChecklist() {
        KeystoreInfo ks = db.getKeystoreById(project.keystoreId);
        boolean hasAab = false;
        for (BuildRecord b : db.getAllBuilds()) {
            if (project.id.equals(b.projectId) && b.isAab() && "SUCCESS".equals(b.status)) {
                hasAab = true;
                break;
            }
        }
        List<ValidationUtils.ChecklistItem> items =
                ValidationUtils.evaluatePlayReadiness(project, ks, hasAab);
        binding.rvConfigChecklist.setAdapter(new ChecklistAdapter(items));
    }

    private boolean isHexColor(String c) {
        return c != null && c.matches("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$");
    }

    private int parseIntBounded(String val, int fallback, int min, int max) {
        try {
            int n = Integer.parseInt(val);
            return Math.max(min, Math.min(max, n));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String textOf(android.widget.EditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
