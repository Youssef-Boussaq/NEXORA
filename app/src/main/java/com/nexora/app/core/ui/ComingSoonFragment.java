package com.nexora.app.core.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.nexora.app.R;
import com.nexora.app.databinding.FragmentComingSoonBinding;

/** Placeholder for modules that are not built yet (Habits, Finance). Title and message come from nav arguments. */
public class ComingSoonFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        FragmentComingSoonBinding binding = FragmentComingSoonBinding.inflate(inflater, container, false);
        Bundle args = requireArguments();
        binding.comingSoon.show(R.drawable.ic_schedule, args.getInt("title"), args.getInt("message"), 0, null);
        return binding.getRoot();
    }
}
