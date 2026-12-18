package com.hussainkhan.droidify.fragments;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.R;
import com.example.databinding.FragmentProjectsBinding;
import com.hussainkhan.droidify.activities.AppConfigActivity;
import com.hussainkhan.droidify.activities.BuildCenterActivity;
import com.hussainkhan.droidify.activities.CodeEditorActivity;
import com.hussainkhan.droidify.activities.CreateProjectActivity;
import com.hussainkhan.droidify.activities.PermissionManagerActivity;
import com.hussainkhan.droidify.activities.WebPreviewActivity;
import com.hussainkhan.droidify.adapters.ProjectAdapter;
import com.hussainkhan.droidify.managers.ProjectManager;
import com.hussainkhan.droidify.models.DroidifyProject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProjectsFragment extends Fragment {

    private FragmentProjectsBinding binding;
    private ProjectManager projectManager;
    private String currentFilter = "All";
    private String currentQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProjectsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        projectManager = new ProjectManager(requireContext());
        binding.rvProjectsList.setLayoutManager(new LinearLayoutManager(requireContext()));

        binding.btnNewProjectTop.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CreateProjectActivity.class)));

        binding.etSearchProjects.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.US);
                refreshList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.chipGroupFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipReady)) currentFilter = "Ready";
            else if (checkedIds.contains(R.id.chipBuilt)) currentFilter = "Built";
            else if (checkedIds.contains(R.id.chipDraft)) currentFilter = "Draft";
            else currentFilter = "All";
            refreshList();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshList();
    }

    private void refreshList() {
        List<DroidifyProject> all = projectManager.getAllProjects();
        List<DroidifyProject> filtered = new ArrayList<>();
        for (DroidifyProject p : all) {
            boolean matchesFilter = "All".equals(currentFilter) || currentFilter.equalsIgnoreCase(p.status);
            boolean matchesQuery = currentQuery.isEmpty()
                    || p.name.toLowerCase(Locale.US).contains(currentQuery)
                    || p.packageName.toLowerCase(Locale.US).contains(currentQuery);
            if (matchesFilter && matchesQuery) {
                filtered.add(p);
            }
        }
        binding.emptyProjectsView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.rvProjectsList.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
        binding.rvProjectsList.setAdapter(new ProjectAdapter(filtered, new ProjectAdapter.ProjectActionListener() {
            @Override
            public void onOpenCode(DroidifyProject project) {
                Intent i = new Intent(requireContext(), CodeEditorActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            }

            @Override
            public void onOpenPreview(DroidifyProject project) {
                Intent i = new Intent(requireContext(), WebPreviewActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            }

            @Override
            public void onOpenBuild(DroidifyProject project) {
                Intent i = new Intent(requireContext(), BuildCenterActivity.class);
                i.putExtra("project_id", project.id);
                startActivity(i);
            }

            @Override
            public void onOpenMore(DroidifyProject project, View anchor) {
                PopupMenu menu = new PopupMenu(requireContext(), anchor);
                menu.getMenu().add("App Configuration");
                menu.getMenu().add("Permission Manager");
                menu.getMenu().add("Duplicate");
                menu.getMenu().add("Delete");
                menu.setOnMenuItemClickListener(item -> {
                    String title = item.getTitle().toString();
                    if ("App Configuration".equals(title)) {
                        Intent i = new Intent(requireContext(), AppConfigActivity.class);
                        i.putExtra("project_id", project.id);
                        startActivity(i);
                    } else if ("Permission Manager".equals(title)) {
                        Intent i = new Intent(requireContext(), PermissionManagerActivity.class);
                        i.putExtra("project_id", project.id);
                        startActivity(i);
                    } else if ("Duplicate".equals(title)) {
                        try {
                            projectManager.duplicateProject(project);
                            refreshList();
                            Toast.makeText(requireContext(), "Duplicated!", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {
                            Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    } else if ("Delete".equals(title)) {
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Delete Project")
                                .setMessage("Delete " + project.name + "?")
                                .setPositiveButton("Delete", (d, w) -> {
                                    projectManager.deleteProject(project);
                                    refreshList();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                    return true;
                });
                menu.show();
            }
        }));
    }
}
