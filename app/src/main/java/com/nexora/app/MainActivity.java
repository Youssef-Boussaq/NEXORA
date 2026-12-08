package com.nexora.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.nexora.app.core.work.RescheduleRemindersWorker;
import com.nexora.app.databinding.ActivityMainBinding;
import com.nexora.app.feature.settings.data.UserProfileEntity;

/** Single activity: hosts the navigation graph and the bottom navigation bar. */
public class MainActivity extends AppCompatActivity {

    /** Task id extra used by reminder notifications to open that task. */
    public static final String EXTRA_TASK_ID = "com.nexora.app.extra.OPEN_TASK_ID";

    /** Boolean extra used by budget alert notifications to open the Finance tab. */
    public static final String EXTRA_OPEN_FINANCE = "com.nexora.app.extra.OPEN_FINANCE";

    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this); // also picks light or dark status/navigation bar icons to match the theme
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            // Include the keyboard so form fields stay visible while typing.
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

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
        } else if (intent != null && intent.getBooleanExtra(EXTRA_OPEN_FINANCE, false)) {
            intent.removeExtra(EXTRA_OPEN_FINANCE);
            binding.bottomNav.setSelectedItemId(R.id.financeFragment); // same as tapping the tab
        }
    }
}
