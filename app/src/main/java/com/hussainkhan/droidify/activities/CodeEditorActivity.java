package com.hussainkhan.droidify.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.databinding.ActivityCodeEditorBinding;
import com.hussainkhan.droidify.adapters.FileAdapter;
import com.hussainkhan.droidify.managers.HTMLImporter;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;
import com.hussainkhan.droidify.models.ProjectFileItem;
import com.hussainkhan.droidify.storage.FileManager;
import com.hussainkhan.droidify.utils.CodeHighlighter;
import com.hussainkhan.droidify.utils.ValidationUtils;
import com.hussainkhan.droidify.webview.WebViewManager;

import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public class CodeEditorActivity extends AppCompatActivity {

    private ActivityCodeEditorBinding binding;
    private ProjectManager projectManager;
    private FileManager fileManager;
    private DroidifyProject project;
    private File wwwRoot;
    private File activeFile;

    private boolean suppressTextWatch = false;
    private boolean splitPreviewOpen = false;
    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Handler autoSaveHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoSaveRunnable = () -> saveActiveFile(true);

    private final ActivityResultLauncher<String[]> importAssetLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && wwwRoot != null) {
                    try {
                        String name = new HTMLImporter(this).queryDisplayName(uri);
                        if (name == null || name.isEmpty()) name = "asset_" + System.currentTimeMillis();
                        File dest = fileManager.resolveSafeChild(wwwRoot, "assets/" + name);
                        fileManager.copyUriToFile(uri, dest);
                        refreshExplorer();
                        Toast.makeText(this, "Imported to assets/" + name, Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityCodeEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            int horiz = (int) (6 * getResources().getDisplayMetrics().density);
            binding.editorTopBar.setPadding(horiz, sys.top, horiz, 0);
            v.setPadding(sys.left, 0, sys.right, sys.bottom);
            return insets;
        });

        projectManager = new ProjectManager(this);
        fileManager = new FileManager(this);

        String projectId = getIntent().getStringExtra("project_id");
        project = projectManager.getProjectById(projectId);
        if (project == null) {
            List<DroidifyProject> all = projectManager.getAllProjects();
            if (!all.isEmpty()) project = all.get(0);
        }
        if (project == null) {
            Toast.makeText(this, "No project found.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        wwwRoot = fileManager.getWebRoot(project.projectDirPath);
        binding.rvEditorFiles.setLayoutManager(new LinearLayoutManager(this));

        if (getResources().getConfiguration().screenWidthDp < 600) {
            binding.explorerPane.setVisibility(View.GONE);
        }

        binding.btnEditorBack.setOnClickListener(v -> {
            saveActiveFile(true);
            finish();
        });
        binding.btnToggleExplorer.setOnClickListener(v ->
                binding.explorerPane.setVisibility(
                        binding.explorerPane.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        binding.btnToggleSearch.setOnClickListener(v ->
                binding.searchReplaceBar.setVisibility(
                        binding.searchReplaceBar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        binding.btnSplitPreview.setOnClickListener(v -> toggleSplitPreview());
        binding.btnEditorSave.setOnClickListener(v -> saveActiveFile(false));
        binding.btnEditorRun.setOnClickListener(v -> {
            saveActiveFile(true);
            Intent i = new Intent(this, WebPreviewActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });

        binding.btnExplorerNewFile.setOnClickListener(v -> showNewFileDialog());
        binding.btnImportCodeAsset.setOnClickListener(v -> importAssetLauncher.launch(new String[]{"*/*"}));
        binding.btnUndoCode.setOnClickListener(v -> performUndo());
        binding.btnSnippetDiv.setOnClickListener(v -> insertSnippet("<div class=\"box\">\n  \n</div>"));
        binding.btnSnippetBtn.setOnClickListener(v -> insertSnippet("<button type=\"button\">Click</button>"));
        binding.btnEditorConfig.setOnClickListener(v -> {
            Intent i = new Intent(this, AppConfigActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });
        binding.btnEditorPerms.setOnClickListener(v -> {
            Intent i = new Intent(this, PermissionManagerActivity.class);
            i.putExtra("project_id", project.id);
            startActivity(i);
        });

        binding.btnReplaceAll.setOnClickListener(v -> performSearchReplace());

        binding.etCodeEditor.addTextChangedListener(new TextWatcher() {
            private String beforeSnapshot = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                if (!suppressTextWatch) beforeSnapshot = s.toString();
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (suppressTextWatch) return;
                if (count == 1 && start < s.length() && s.charAt(start) == '\n') {
                    applyAutoIndent(start);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (suppressTextWatch) return;
                if (!beforeSnapshot.equals(s.toString())) {
                    if (undoStack.size() > 25) undoStack.removeLast();
                    undoStack.push(beforeSnapshot);
                }
                updateLineNumbers(s.toString());
                CodeHighlighter.highlight(s, activeFile != null ? activeFile.getName() : "index.html");
                updateLintBanner(s.toString());
                binding.tvEditorSaveState.setText("Modified (auto-saving...)");
                autoSaveHandler.removeCallbacks(autoSaveRunnable);
                autoSaveHandler.postDelayed(autoSaveRunnable, 1200L);
            }
        });

        refreshExplorer();
        String requestedPath = getIntent().getStringExtra("file_path");
        File initial = requestedPath != null ? new File(requestedPath) : new File(wwwRoot, project.entryFile);
        if (!initial.exists()) initial = new File(wwwRoot, "index.html");
        openFileInEditor(initial);
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveActiveFile(true);
    }

    private void refreshExplorer() {
        List<ProjectFileItem> flat = fileManager.listAllFilesFlat(wwwRoot);
        binding.rvEditorFiles.setAdapter(new FileAdapter(flat, new FileAdapter.OnFileClickListener() {
            @Override
            public void onFileClick(ProjectFileItem item) {
                saveActiveFile(true);
                openFileInEditor(new File(item.absolutePath));
            }

            @Override
            public void onFileOptions(ProjectFileItem item, View anchor) {
                PopupMenu menu = new PopupMenu(CodeEditorActivity.this, anchor);
                menu.getMenu().add("Rename");
                menu.getMenu().add("Delete");
                menu.setOnMenuItemClickListener(m -> {
                    File f = new File(item.absolutePath);
                    if ("Rename".equals(m.getTitle().toString())) {
                        EditText et = new EditText(CodeEditorActivity.this);
                        et.setText(f.getName());
                        new AlertDialog.Builder(CodeEditorActivity.this)
                                .setTitle("Rename File")
                                .setView(et)
                                .setPositiveButton("Save", (d, w) -> {
                                    try {
                                        fileManager.renameFile(f, et.getText().toString());
                                        refreshExplorer();
                                    } catch (Exception e) {
                                        Toast.makeText(CodeEditorActivity.this, e.getMessage(), Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else if ("Delete".equals(m.getTitle().toString())) {
                        fileManager.deleteRecursive(f);
                        refreshExplorer();
                    }
                    return true;
                });
                menu.show();
            }
        }));
    }

    private void openFileInEditor(File file) {
        if (file == null || !file.exists() || file.isDirectory()) return;
        activeFile = file;
        binding.tvEditorFileName.setText(file.getName());
        undoStack.clear();
        try {
            String content = fileManager.readTextFile(file);
            suppressTextWatch = true;
            binding.etCodeEditor.setText(content);
            CodeHighlighter.highlight(binding.etCodeEditor.getText(), file.getName());
            updateLineNumbers(content);
            updateLintBanner(content);
            suppressTextWatch = false;
            binding.tvEditorSaveState.setText("Loaded offline");
        } catch (Exception e) {
            suppressTextWatch = false;
            Toast.makeText(this, "Cannot edit binary file: " + file.getName(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveActiveFile(boolean silent) {
        if (activeFile == null) return;
        try {
            String content = binding.etCodeEditor.getText() == null ? "" : binding.etCodeEditor.getText().toString();
            fileManager.writeTextFile(activeFile, content);
            projectManager.updateProject(project);
            binding.tvEditorSaveState.setText("Saved offline");
            if (splitPreviewOpen) {
                binding.splitWebView.loadUrl(WebViewManager.getEntryUrl(project));
            }
            if (!silent) {
                Toast.makeText(this, "Saved " + activeFile.getName(), Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            if (!silent) Toast.makeText(this, "Save error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleSplitPreview() {
        saveActiveFile(true);
        splitPreviewOpen = !splitPreviewOpen;
        binding.splitPreviewPane.setVisibility(splitPreviewOpen ? View.VISIBLE : View.GONE);
        if (splitPreviewOpen) {
            binding.explorerPane.setVisibility(View.GONE);
            WebViewManager.configureOfflinePreview(this, binding.splitWebView, wwwRoot, project, null);
            binding.splitWebView.loadUrl(WebViewManager.getEntryUrl(project));
        }
    }

    private void updateLineNumbers(String text) {
        int lines = 1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') lines++;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= lines; i++) {
            sb.append(i);
            if (i < lines) sb.append('\n');
        }
        binding.tvLineNumbers.setText(sb.toString());
    }

    private void updateLintBanner(String code) {
        if (activeFile == null) return;
        List<String> issues = ValidationUtils.lintCode(activeFile.getName(), code);
        if (issues.isEmpty()) {
            binding.tvEditorLintBanner.setVisibility(View.GONE);
        } else {
            binding.tvEditorLintBanner.setText(issues.get(0));
            binding.tvEditorLintBanner.setVisibility(View.VISIBLE);
        }
    }

    private void applyAutoIndent(int newlineIdx) {
        Editable ed = binding.etCodeEditor.getText();
        if (ed == null || newlineIdx <= 0) return;
        String text = ed.toString();
        int lineStart = text.lastIndexOf('\n', newlineIdx - 1) + 1;
        StringBuilder indent = new StringBuilder();
        for (int i = lineStart; i < newlineIdx; i++) {
            char c = text.charAt(i);
            if (c == ' ' || c == '\t') indent.append(c);
            else break;
        }
        if (newlineIdx > 0 && text.charAt(newlineIdx - 1) == '{') {
            indent.append("  ");
        }
        if (indent.length() > 0) {
            suppressTextWatch = true;
            ed.insert(newlineIdx + 1, indent.toString());
            suppressTextWatch = false;
        }
    }

    private void performUndo() {
        if (!undoStack.isEmpty()) {
            String prev = undoStack.pop();
            suppressTextWatch = true;
            binding.etCodeEditor.setText(prev);
            binding.etCodeEditor.setSelection(prev.length());
            updateLineNumbers(prev);
            CodeHighlighter.highlight(binding.etCodeEditor.getText(), activeFile != null ? activeFile.getName() : "");
            suppressTextWatch = false;
        }
    }

    private void performSearchReplace() {
        String find = binding.etFindText.getText() == null ? "" : binding.etFindText.getText().toString();
        String repl = binding.etReplaceText.getText() == null ? "" : binding.etReplaceText.getText().toString();
        if (find.isEmpty()) return;
        String cur = binding.etCodeEditor.getText().toString();
        if (!cur.contains(find)) {
            Toast.makeText(this, "No match found.", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.etCodeEditor.setText(cur.replace(find, repl));
        Toast.makeText(this, "Replaced all occurrences.", Toast.LENGTH_SHORT).show();
    }

    private void insertSnippet(String snippet) {
        int pos = Math.max(0, binding.etCodeEditor.getSelectionStart());
        binding.etCodeEditor.getText().insert(pos, snippet);
    }

    private void showNewFileDialog() {
        EditText et = new EditText(this);
        et.setHint("e.g. about.html or css/theme.css");
        new AlertDialog.Builder(this)
                .setTitle("New Project File")
                .setView(et)
                .setPositiveButton("Create", (d, w) -> {
                    String rel = et.getText().toString().trim();
                    if (rel.isEmpty()) return;
                    try {
                        File f = fileManager.resolveSafeChild(wwwRoot, rel);
                        fileManager.writeTextFile(f, "");
                        refreshExplorer();
                        openFileInEditor(f);
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
