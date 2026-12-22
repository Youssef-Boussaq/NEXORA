package com.nexora.app.feature.finance.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.nexora.app.R;
import com.nexora.app.core.time.DateFormats;
import com.nexora.app.core.ui.components.AmountTextView;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.TransactionListItem;
import com.nexora.app.feature.finance.domain.TransactionType;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Day headers with their net, and one row per transaction. */
public final class TransactionAdapter extends ListAdapter<TransactionListItem, RecyclerView.ViewHolder> {

    public interface Listener {
        void onTransactionClicked(long transactionId);
    }

    private static final int VIEW_HEADER = 0;
    private static final int VIEW_ROW = 1;

    private final Listener listener;
    private Map<Long, FinanceCategoryEntity> categories = Collections.emptyMap();
    private LocalDate today = LocalDate.ofEpochDay(0);

    public TransactionAdapter(@NonNull Listener listener) {
        super(new DiffUtil.ItemCallback<TransactionListItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull TransactionListItem a, @NonNull TransactionListItem b) {
                return a.key().equals(b.key());
            }

            @Override
            public boolean areContentsTheSame(@NonNull TransactionListItem a, @NonNull TransactionListItem b) {
                return a.sameContent(b);
            }
        });
        this.listener = listener;
    }

    public void submit(@NonNull List<TransactionListItem> items, @NonNull Map<Long, FinanceCategoryEntity> categories,
                       @NonNull LocalDate today) {
        boolean contextChanged = !categories.equals(this.categories) || !today.equals(this.today);
        this.categories = categories;
        this.today = today;
        submitList(items);
        if (contextChanged) {
            notifyDataSetChanged();
        }
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type == TransactionListItem.Type.DAY_HEADER ? VIEW_HEADER : VIEW_ROW;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_HEADER) {
            return new HeaderHolder(inflater.inflate(R.layout.item_transaction_header, parent, false));
        }
        return new RowHolder(inflater.inflate(R.layout.item_transaction, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        TransactionListItem item = getItem(position);
        Context context = holder.itemView.getContext();
        if (holder instanceof HeaderHolder) {
            HeaderHolder h = (HeaderHolder) holder;
            h.title.setText(DateFormats.dayLabel(context, LocalDate.ofEpochDay(item.day), today));
            h.net.setText(FinanceUi.signedMoney(item.dayNetMinor));
            return;
        }
        RowHolder h = (RowHolder) holder;
        FinanceTransactionEntity t = item.transaction;
        FinanceCategoryEntity category = categories.get(t.categoryId);
        String name = category == null ? "" : category.name;
        h.category.setText(name);
        // The category's own icon and colour (built-in categories use the default icon in the normal text colour).
        int colour = FinanceUi.categoryColor(context, category == null ? null : category.colorKey);
        h.category.setCompoundDrawablesRelativeWithIntrinsicBounds(
                FinanceUi.categoryIcon(category == null ? null : category.iconKey), 0, 0, 0);
        h.category.setCompoundDrawablePadding(context.getResources().getDimensionPixelSize(R.dimen.space_xs));
        h.category.setCompoundDrawableTintList(colour == 0 ? h.category.getTextColors()
                : android.content.res.ColorStateList.valueOf(colour));
        h.note.setText(t.note);
        h.note.setVisibility(t.note.isEmpty() ? View.GONE : View.VISIBLE);
        String amount = FinanceUi.transactionAmount(t.type, t.amountMinor);
        h.amount.setSignedAmount(t.type == TransactionType.INCOME ? t.amountMinor : -t.amountMinor);
        h.itemView.setContentDescription(context.getString(FinanceUi.typeLabel(t.type)) + ", " + name + ", "
                + amount + (t.note.isEmpty() ? "" : ", " + t.note));
        long id = t.id;
        h.itemView.setOnClickListener(v -> listener.onTransactionClicked(id));
    }

    private static final class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView net;

        HeaderHolder(@NonNull View view) {
            super(view);
            title = view.findViewById(R.id.header_text);
            net = view.findViewById(R.id.header_net);
        }
    }

    private static final class RowHolder extends RecyclerView.ViewHolder {
        final TextView category;
        final TextView note;
        final AmountTextView amount;

        RowHolder(@NonNull View view) {
            super(view);
            category = view.findViewById(R.id.transaction_category);
            note = view.findViewById(R.id.transaction_note);
            amount = view.findViewById(R.id.transaction_amount);
        }
    }
}
