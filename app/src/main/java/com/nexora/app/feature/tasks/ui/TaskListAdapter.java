package com.nexora.app.feature.tasks.ui;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.nexora.app.R;
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.databinding.ItemTaskBinding;
import com.nexora.app.databinding.ItemTaskHeaderBinding;
import com.nexora.app.feature.tasks.data.TaskCategoryEntity;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.feature.tasks.domain.SubtaskProgress;
import com.nexora.app.feature.tasks.domain.TaskListItem;
import com.nexora.app.feature.tasks.domain.TaskTags;
import com.nexora.app.feature.tasks.domain.TaskRules;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Planner list: group headers and task rows. */
public final class TaskListAdapter extends ListAdapter<TaskListItem, RecyclerView.ViewHolder> {

    /** Row interactions, handled by the fragment. */
    public interface Listener {
        void onTaskClicked(@NonNull TaskEntity task);

        void onToggleCompleted(@NonNull TaskEntity task);

        void onDeleteRequested(@NonNull TaskEntity task);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_TASK = 1;

    private final Listener listener;
    private LocalDate today = LocalDate.MIN; // replaced by the first submit(), before any row is drawn
    private final Map<Long, String> categoryNames = new HashMap<>();

    public TaskListAdapter(@NonNull Listener listener) {
        super(new DiffUtil.ItemCallback<TaskListItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull TaskListItem a, @NonNull TaskListItem b) {
                return a.key().equals(b.key());
            }

            @Override
            public boolean areContentsTheSame(@NonNull TaskListItem a, @NonNull TaskListItem b) {
                return a.sameContent(b);
            }
        });
        this.listener = listener;
    }

    public void submit(@NonNull List<TaskListItem> items, @NonNull LocalDate today,
                       @NonNull List<TaskCategoryEntity> categories) {
        this.today = today;
        categoryNames.clear();
        for (TaskCategoryEntity category : categories) {
            categoryNames.put(category.id, category.name);
        }
        submitList(items);
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type == TaskListItem.Type.TASK ? TYPE_TASK : TYPE_HEADER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderHolder(ItemTaskHeaderBinding.inflate(inflater, parent, false));
        }
        return new TaskHolder(ItemTaskBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        TaskListItem item = getItem(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).bind(item);
        } else {
            ((TaskHolder) holder).bind(item.task, item.progress);
        }
    }

    private final class HeaderHolder extends RecyclerView.ViewHolder {
        private final ItemTaskHeaderBinding binding;

        HeaderHolder(ItemTaskHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(TaskListItem item) {
            Context context = itemView.getContext();
            String label;
            if (item.type == TaskListItem.Type.PRIORITY_HEADER) {
                label = context.getString(TaskUi.priorityLabel(item.priority));
            } else if (item.day == null) {
                label = context.getString(R.string.tasks_no_date);
            } else {
                label = DateFormats.dayLabel(context, LocalDate.ofEpochDay(item.day), today);
            }
            binding.headerText.setText(label);
        }
    }

    private final class TaskHolder extends RecyclerView.ViewHolder {
        private final ItemTaskBinding binding;

        TaskHolder(ItemTaskBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(TaskEntity task, @Nullable SubtaskProgress progress) {
            Context context = itemView.getContext();
            boolean completed = task.status == TaskStatus.COMPLETED;
            boolean cancelled = task.status == TaskStatus.CANCELLED;

            binding.taskTitle.setText(task.title);
            int flags = binding.taskTitle.getPaintFlags();
            binding.taskTitle.setPaintFlags(completed || cancelled
                    ? flags | Paint.STRIKE_THRU_TEXT_FLAG
                    : flags & ~Paint.STRIKE_THRU_TEXT_FLAG);
            binding.taskTitle.setAlpha(completed || cancelled ? 0.6f : 1f);
            binding.taskPriority.setBackgroundColor(TaskUi.priorityColor(context, task.priority));
            binding.taskMeta.setText(meta(context, task));
            binding.taskOverdue.setVisibility(TaskRules.isOverdue(task, today) ? View.VISIBLE : View.GONE);
            if (progress == null || progress.isEmpty()) {
                binding.taskProgress.setVisibility(View.GONE);
            } else {
                binding.taskProgress.setText(progress.done + "/" + progress.total);
                binding.taskProgress.setContentDescription(context.getResources().getQuantityString(
                        R.plurals.task_progress_description, progress.total, progress.done, progress.total));
                binding.taskProgress.setVisibility(View.VISIBLE);
            }

            // Detach the listener before changing the state so recycling never fires a toggle.
            binding.taskCheck.setOnCheckedChangeListener(null);
            binding.taskCheck.setChecked(completed);
            binding.taskCheck.setEnabled(!cancelled);
            binding.taskCheck.setContentDescription(
                    context.getString(R.string.task_check_description, task.title));
            binding.taskCheck.setOnClickListener(v -> listener.onToggleCompleted(task));

            binding.taskRow.setOnClickListener(v -> listener.onTaskClicked(task));
            binding.taskMore.setOnClickListener(v -> showMenu(v, task));
        }

        private void showMenu(View anchor, TaskEntity task) {
            PopupMenu menu = new PopupMenu(anchor.getContext(), anchor);
            menu.inflate(R.menu.task_item_menu);
            menu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == R.id.action_edit) {
                    listener.onTaskClicked(task);
                } else if (item.getItemId() == R.id.action_delete) {
                    listener.onDeleteRequested(task);
                }
                return true;
            });
            menu.show();
        }

        /** "High · Work · 18:00": priority is always spelled out, so colour is never the only signal. */
        private String meta(Context context, TaskEntity task) {
            StringBuilder sb = new StringBuilder(context.getString(TaskUi.priorityLabel(task.priority)));
            String category = categoryNames.get(task.categoryId);
            if (category != null) {
                sb.append(" · ").append(category);
            }
            if (task.startTime != null) {
                sb.append(" · ").append(DateFormats.time(context, task.startTime));
            }
            if (task.recurrenceType.isRepeating()) {
                sb.append(" · ");
                if (task.recurrenceType == RecurrenceType.EVERY_N_DAYS) {
                    sb.append(context.getResources().getQuantityString(R.plurals.habit_every_n_days,
                            task.recurrenceInterval, task.recurrenceInterval));
                } else {
                    sb.append(context.getString(TaskUi.recurrenceLabel(task.recurrenceType)));
                }
            }
            for (String tag : TaskTags.parse(task.tags)) {
                sb.append(" #").append(tag);
            }
            if (task.reminderAt != null && task.status.isOpen()) {
                sb.append(" · ").append(context.getString(R.string.task_has_reminder));
            }
            if (task.status == TaskStatus.IN_PROGRESS) {
                sb.append(" · ").append(context.getString(R.string.status_in_progress));
            } else if (task.status == TaskStatus.CANCELLED) {
                sb.append(" · ").append(context.getString(R.string.status_cancelled));
            }
            return sb.toString();
        }
    }
}
