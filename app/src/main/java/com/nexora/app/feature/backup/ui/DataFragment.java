package com.nexora.app.feature.backup.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.nexora.app.MainActivity;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.databinding.DialogBackupPasswordBinding;
import com.nexora.app.databinding.FragmentDataBinding;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.backup.domain.BackupPasswordPolicy;
import com.nexora.app.feature.backup.domain.BackupSnapshot;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.Date;

/** Create and restore a backup, and export to a spreadsheet. Files are chosen with Android's own file picker. */
public class DataFragment extends Fragment {

    private FragmentDataBinding binding;
    private DataViewModel viewModel;
    @Nullable private AlertDialog dialog;
    @Nullable private DialogBackupPasswordBinding passwordBinding;

    private final ActivityResultLauncher<String> pickBackupTarget = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri == null) {
                    viewModel.cancelBackup();
                    return;
                }
                OutputStream out = openForWriting(uri);
                if (out == null) viewModel.reportFileProblem();
                else viewModel.writeBackup(out);
            });

    private final ActivityResultLauncher<String[]> pickBackupFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                InputStream in = openForReading(uri);
                if (in == null) viewModel.reportFileProblem();
                else viewModel.readRestoreFile(in);
            });

    private final ActivityResultLauncher<String> pickTransactionsTarget = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
                if (uri == null) return;
                OutputStream out = openForWriting(uri);
                if (out == null) viewModel.reportFileProblem();
                else viewModel.exportTransactions(out);
            });

    private final ActivityResultLauncher<String> pickTasksTarget = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
                if (uri == null) return;
                OutputStream out = openForWriting(uri);
                if (out == null) viewModel.reportFileProblem();
                else viewModel.exportTasks(out);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDataBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(NexoraApp.container(requireContext())))
                .get(DataViewModel.class);

        binding.toolbar.setNavigationOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.buttonCreateBackup.setOnClickListener(v -> showCreateDialog());
        binding.buttonRestore.setOnClickListener(v -> pickBackupFile.launch(new String[]{"*/*"}));
        binding.buttonExportTransactions.setOnClickListener(v ->
                pickTransactionsTarget.launch(viewModel.suggestedName("transactions", "csv")));
        binding.buttonExportTasks.setOnClickListener(v ->
                pickTasksTarget.launch(viewModel.suggestedName("tasks", "csv")));

        viewModel.isBusy().observe(getViewLifecycleOwner(), busy -> {
            boolean working = Boolean.TRUE.equals(busy);
            binding.progress.setVisibility(working ? View.VISIBLE : View.INVISIBLE);
            binding.buttonCreateBackup.setEnabled(!working);
            binding.buttonRestore.setEnabled(!working);
            binding.buttonExportTransactions.setEnabled(!working);
            binding.buttonExportTasks.setEnabled(!working);
        });
        viewModel.getLastBackupAt().observe(getViewLifecycleOwner(), millis ->
                binding.lastBackup.setText(millis == null || millis == 0L ? getString(R.string.backup_never)
                        : getString(R.string.backup_last, DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(millis)))));
        viewModel.getNotices().observe(getViewLifecycleOwner(), event -> {
            DataViewModel.Notice notice = event.getContentIfNotHandled();
            if (notice != null) show(notice);
        });
    }

    private void show(@NonNull DataViewModel.Notice notice) {
        switch (notice.type) {
            case BACKUP_SAVED:
                snack(getString(R.string.backup_saved));
                break;
            case EXPORTED:
                snack(getResources().getQuantityString(R.plurals.backup_exported, notice.count, notice.count));
                break;
            case NEEDS_PASSWORD:
                showPasswordPrompt(false);
                break;
            case WRONG_PASSWORD:
                showPasswordPrompt(true);
                break;
            case CONFIRM_RESTORE:
                if (notice.summary != null) showConfirm(notice.summary);
                break;
            case RESTORED:
                snack(getString(R.string.backup_restored));
                restartApp();
                break;
            default:
                snack(getString(notice.errorRes));
        }
    }

    // ---- dialogs ----------------------------------------------------------------------------------------------

    private void showCreateDialog() {
        dismissDialog();
        DialogBackupPasswordBinding d = DialogBackupPasswordBinding.inflate(getLayoutInflater());
        d.passwordFields.setVisibility(View.GONE);
        d.switchProtect.setOnCheckedChangeListener((button, checked) ->
                d.passwordFields.setVisibility(checked ? View.VISIBLE : View.GONE));
        AlertDialog created = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.backup_dialog_title)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.backup_choose_place, null)
                .create();
        created.setOnShowListener(x -> created.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            d.layoutPassword.setError(null);
            d.layoutRepeat.setError(null);
            BackupPasswordPolicy.Error problem = viewModel.prepareBackup(d.switchProtect.isChecked(),
                    String.valueOf(d.inputPassword.getText()), String.valueOf(d.inputRepeat.getText()));
            if (problem == BackupPasswordPolicy.Error.TOO_SHORT) {
                d.layoutPassword.setError(getString(R.string.backup_error_password_short));
            } else if (problem == BackupPasswordPolicy.Error.MISMATCH) {
                d.layoutRepeat.setError(getString(R.string.backup_error_password_mismatch));
            } else {
                created.dismiss();
                pickBackupTarget.launch(viewModel.suggestedName("backup", "json"));
            }
        }));
        track(created, d);
        created.show();
    }

    private void showPasswordPrompt(boolean wrong) {
        dismissDialog();
        DialogBackupPasswordBinding d = DialogBackupPasswordBinding.inflate(getLayoutInflater());
        d.switchProtect.setVisibility(View.GONE);
        d.layoutRepeat.setVisibility(View.GONE);
        d.passwordWarning.setVisibility(View.GONE);
        d.passwordMessage.setVisibility(View.VISIBLE);
        d.passwordMessage.setText(R.string.backup_password_needed_message);
        d.layoutPassword.setHint(getString(R.string.backup_password_plain));
        if (wrong) {
            d.layoutPassword.setError(getString(R.string.backup_wrong_password));
        }
        AlertDialog prompt = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.backup_password_needed_title)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, (x, which) -> viewModel.cancelRestore())
                .setPositiveButton(R.string.backup_password_open, null)
                .create();
        prompt.setCancelable(false);
        prompt.setOnShowListener(x -> prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = String.valueOf(d.inputPassword.getText());
            prompt.dismiss();
            viewModel.openWithPassword(password);
        }));
        track(prompt, d);
        prompt.show();
    }

    private void showConfirm(@NonNull BackupSnapshot.Summary summary) {
        dismissDialog();
        String made = summary.createdAtMillis == 0L ? "?" : DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(summary.createdAtMillis));
        AlertDialog confirm = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.backup_confirm_title)
                .setMessage(getString(R.string.backup_confirm_message, made, summary.tasks, summary.habits,
                        summary.transactions, summary.budgets))
                .setNegativeButton(R.string.action_cancel, (x, which) -> viewModel.cancelRestore())
                .setPositiveButton(R.string.backup_confirm_replace, (x, which) -> viewModel.confirmRestore())
                .create();
        confirm.setCancelable(false);
        track(confirm, null);
        confirm.show();
    }

    private void track(@NonNull AlertDialog shown, @Nullable DialogBackupPasswordBinding contents) {
        dialog = shown;
        passwordBinding = contents;
        shown.setOnDismissListener(x -> {
            if (dialog == shown) {
                dialog = null;
                passwordBinding = null;
            }
        });
    }

    private void dismissDialog() {
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
            passwordBinding = null;
        }
    }

    // ---- files ------------------------------------------------------------------------------------------------

    @Nullable
    private OutputStream openForWriting(@NonNull Uri uri) {
        try {
            return requireContext().getContentResolver().openOutputStream(uri, "wt"); // "t" empties an old file
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    @Nullable
    private InputStream openForReading(@NonNull Uri uri) {
        try {
            return requireContext().getContentResolver().openInputStream(uri);
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    /** After a restore every screen must show the new data: start again from the first screen. */
    private void restartApp() {
        startActivity(new Intent(requireContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        requireActivity().finish();
    }

    private void snack(@NonNull String message) {
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
    }

    @Override
    public void onDestroyView() {
        dismissDialog();
        binding = null;
        super.onDestroyView();
    }
}
