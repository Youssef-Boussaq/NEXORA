package com.nexora.app.feature.habits.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.nexora.app.R;
import com.nexora.app.databinding.ItemHabitBinding;
import com.nexora.app.databinding.ItemHabitHeaderBinding;
import com.nexora.app.feature.habits.domain.HabitListItem;
import com.nexora.app.feature.habits.domain.HabitRowModel;

import java.time.LocalDate;
import java.util.List;

/** Habit list: section headers and habit cards. */
public final class HabitListAdapter extends ListAdapter<HabitListItem, RecyclerView.ViewHolder> {

    /** Row interactions, handled by the fragment. */
    public interface Listener {
        void onHabitClicked(@NonNull HabitRowModel row);

        void onCheckTapped(@NonNull HabitRowModel row);

        /** Press and hold on the check button of a habit with a number goal: add several at once. */
        void onCheckLongPressed(@NonNull HabitRowModel row);

        void onEditRequested(@NonNull HabitRowModel row);

        void onArchiveToggleRequested(@NonNull HabitRowModel row);

        void onDeleteRequested(@NonNull HabitRowModel row);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_HABIT = 1;

    private final Listener listener;
    private List<String> weekLabels = java.util.Collections.emptyList();

    public HabitListAdapter(@NonNull Listener listener) {
        super(new DiffUtil.ItemCallback<HabitListItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull HabitListItem a, @NonNull HabitListItem b) {
                return a.key().equals(b.key());
            }

            @Override
            public boolean areContentsTheSame(@NonNull HabitListItem a, @NonNull HabitListItem b) {
                return a.sameContent(b);
            }
        });
        this.listener = listener;
    }

    public void submit(@NonNull List<HabitListItem> items, @NonNull LocalDate today) {
        List<String> labels = HabitUi.weekLabels(today);
        boolean labelsChanged = !labels.equals(weekLabels);
        weekLabels = labels;
        submitList(items);
        if (labelsChanged) {
            notifyItemRangeChanged(0, getItemCount()); // a new day shifts the weekday letters
        }
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type == HabitListItem.Type.HEADER ? TYPE_HEADER : TYPE_HABIT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(ItemHabitHeaderBinding.inflate(inflater, parent, false));
        }
        return new HabitHolder(ItemHabitBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        HabitListItem item = getItem(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).binding.headerText.setText(HabitUi.sectionTitle(item.section));
        } else {
            ((HabitHolder) holder).bind(item.row);
        }
    }

    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        final ItemHabitHeaderBinding binding;

        HeaderHolder(ItemHabitHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private final class HabitHolder extends RecyclerView.ViewHolder {
        private final ItemHabitBinding binding;

        HabitHolder(ItemHabitBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(HabitRowModel row) {
            Context context = itemView.getContext();
            boolean archived = row.habit.isArchived;
            boolean canCheck = row.scheduledToday && !archived;

            binding.habitName.setText(row.habit.name);
            binding.habitMeta.setText(HabitUi.metaLine(context, row.habit));
            binding.habitCard.setAlpha(archived ? 0.6f : 1f);

            if (archived) {
                binding.habitStreak.setText(R.string.habit_archived_label);
            } else if (row.currentStreak > 0) {
                binding.habitStreak.setText(context.getResources().getQuantityString(
                        R.plurals.habit_streak_days, row.currentStreak, row.currentStreak));
            } else {
                binding.habitStreak.setText(row.scheduledToday ? R.string.habit_streak_none : R.string.habit_not_due_today);
            }
            binding.habitWeek.setDays(row.week, weekLabels);
            binding.habitWeek.setContentDescription(null);

            binding.habitCheck.setProgress(row.todayCount, row.habit.targetCount);
            binding.habitCheck.setEnabled(canCheck);
            binding.habitCheck.setContentDescription(checkDescription(context, row, canCheck));
            binding.habitCheck.setOnClickListener(canCheck ? v -> listener.onCheckTapped(row) : null);
            binding.habitCheck.setClickable(canCheck);
            boolean counted = canCheck && row.habit.targetCount > 1;
            binding.habitCheck.setOnLongClickListener(counted ? v -> {
                listener.onCheckLongPressed(row);
                return true;
            } : null);
            binding.habitCheck.setLongClickable(counted);

            binding.habitCard.setOnClickListener(v -> listener.onHabitClicked(row));
            binding.habitMore.setOnClickListener(v -> showMenu(v, row));
        }

        private String checkDescription(Context context, HabitRowModel row, boolean canCheck) {
            if (!canCheck) {
                return context.getString(R.string.habit_check_unavailable, row.habit.name);
            }
            if (row.doneToday) {
                return context.getString(R.string.habit_check_undo, row.habit.name);
            }
            if (row.habit.targetCount > 1) {
                return context.getString(R.string.habit_check_progress, row.habit.name,
                        row.todayCount, row.habit.targetCount);
            }
            return context.getString(R.string.habit_check_complete, row.habit.name);
        }

        private void showMenu(android.view.View anchor, HabitRowModel row) {
            PopupMenu menu = new PopupMenu(anchor.getContext(), anchor);
            menu.inflate(R.menu.habit_item_menu);
            menu.getMenu().findItem(R.id.action_archive).setTitle(
                    row.habit.isArchived ? R.string.action_restore : R.string.action_archive);
            menu.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.action_edit) {
                    listener.onEditRequested(row);
                } else if (id == R.id.action_archive) {
                    listener.onArchiveToggleRequested(row);
                } else if (id == R.id.action_delete) {
                    listener.onDeleteRequested(row);
                }
                return true;
            });
            menu.show();
        }
    }
}
