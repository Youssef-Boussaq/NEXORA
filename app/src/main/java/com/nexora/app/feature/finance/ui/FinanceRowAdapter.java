package com.nexora.app.feature.finance.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.nexora.app.databinding.ItemFinanceRowBinding;


/** One simple card per row, shared by the accounts, goals, repeating and category screens. */
public final class FinanceRowAdapter extends ListAdapter<FinanceRowAdapter.Row, FinanceRowAdapter.Holder> {

    /** What a row shows. {@code kind} lets a screen tell its row types apart (account / transfer, ...). */
    public static final class Row {
        public final int kind;
        public final long id;
        @NonNull public final String title;
        @NonNull public final String subtitle;
        @NonNull public final String trailing;
        /** 0 to 100 draws a progress ring; -1 draws none. */
        public final int percent;
        @DrawableRes public final int icon;
        /** Tint of the icon, 0 for the default. */
        @ColorInt public final int color;
        @NonNull public final String description;

        public Row(int kind, long id, @NonNull String title, @NonNull String subtitle, @NonNull String trailing,
                   int percent, @DrawableRes int icon, @ColorInt int color) {
            this.kind = kind;
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.trailing = trailing;
            this.percent = percent;
            this.icon = icon;
            this.color = color;
            this.description = title + ", " + subtitle + ", " + trailing;
        }

        boolean same(Row o) {
            return kind == o.kind && id == o.id && title.equals(o.title) && subtitle.equals(o.subtitle)
                    && trailing.equals(o.trailing) && percent == o.percent && icon == o.icon && color == o.color;
        }
    }

    public interface Listener {
        void onRowClicked(@NonNull Row row);
    }

    private final Listener listener;

    public FinanceRowAdapter(@NonNull Listener listener) {
        super(new DiffUtil.ItemCallback<Row>() {
            @Override
            public boolean areItemsTheSame(@NonNull Row a, @NonNull Row b) {
                return a.kind == b.kind && a.id == b.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull Row a, @NonNull Row b) {
                return a.same(b);
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemFinanceRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Row row = getItem(position);
        ItemFinanceRowBinding b = holder.binding;
        b.rowTitle.setText(row.title);
        b.rowSubtitle.setText(row.subtitle);
        b.rowSubtitle.setVisibility(row.subtitle.isEmpty() ? View.GONE : View.VISIBLE);
        b.rowTrailing.setText(row.trailing);
        b.rowTrailing.setVisibility(row.trailing.isEmpty() ? View.GONE : View.VISIBLE);
        if (row.percent >= 0) {
            b.rowRing.setVisibility(View.VISIBLE);
            b.rowRing.setPercent(row.percent);
        } else {
            b.rowRing.setVisibility(View.GONE);
        }
        if (row.icon != 0) {
            b.rowIcon.setVisibility(View.VISIBLE);
            b.rowIcon.setImageResource(row.icon);
            b.rowIcon.setImageTintList(row.color == 0 ? null : android.content.res.ColorStateList.valueOf(row.color));
        } else {
            b.rowIcon.setVisibility(View.GONE);
        }
        b.getRoot().setContentDescription(row.description);
        b.getRoot().setOnClickListener(v -> listener.onRowClicked(row));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemFinanceRowBinding binding;

        Holder(@NonNull ItemFinanceRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

}
