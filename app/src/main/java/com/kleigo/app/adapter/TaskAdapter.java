package com.kleigo.app.adapter;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.kleigo.app.R;
import com.kleigo.app.model.Task;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.VH> {

    public interface Listener {
        void onClick(Task t);
        void onToggle(Task t, boolean done);
        void onLongClick(Task t);
    }

    private final List<Task> items = new ArrayList<>();
    private final Listener listener;
    private final SimpleDateFormat fmt =
            new SimpleDateFormat("MMM d, h:mm a", Locale.getDefault());

    public TaskAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Task> tasks) {
        items.clear();
        items.addAll(tasks);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_task, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Task t = items.get(position);
        h.title.setText(t.title);

        if (t.dueAt > 0) {
            String label = fmt.format(new Date(t.dueAt));
            if (t.hasReminder) label = "🔔 " + label;
            h.due.setVisibility(View.VISIBLE);
            h.due.setText(label);
        } else {
            h.due.setVisibility(View.GONE);
        }

        if (t.details != null && !t.details.trim().isEmpty()) {
            h.details.setVisibility(View.VISIBLE);
            h.details.setText(t.details.trim());
        } else {
            h.details.setVisibility(View.GONE);
        }

        // Strike-through completed tasks.
        if (t.isDone) {
            h.title.setPaintFlags(h.title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            h.title.setAlpha(0.5f);
        } else {
            h.title.setPaintFlags(h.title.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            h.title.setAlpha(1f);
        }

        h.checkbox.setOnCheckedChangeListener(null);
        h.checkbox.setChecked(t.isDone);
        h.checkbox.setOnCheckedChangeListener((v, checked) -> listener.onToggle(t, checked));

        h.itemView.setOnClickListener(v -> listener.onClick(t));
        h.itemView.setOnLongClickListener(v -> { listener.onLongClick(t); return true; });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView title, details, due;
        CheckBox checkbox;
        VH(@NonNull View v) {
            super(v);
            title = v.findViewById(R.id.tvTaskTitle);
            details = v.findViewById(R.id.tvTaskDetails);
            due = v.findViewById(R.id.tvTaskDue);
            checkbox = v.findViewById(R.id.cbTaskDone);
        }
    }
}
