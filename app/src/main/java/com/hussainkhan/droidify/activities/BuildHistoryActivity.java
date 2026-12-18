package com.hussainkhan.droidify.activities;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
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
import com.example.databinding.ActivityBuildHistoryBinding;
import com.hussainkhan.droidify.adapters.BuildHistoryAdapter;
import com.hussainkhan.droidify.database.ProjectDatabase;
import com.hussainkhan.droidify.models.BuildRecord;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.IntentUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class BuildHistoryActivity extends AppCompatActivity {

    private ActivityBuildHistoryBinding binding;
    private ProjectDatabase db;
    private FileManager fileManager;
    private String currentFilter = "ALL";
    private File pendingExportFile;

    private final ActivityResultLauncher<String> exportSafLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/octet-stream"), uri -> {
                if (uri != null && pendingExportFile != null && pendingExportFile.exists()) {
                    try {
                        fileManager.copyFileToUri(pendingExportFile, uri);
                        Toast.makeText(this, "Exported " + pendingExportFile.getName(), Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Export error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityBuildHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, sys.top, 0, sys.bottom);
            return insets;
        });

        db = ProjectDatabase.getInstance(this);
        fileManager = new FileManager(this);

        binding.toolbarHistory.setNavigationOnClickListener(v -> finish());
        binding.rvBuildHistory.setLayoutManager(new LinearLayoutManager(this));

        binding.chipGroupHistoryFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipHistApk)) currentFilter = "APK";
            else if (checkedIds.contains(R.id.chipHistAab)) currentFilter = "AAB";
            else currentFilter = "ALL";
            loadHistory();
        });

        loadHistory();
    }

    private void loadHistory() {
        List<BuildRecord> all = db.getAllBuilds();
        List<BuildRecord> filtered = new ArrayList<>();
        for (BuildRecord b : all) {
            if ("APK".equals(currentFilter) && !b.isApk()) continue;
            if ("AAB".equals(currentFilter) && !b.isAab()) continue;
            filtered.add(b);
        }

        boolean empty = filtered.isEmpty();
        binding.tvEmptyHistory.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.rvBuildHistory.setVisibility(empty ? View.GONE : View.VISIBLE);

        binding.rvBuildHistory.setAdapter(new BuildHistoryAdapter(filtered, new BuildHistoryAdapter.ActionListener() {
            @Override
            public void onInstall(BuildRecord record) {
                if (record.outputPath == null) return;
                IntentUtils.installApk(BuildHistoryActivity.this, new File(record.outputPath));
            }

            @Override
            public void onShare(BuildRecord record) {
                if (record.outputPath == null) return;
                String mime = record.isAab() ? "application/octet-stream" : "application/vnd.android.package-archive";
                IntentUtils.shareArtifact(BuildHistoryActivity.this, new File(record.outputPath), mime);
            }

            @Override
            public void onExport(BuildRecord record) {
                if (record.outputPath == null) return;
                File f = new File(record.outputPath);
                if (!f.exists()) {
                    Toast.makeText(BuildHistoryActivity.this, "Artifact file no longer exists.", Toast.LENGTH_SHORT).show();
                    return;
                }
                pendingExportFile = f;
                exportSafLauncher.launch(f.getName());
            }

            @Override
            public void onViewLogs(BuildRecord record) {
                new AlertDialog.Builder(BuildHistoryActivity.this)
                        .setTitle(record.projectName + " Build Logs")
                        .setMessage(record.logText == null || record.logText.isEmpty() ? "No logs recorded." : record.logText)
                        .setPositiveButton("Close", null)
                        .show();
            }

            @Override
            public void onDelete(BuildRecord record) {
                new AlertDialog.Builder(BuildHistoryActivity.this)
                        .setTitle("Delete Build Record?")
                        .setMessage("Remove '" + record.outputFilename + "' from build history?")
                        .setPositiveButton("Delete", (d, w) -> {
                            if (record.outputPath != null) {
                                new File(record.outputPath).delete();
                            }
                            db.deleteBuild(record.id);
                            loadHistory();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        }));
    }
}
