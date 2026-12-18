package com.hussainkhan.droidify.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.R;
import com.example.databinding.FragmentProfileBinding;
import com.hussainkhan.droidify.activities.AboutActivity;
import com.hussainkhan.droidify.activities.BuildHistoryActivity;
import com.hussainkhan.droidify.activities.DocumentationActivity;
import com.hussainkhan.droidify.activities.SettingsActivity;
import com.hussainkhan.droidify.activities.SigningManagerActivity;
import com.hussainkhan.droidify.activities.TemplatesActivity;
import com.hussainkhan.droidify.utils.IntentUtils;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnProfileTelegram.setOnClickListener(v ->
                IntentUtils.openExternalUrl(requireContext(), getString(R.string.telegram_url)));
        binding.btnProfileWhatsapp.setOnClickListener(v ->
                IntentUtils.openExternalUrl(requireContext(), getString(R.string.whatsapp_url)));

        binding.btnProfSigning.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SigningManagerActivity.class)));
        binding.btnProfHistory.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), BuildHistoryActivity.class)));
        binding.btnProfTemplates.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TemplatesActivity.class)));
        binding.btnProfDocs.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), DocumentationActivity.class)));
        binding.btnProfSettings.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));
        binding.btnProfAbout.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AboutActivity.class)));
    }
}
