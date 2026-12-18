package com.hussainkhan.droidify.activities;

import android.content.Intent;
import android.net.Uri;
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

import com.example.databinding.ActivityImportProjectBinding;
import com.hussainkhan.droidify.managers.HTMLImporter;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.ValidationUtils;

import java.io.File;
import java.util.List;

public class ImportProjectActivity extends AppCompatActivity {

    private ActivityImportProjectBinding binding;
    private HTMLImporter importer;
    private DroidifyProject importedProject;

    private final ActivityResultLauncher<String[]> zipPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::handleZipUri);

    private final ActivityResultLauncher<Uri> folderPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::handleFolderUri);

    private final ActivityResultLauncher<String[]> multiFilePicker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), this::handleMultiFiles);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityImportProjectBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        importer = new HTMLImporter(this);
        binding.toolbarImport.setNavigationOnClickListener(v -> finish());

        binding.btnPickZip.setOnClickListener(v -> {
            if (validateInputs()) zipPicker.launch(new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        });

        binding.btnPickFolder.setOnClickListener(v -> {
            if (validateInputs()) folderPicker.launch(null);
        });

        binding.btnPickFiles.setOnClickListener(v -> {
            if (validateInputs()) multiFilePicker.launch(new String[]{"*/*"});
        });

        binding.btnOpenImportedEditor.setOnClickListener(v -> {
            if (importedProject != null) {
                Intent i = new Intent(this, CodeEditorActivity.class);
                i.putExtra("project_id", importedProject.id);
                startActivity(i);
                finish();
            }
        });
    }

    private boolean validateInputs() {
        String name = textOf(binding.etImportName);
        String pkg = textOf(binding.etImportPackage);
        if (name.isEmpty()) {
            binding.etImportName.setError("Enter project name");
            return false;
        }
        if (!ValidationUtils.isValidPackageName(pkg)) {
            binding.etImportPackage.setError("Enter valid package ID");
            return false;
        }
        return true;
    }

    private void handleZipUri(Uri uri) {
        if (uri == null) return;
        try {
            importedProject = importer.importFromZip(uri, textOf(binding.etImportName), textOf(binding.etImportPackage));
            showSummary(importedProject);
        } catch (Exception e) {
            Toast.makeText(this, "ZIP import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void handleFolderUri(Uri treeUri) {
        if (treeUri == null) return;
        try {
            importedProject = importer.importFromFolderTree(treeUri, textOf(binding.etImportName), textOf(binding.etImportPackage));
            showSummary(importedProject);
        } catch (Exception e) {
            Toast.makeText(this, "Folder import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void handleMultiFiles(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        try {
            importedProject = importer.importFromFiles(uris, textOf(binding.etImportName), textOf(binding.etImportPackage));
            showSummary(importedProject);
        } catch (Exception e) {
            Toast.makeText(this, "File import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showSummary(DroidifyProject project) {
        File www = new FileManager(this).getWebRoot(project.projectDirPath);
        HTMLImporter.ImportScanResult scan = importer.scanDirectory(www);
        String msg = "Entry File: " + project.entryFile
                + "\nTotal Files: " + scan.totalFiles
                + "\nHTML: " + scan.htmlCount + " | CSS: " + scan.cssCount
                + " | JS: " + scan.jsCount + " | Assets: " + scan.assetCount;
        binding.tvImportSummary.setText(msg);
        binding.cardImportSummary.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Project imported offline!", Toast.LENGTH_SHORT).show();
    }

    private String textOf(android.widget.EditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
