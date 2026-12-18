package com.hussainkhan.droidify.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.ScrollingMovementMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.R;
import com.example.databinding.ActivityBuildCenterBinding;
import com.hussainkhan.droidify.builders.BuildManager;
import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.BuildRecord;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.KeystoreInfo;
import com.hussainkhan.droidify.signing.KeystoreManager;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.IntentUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class BuildCenterActivity extends AppCompatActivity {

    private ActivityBuildCenterBinding binding;
    private ProjectManager projectManager;
    private ProjectDatabase db;
    private KeystoreManager keystoreManager;
    private FileManager fileManager;
    private BuildManager buildManager;

    private List<DroidifyProject> projects = new ArrayList<>();
    private List<KeystoreInfo> keystores = new ArrayList<>();
    private boolean isAabMode = false;
    private boolean isBuilding = false;
    private AtomicBoolean activeCancelToken;
    private File lastBuiltFile;
    private File pendingSafSourceFile;

    private final ActivityResultLauncher<String> safSaveArtifact =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/octet-stream"), uri -> {
                if (uri != null && pendingSafSourceFile != null && pendingSafSourceFile.exists()) {
                    try {
                        fileManager.copyFileToUri(pendingSafSourceFile, uri);
                        Toast.makeText(this, "Exported " + pendingSafSourceFile.getName(), Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityBuildCenterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        projectManager = new ProjectManager(this);
        db = ProjectDatabase.getInstance(this);
        keystoreManager = new KeystoreManager(this);
        fileManager = new FileManager(this);
        buildManager = new BuildManager(this);

        binding.toolbarBuildCenter.setNavigationOnClickListener(v -> finish());
        binding.tvBuildConsole.setMovementMethod(new ScrollingMovementMethod());

        String initialMode = getIntent().getStringExtra("mode");
        isAabMode = "AAB".equalsIgnoreCase(initialMode);
        updateFormatSelection();

        binding.cardSelectApk.setOnClickListener(v -> {
            if (!isBuilding) {
                isAabMode = false;
                updateFormatSelection();
            }
        });
        binding.cardSelectAab.setOnClickListener(v -> {
            if (!isBuilding) {
                isAabMode = true;
                updateFormatSelection();
            }
        });

        binding.btnManageKeysShortcut.setOnClickListener(v ->
                startActivity(new Intent(this, SigningManagerActivity.class)));

        binding.btnStartBuild.setOnClickListener(v -> initiateBuild());
        binding.btnCancelBuild.setOnClickListener(v -> {
            if (activeCancelToken != null) {
                activeCancelToken.set(true);
                binding.btnCancelBuild.setEnabled(false);
                appendConsole("[WARN] Cancelling build...");
            }
        });

        binding.btnOutInstall.setOnClickListener(v -> {
            if (lastBuiltFile != null) {
                IntentUtils.installApk(this, lastBuiltFile);
            }
        });
        binding.btnOutSaveSaf.setOnClickListener(v -> {
            if (lastBuiltFile != null && lastBuiltFile.exists()) {
                pendingSafSourceFile = lastBuiltFile;
                safSaveArtifact.launch(lastBuiltFile.getName());
            }
        });
        binding.btnOutShare.setOnClickListener(v -> {
            if (lastBuiltFile != null && lastBuiltFile.exists()) {
                String mime = lastBuiltFile.getName().endsWith(".aab")
                        ? "application/octet-stream"
                        : "application/vnd.android.package-archive";
                IntentUtils.shareArtifact(this, lastBuiltFile, mime);
            }
        });

        binding.spinnerBuildProject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (pos >= 0 && pos < projects.size()) {
                    selectProjectKeystore(projects.get(pos));
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadProjectsAndKeystores();
    }

    private void reloadProjectsAndKeystores() {
        projects = projectManager.getAllProjects();
        List<String> pNames = new ArrayList<>();
        for (DroidifyProject p : projects) {
            pNames.add(p.name + " (" + p.packageName + ")");
        }
        if (pNames.isEmpty()) {
            pNames.add("No projects — Create one first");
        }
        binding.spinnerBuildProject.setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, pNames));

        String requestedProjectId = getIntent().getStringExtra("project_id");
        if (requestedProjectId != null) {
            for (int i = 0; i < projects.size(); i++) {
                if (requestedProjectId.equals(projects.get(i).id)) {
                    binding.spinnerBuildProject.setSelection(i);
                    break;
                }
            }
        }

        keystores = db.getAllKeystores();
        List<String> kNames = new ArrayList<>();
        for (KeystoreInfo k : keystores) {
            kNames.add(k.name + " [" + k.alias + "]");
        }
        if (kNames.isEmpty()) {
            kNames.add("No Release Keystore (Create in Signing Manager)");
        }
        binding.spinnerBuildKeystore.setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, kNames));

        if (!projects.isEmpty()) {
            int sel = binding.spinnerBuildProject.getSelectedItemPosition();
            if (sel >= 0 && sel < projects.size()) {
                selectProjectKeystore(projects.get(sel));
            }
        }
    }

    private void selectProjectKeystore(DroidifyProject project) {
        if (project == null || project.keystoreId == null || project.keystoreId.isEmpty()) return;
        for (int i = 0; i < keystores.size(); i++) {
            if (project.keystoreId.equals(keystores.get(i).id)) {
                binding.spinnerBuildKeystore.setSelection(i);
                return;
            }
        }
    }

    private void updateFormatSelection() {
        int primary = ContextCompat.getColor(this, R.color.droidify_primary);
        int surface = ContextCompat.getColor(this, R.color.droidify_surface);
        int textPrimary = ContextCompat.getColor(this, R.color.droidify_text_primary);
        int textSecondary = ContextCompat.getColor(this, R.color.droidify_text_secondary);
        int white = ContextCompat.getColor(this, R.color.white);
        int outline = ContextCompat.getColor(this, R.color.droidify_outline);

        ImageView ivApk = (ImageView) ((ViewGroup) binding.cardSelectApk.getChildAt(0)).getChildAt(0);

        if (!isAabMode) {
            binding.cardSelectApk.setCardBackgroundColor(primary);
            binding.cardSelectApk.setStrokeWidth(0);
            ivApk.setImageTintList(ColorStateList.valueOf(white));
            binding.tvCardApkTitle.setTextColor(white);
            binding.tvCardApkSub.setTextColor(0xCCFFFFFF);

            binding.cardSelectAab.setCardBackgroundColor(surface);
            binding.cardSelectAab.setStrokeWidth(2);
            binding.cardSelectAab.setStrokeColor(outline);
            binding.ivCardAab.setImageTintList(ColorStateList.valueOf(primary));
            binding.tvCardAabTitle.setTextColor(textPrimary);
            binding.tvCardAabSub.setTextColor(textSecondary);

            binding.chipGroupApkVariant.setVisibility(View.VISIBLE);
            binding.swAlsoUniversalApk.setVisibility(View.GONE);
        } else {
            binding.cardSelectAab.setCardBackgroundColor(primary);
            binding.cardSelectAab.setStrokeWidth(0);
            binding.ivCardAab.setImageTintList(ColorStateList.valueOf(white));
            binding.tvCardAabTitle.setTextColor(white);
            binding.tvCardAabSub.setTextColor(0xCCFFFFFF);

            binding.cardSelectApk.setCardBackgroundColor(surface);
            binding.cardSelectApk.setStrokeWidth(2);
            binding.cardSelectApk.setStrokeColor(outline);
            ivApk.setImageTintList(ColorStateList.valueOf(primary));
            binding.tvCardApkTitle.setTextColor(textPrimary);
            binding.tvCardApkSub.setTextColor(textSecondary);

            binding.chipGroupApkVariant.setVisibility(View.GONE);
            binding.swAlsoUniversalApk.setVisibility(View.VISIBLE);
        }
    }

    private void initiateBuild() {
        if (isBuilding) return;
        if (projects.isEmpty()) {
            Toast.makeText(this, "Create or import a project first.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, CreateProjectActivity.class));
            return;
        }
        int pIdx = binding.spinnerBuildProject.getSelectedItemPosition();
        if (pIdx < 0 || pIdx >= projects.size()) return;
        DroidifyProject project = projects.get(pIdx);

        String buildType;
        if (isAabMode) {
            buildType = "AAB_RELEASE";
        } else {
            int checked = binding.chipGroupApkVariant.getCheckedChipId();
            if (checked == R.id.chipDebugApk) buildType = "APK_DEBUG";
            else if (checked == R.id.chipReleaseApk) buildType = "APK_RELEASE";
            else buildType = "APK_SIGNED";
        }

        KeystoreInfo selectedKs = null;
        if (!"APK_DEBUG".equals(buildType)) {
            if (keystores.isEmpty()) {
                new AlertDialog.Builder(this)
                        .setTitle("Release Keystore Required")
                        .setMessage("Release APK and Play Store AAB builds require a signing keystore. Create one now in Signing Manager?")
                        .setPositiveButton("Open Signing Manager", (d, w) ->
                                startActivity(new Intent(this, SigningManagerActivity.class)))
                        .setNegativeButton("Use Debug APK", (d, w) -> {
                            isAabMode = false;
                            updateFormatSelection();
                            binding.chipDebugApk.setChecked(true);
                        })
                        .show();
                return;
            }
            int kIdx = binding.spinnerBuildKeystore.getSelectedItemPosition();
            selectedKs = (kIdx >= 0 && kIdx < keystores.size()) ? keystores.get(kIdx) : keystores.get(0);

            if (!keystoreManager.hasSavedCredentials(selectedKs.id)) {
                promptForSigningPasswords(project, buildType, selectedKs);
                return;
            }
        }

        executeBuild(project, buildType, selectedKs, null, null);
    }

    private void promptForSigningPasswords(DroidifyProject project, String buildType, KeystoreInfo ks) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        EditText etStore = new EditText(this);
        etStore.setHint("Keystore Password");
        etStore.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etStore);

        EditText etKey = new EditText(this);
        etKey.setHint("Key Password (leave blank if same)");
        etKey.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(etKey);

        new AlertDialog.Builder(this)
                .setTitle("Unlock Keystore '" + ks.name + "'")
                .setView(layout)
                .setPositiveButton("Sign & Build", (d, w) -> {
                    String sp = etStore.getText() == null ? "" : etStore.getText().toString();
                    String kp = etKey.getText() == null ? "" : etKey.getText().toString();
                    if (kp.isEmpty()) kp = sp;
                    executeBuild(project, buildType, ks, sp.toCharArray(), kp.toCharArray());
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void executeBuild(DroidifyProject project,
                              String buildType,
                              KeystoreInfo ks,
                              char[] storePass,
                              char[] keyPass) {
        isBuilding = true;
        lastBuiltFile = null;
        binding.cardBuildOutput.setVisibility(View.GONE);
        binding.btnStartBuild.setEnabled(false);
        binding.btnCancelBuild.setVisibility(View.VISIBLE);
        binding.btnCancelBuild.setEnabled(true);
        binding.progressBuild.setProgress(0);
        binding.tvBuildPercent.setText("0%");
        binding.tvBuildConsole.setText("");

        boolean optimize = binding.swOptimizeAssets.isChecked();
        boolean alsoUniversal = isAabMode && binding.swAlsoUniversalApk.isChecked();

        activeCancelToken = buildManager.startBuild(
                project, buildType, ks, storePass, keyPass, optimize, alsoUniversal,
                new BuildManager.BuildListener() {
                    @Override
                    public void onStageChanged(int stageIndex, String stageName, int progressPercent) {
                        binding.tvBuildStage.setText(stageName);
                        binding.tvBuildPercent.setText(progressPercent + "%");
                        binding.progressBuild.setProgress(progressPercent, true);
                    }

                    @Override
                    public void onLogLine(String line) {
                        appendConsole(line);
                    }

                    @Override
                    public void onBuildFinished(BuildRecord record, File extraUniversalApk) {
                        isBuilding = false;
                        binding.btnStartBuild.setEnabled(true);
                        binding.btnCancelBuild.setVisibility(View.GONE);

                        if ("SUCCESS".equals(record.status)) {
                            lastBuiltFile = new File(record.outputPath);
                            binding.cardBuildOutput.setVisibility(View.VISIBLE);
                            StringBuilder meta = new StringBuilder();
                            meta.append(record.outputFilename)
                                    .append("\nSize: ").append(FileManager.formatSize(record.fileSizeBytes))
                                    .append(" • Time: ").append(record.durationMs).append(" ms")
                                    .append("\nAlias: ").append(record.signedAlias);
                            if (extraUniversalApk != null && extraUniversalApk.exists()) {
                                meta.append("\nCompanion Test APK: ").append(extraUniversalApk.getName());
                            }
                            binding.tvOutputMeta.setText(meta.toString());
                            binding.btnOutInstall.setVisibility(record.isApk() ? View.VISIBLE : View.GONE);
                        } else if ("CANCELLED".equals(record.status)) {
                            binding.tvBuildStage.setText("Build Cancelled");
                        } else {
                            binding.tvBuildStage.setText("Build Failed");
                        }
                    }
                });
    }

    private void appendConsole(String line) {
        String existing = binding.tvBuildConsole.getText().toString();
        if (existing.isEmpty()) {
            binding.tvBuildConsole.setText(line);
        } else {
            binding.tvBuildConsole.append("\n" + line);
        }
    }
}
