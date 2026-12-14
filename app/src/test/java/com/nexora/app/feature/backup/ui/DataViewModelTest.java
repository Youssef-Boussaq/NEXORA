package com.nexora.app.feature.backup.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.nexora.app.R;
import com.nexora.app.core.time.FakeClock;
import com.nexora.app.feature.backup.FakeBackupRepository;
import com.nexora.app.feature.backup.domain.BackupException;
import com.nexora.app.feature.backup.domain.BackupPasswordPolicy;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/** The Backup and export screen: password choice, the steps of a restore, and error messages. */
public class DataViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private final FakeBackupRepository repository = new FakeBackupRepository();
    private final FakeClock clock = FakeClock.mondayMorning();
    private DataViewModel viewModel;
    private final List<DataViewModel.Notice> notices = new ArrayList<>();
    private boolean busy;

    @Before
    public void setUp() {
        viewModel = new DataViewModel(repository, clock);
        viewModel.getNotices().observeForever(e -> {
            DataViewModel.Notice n = e.getContentIfNotHandled();
            if (n != null) notices.add(n);
        });
        viewModel.isBusy().observeForever(b -> busy = b);
        viewModel.getLastBackupAt().observeForever(t -> { });
    }

    private DataViewModel.Notice last() {
        return notices.get(notices.size() - 1);
    }

    private ByteArrayInputStream file() {
        return new ByteArrayInputStream(new byte[]{1});
    }

    // ---- names ----

    @Test
    public void suggestedFileNames_carryTodaysDate() {
        assertEquals("nexora-backup-2026-03-16.json", viewModel.suggestedName("backup", "json"));
        assertEquals("nexora-transactions-2026-03-16.csv", viewModel.suggestedName("transactions", "csv"));
    }

    // ---- creating a backup ----

    @Test
    public void backupWithoutAPassword() {
        assertNull(viewModel.prepareBackup(false, "", ""));
        viewModel.writeBackup(new ByteArrayOutputStream());
        assertEquals(DataViewModel.Type.BACKUP_SAVED, last().type);
        assertNull(repository.passwordGiven);
        assertEquals(1_790_000_123_000L, (long) viewModel.getLastBackupAt().getValue());
        assertFalse(busy);
    }

    @Test
    public void backupWithAPassword_checksItFirst_andPassesItOn() {
        assertEquals(BackupPasswordPolicy.Error.TOO_SHORT, viewModel.prepareBackup(true, "short", "short"));
        assertEquals(BackupPasswordPolicy.Error.MISMATCH, viewModel.prepareBackup(true, "long-enough", "long-enouGH"));
        assertNull(viewModel.prepareBackup(true, "long-enough", "long-enough"));
        viewModel.writeBackup(new ByteArrayOutputStream());
        assertArrayEquals("long-enough".toCharArray(), repository.passwordGiven);
    }

    @Test
    public void aCancelledBackup_forgetsThePassword() {
        assertNull(viewModel.prepareBackup(true, "long-enough", "long-enough"));
        viewModel.cancelBackup();
        viewModel.writeBackup(new ByteArrayOutputStream());
        assertNull(repository.passwordGiven); // nothing was kept
    }

    @Test
    public void aFailedBackup_saysSo() {
        repository.failure = new RuntimeException("disk full");
        viewModel.writeBackup(new ByteArrayOutputStream());
        assertEquals(DataViewModel.Type.ERROR, last().type);
        assertEquals(R.string.backup_error_generic, last().errorRes);
        assertEquals(0L, (long) viewModel.getLastBackupAt().getValue());
    }

    // ---- restoring ----

    @Test
    public void restore_openFile_confirm_thenRestore() {
        viewModel.readRestoreFile(file());
        assertEquals(DataViewModel.Type.CONFIRM_RESTORE, last().type);
        assertNotNull(last().summary);
        assertFalse(repository.calls.contains("restore")); // nothing changes before the user confirms

        viewModel.confirmRestore();
        assertEquals(DataViewModel.Type.RESTORED, last().type);
        assertTrue(repository.calls.contains("restore"));
        assertFalse(busy);
    }

    @Test
    public void restore_cancelled_changesNothing() {
        viewModel.readRestoreFile(file());
        viewModel.cancelRestore();
        viewModel.confirmRestore(); // nothing pending any more
        assertFalse(repository.calls.contains("restore"));
    }

    @Test
    public void restore_aProtectedBackup_asksForThePassword_andRetriesAfterAWrongOne() {
        repository.openFailsWith = BackupException.Reason.PASSWORD_REQUIRED;
        viewModel.readRestoreFile(file());
        assertEquals(DataViewModel.Type.NEEDS_PASSWORD, last().type);

        viewModel.openWithPassword("not-it");
        assertEquals(DataViewModel.Type.WRONG_PASSWORD, last().type);

        viewModel.openWithPassword("right-password");
        assertEquals(DataViewModel.Type.CONFIRM_RESTORE, last().type);
        viewModel.confirmRestore();
        assertEquals(DataViewModel.Type.RESTORED, last().type);
    }

    @Test
    public void restore_cancellingThePasswordStep_dropsTheFile() {
        repository.openFailsWith = BackupException.Reason.PASSWORD_REQUIRED;
        viewModel.readRestoreFile(file());
        viewModel.cancelRestore();
        int calls = repository.calls.size();
        viewModel.openWithPassword("right-password");
        assertEquals(calls, repository.calls.size()); // nothing to open any more
    }

    @Test
    public void restore_badFiles_giveTheRightMessage() {
        assertRefusal(BackupException.Reason.NOT_A_BACKUP, R.string.backup_error_not_a_backup);
        assertRefusal(BackupException.Reason.NEWER_VERSION, R.string.backup_error_newer);
        assertRefusal(BackupException.Reason.CORRUPT, R.string.backup_error_corrupt);
        assertRefusal(BackupException.Reason.TOO_LARGE, R.string.backup_error_too_large);
    }

    private void assertRefusal(BackupException.Reason reason, int message) {
        repository.openFailsWith = reason;
        viewModel.readRestoreFile(file());
        assertEquals(DataViewModel.Type.ERROR, last().type);
        assertEquals(message, last().errorRes);
        viewModel.confirmRestore(); // the refused file is not kept
        assertFalse(repository.calls.contains("restore"));
    }

    @Test
    public void restore_failure_isReported_andNothingIsKept() {
        viewModel.readRestoreFile(file());
        repository.failure = new RuntimeException("boom");
        viewModel.confirmRestore();
        assertEquals(DataViewModel.Type.ERROR, last().type);
        repository.failure = null;
        int calls = repository.calls.size();
        viewModel.confirmRestore();
        assertEquals(calls, repository.calls.size());
    }

    @Test
    public void restore_aFileThatCannotBeRead_isReported() {
        repository.failure = new BackupException(BackupException.Reason.TOO_LARGE, "big");
        viewModel.readRestoreFile(file());
        assertEquals(DataViewModel.Type.ERROR, last().type);
        assertEquals(R.string.backup_error_too_large, last().errorRes);
    }

    // ---- exports ----

    @Test
    public void exports_reportTheNumberOfRows() {
        repository.exportRows = 7;
        viewModel.exportTransactions(new ByteArrayOutputStream());
        assertEquals(DataViewModel.Type.EXPORTED, last().type);
        assertEquals(7, last().count);
        viewModel.exportTasks(new ByteArrayOutputStream());
        assertEquals(2, notices.size());
        assertTrue(repository.calls.containsAll(java.util.Arrays.asList("exportTransactions", "exportTasks")));
    }

    @Test
    public void exports_failure_isReported() {
        repository.failure = new RuntimeException("boom");
        viewModel.exportTasks(new ByteArrayOutputStream());
        assertEquals(DataViewModel.Type.ERROR, last().type);
    }

    @Test
    public void aFileThatCouldNotBeOpened_isReported() {
        viewModel.reportFileProblem();
        assertEquals(DataViewModel.Type.ERROR, last().type);
        assertEquals(R.string.backup_error_generic, last().errorRes);
    }
}
