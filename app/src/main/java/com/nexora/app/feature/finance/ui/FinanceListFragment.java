package com.nexora.app.feature.finance.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.NexoraApp;
import com.nexora.app.databinding.FragmentFinanceListBinding;
import com.nexora.app.di.ViewModelFactory;

import java.time.LocalDate;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * A Finance+ screen that is a toolbar, an optional header line, a list of cards and one add button. The four
 * screens (accounts, goals, repeating, categories) differ only in the rows and the dialogs they open.
 */
public abstract class FinanceListFragment extends Fragment implements FinanceRowAdapter.Listener {

    protected FragmentFinanceListBinding binding;
    protected FinancePlusViewModel viewModel;
    private FinanceRowAdapter adapter;

    @StringRes protected abstract int titleRes();

    @StringRes protected abstract int addRes();

    /** Starts observing the lists; call {@link #show} whenever rows change. */
    protected abstract void observe();

    protected abstract void onAddClicked();

    /** Empty-state texts: title, message. */
    @StringRes protected abstract int emptyTitleRes();

    @StringRes protected abstract int emptyMessageRes();

    protected void onToolbarMenu(@NonNull MenuItem item) {
    }

    protected void setupToolbar() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFinanceListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(FinancePlusViewModel.class);
        binding.toolbar.setTitle(titleRes());
        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.toolbar.setOnMenuItemClickListener(item -> {
            onToolbarMenu(item);
            return true;
        });
        setupToolbar();
        binding.fabAdd.setText(addRes());
        binding.fabAdd.setContentDescription(getString(addRes()));
        binding.fabAdd.setOnClickListener(v -> onAddClicked());
        adapter = new FinanceRowAdapter(this);
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.setAdapter(adapter);
        binding.list.setItemAnimator(null);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            Integer message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).setAnchorView(binding.fabAdd).show();
            }
        });
        observe();
    }

    protected final void show(@NonNull List<FinanceRowAdapter.Row> rows, @Nullable String header) {
        adapter.submitList(rows);
        boolean empty = rows.isEmpty();
        binding.list.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            binding.emptyState.show(com.nexora.app.R.drawable.ic_wallet, emptyTitleRes(), emptyMessageRes(),
                    addRes(), v -> onAddClicked());
        }
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.listHeader.setVisibility(header == null ? View.GONE : View.VISIBLE);
        if (header != null) binding.listHeader.setText(header);
    }

    /** Date picker over {@code MaterialDatePicker}; days are epoch days. */
    protected final void pickDate(@Nullable Integer current, @NonNull IntConsumer onPicked) {
        long selection = (current == null ? viewModel.today().toEpochDay() : current) * 86_400_000L;
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker().setSelection(selection).build();
        picker.addOnPositiveButtonClickListener(millis -> onPicked.accept((int) (millis / 86_400_000L)));
        picker.show(getChildFragmentManager(), "date");
    }

    protected final void confirmDelete(@StringRes int title, @StringRes int message, @NonNull Runnable onConfirm) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(com.nexora.app.R.string.action_cancel, null)
                .setPositiveButton(com.nexora.app.R.string.action_delete, (d, w) -> onConfirm.run())
                .show();
    }

    @NonNull
    protected final String dateText(int epochDay) {
        return com.nexora.app.core.time.DateFormats.longDate(LocalDate.ofEpochDay(epochDay));
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

}
