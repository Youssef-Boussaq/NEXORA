package com.nexora.app;

import android.content.Intent;
import android.view.WindowManager;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.nexora.app.core.work.RescheduleRemindersWorker;
import com.nexora.app.databinding.ActivityMainBinding;
import com.nexora.app.di.AppContainer;
import com.nexora.app.di.ViewModelFactory;
import com.nexora.app.feature.security.domain.AppLock;
import com.nexora.app.feature.security.ui.LockViewModel;
import com.nexora.app.feature.settings.data.UserProfileEntity;

/** Single activity: hosts the navigation graph and the bottom navigation bar. */
public class MainActivity extends AppCompatActivity {

    /** Task id extra used by reminder notifications to open that task. */
    public static final String EXTRA_TASK_ID = "com.nexora.app.extra.OPEN_TASK_ID";

    /** Habit id extra used by habit reminder notifications to open that habit. */
    public static final String EXTRA_HABIT_ID = "com.nexora.app.extra.OPEN_HABIT_ID";

    /** Boolean extra used by budget alert notifications to open the Finance tab. */
    public static final String EXTRA_OPEN_FINANCE = "com.nexora.app.extra.OPEN_FINANCE";

    private ActivityMainBinding binding;
    private NavController navController;
    private AppLock appLock;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppContainer container = NexoraApp.container(this);
        appLock = container.appLock();
        // Decided before the first frame, so the recent-apps picture is never taken without it.
        applySecureWindow(appLock.getState().getValue() != null && appLock.getState().getValue().secureWindow());
        EdgeToEdge.enable(this); // also picks light or dark status/navigation bar icons to match the theme
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            // Include the keyboard so form fields stay visible while typing.
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        setUpLock(container);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        navController = host.getNavController();
        NavigationUI.setupWithNavController(binding.bottomNav, navController);
        // The bar belongs to the four top-level screens only; editors and sub-screens use the full height.
        navController.addOnDestinationChangedListener((controller, destination, args) -> {
            int id = destination.getId();
            boolean topLevel = id == R.id.dashboardFragment || id == R.id.tasksFragment
                    || id == R.id.habitsFragment || id == R.id.financeFragment;
            binding.bottomNav.setVisibility(topLevel ? View.VISIBLE : View.GONE);
        });

        if (savedInstanceState == null) {
            openTaskFromIntent(getIntent());
            // A force stop, or revoking exact alarms, silently drops alarms: restore them when the app is opened.
            RescheduleRemindersWorker.enqueue(this);
        }
        showOnboardingIfNeeded();
    }

    /** The lock cover, the back button while locked, and the screenshot block. */
    private void setUpLock(AppContainer container) {
        binding.lockScreen.bind(new ViewModelProvider(this, new ViewModelFactory(container)).get(LockViewModel.class),
                this, this::restartAfterErase);
        OnBackPressedCallback whileLocked = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                moveTaskToBack(true); // back must not reveal the app behind the lock
            }
        };
        getOnBackPressedDispatcher().addCallback(this, whileLocked);
        appLock.isLocked().observe(this, locked -> {
            boolean isLocked = Boolean.TRUE.equals(locked);
            whileLocked.setEnabled(isLocked);
            binding.lockScreen.setVisibility(isLocked ? View.VISIBLE : View.GONE);
            binding.main.setImportantForAccessibility(isLocked
                    ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            binding.lockScreen.onShownChanged(isLocked);
            if (isLocked) {
                View focus = getCurrentFocus();
                if (focus != null) focus.clearFocus();
                WindowCompat.getInsetsController(getWindow(), binding.getRoot()).hide(WindowInsetsCompat.Type.ime());
            }
        });
        appLock.getState().observe(this, state -> applySecureWindow(state.secureWindow()));
    }

    private void applySecureWindow(boolean secure) {
        if (secure) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    /** After "Forgot PIN" erased everything, start again from the first-launch screen. */
    private void restartAfterErase() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (appLock.onForeground()) {
            // Dialogs and pickers are separate windows above the cover: rebuild the screen so none is left open.
            binding.getRoot().post(this::recreate);
        }
    }

    @Override
    protected void onStop() {
        if (!isChangingConfigurations()) { // a rotation is not leaving the app
            appLock.onBackground();
        }
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        binding.lockScreen.onResume();
    }

    @Override
    protected void onPause() {
        binding.lockScreen.onPause();
        super.onPause();
    }

    /** Until a profile exists, the first-launch screen sits on top of the Dashboard. Checked once per creation. */
    private void showOnboardingIfNeeded() {
        LiveData<UserProfileEntity> profile = NexoraApp.container(this).profileRepository().observeProfile();
        profile.observe(this, new Observer<UserProfileEntity>() {
            @Override
            public void onChanged(UserProfileEntity value) {
                profile.removeObserver(this);
                if (value == null && navController.getCurrentDestination() != null
                        && navController.getCurrentDestination().getId() != R.id.onboardingFragment) {
                    navController.navigate(R.id.onboardingFragment);
                }
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openTaskFromIntent(intent);
    }

    /** Opens the task editor when launched from a reminder notification. */
    private void openTaskFromIntent(Intent intent) {
        long taskId = intent == null ? 0L : intent.getLongExtra(EXTRA_TASK_ID, 0L);
        if (taskId != 0L) {
            intent.removeExtra(EXTRA_TASK_ID);
            Bundle args = new Bundle();
            args.putLong("taskId", taskId);
            navController.navigate(R.id.taskEditorFragment, args);
        } else if (intent != null && intent.getLongExtra(EXTRA_HABIT_ID, 0L) != 0L) {
            Bundle args = new Bundle();
            args.putLong("habitId", intent.getLongExtra(EXTRA_HABIT_ID, 0L));
            intent.removeExtra(EXTRA_HABIT_ID);
            navController.navigate(R.id.habitDetailFragment, args);
        } else if (intent != null && intent.getBooleanExtra(EXTRA_OPEN_FINANCE, false)) {
            intent.removeExtra(EXTRA_OPEN_FINANCE);
            binding.bottomNav.setSelectedItemId(R.id.financeFragment); // same as tapping the tab
        }
    }
}
