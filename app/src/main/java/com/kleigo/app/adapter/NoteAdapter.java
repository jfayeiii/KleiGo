package com.kleigo.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.kleigo.app.R;
import com.kleigo.app.model.Note;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.VH> {

    public interface Listener {
        void onClick(Note n);
        void onLongClick(Note n);
    }

    private final List<Note> items = new ArrayList<>();
    private final Listener listener;
    private final SimpleDateFormat fmt =
            new SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault());

    public NoteAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Note> notes) {
        items.clear();
        items.addAll(notes);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_note, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Note n = items.get(position);
        h.title.setText(n.title == null || n.title.isEmpty() ? "Untitled" : n.title);

        if (n.isLocked) {
            h.preview.setText("Locked note");
            h.lock.setVisibility(View.VISIBLE);
        } else {
            String c = n.content == null ? "" : n.content.replaceAll("\\s+", " ").trim();
            if (c.length() > 90) c = c.substring(0, 90) + "…";
            h.preview.setText(c.isEmpty() ? "No content" : c);
            h.lock.setVisibility(View.GONE);
        }

        h.date.setText(fmt.format(new Date(n.updatedAt)));
        h.itemView.setOnClickListener(v -> listener.onClick(n));
        h.itemView.setOnLongClickListener(v -> { listener.onLongClick(n); return true; });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView title, preview, date;
        ImageView lock;
        VH(@NonNull View v) {
            super(v);
            title = v.findViewById(R.id.tvNoteTitle);
            preview = v.findViewById(R.id.tvNotePreview);
            date = v.findViewById(R.id.tvNoteDate);
            lock = v.findViewById(R.id.ivLock);
        }
    }
}
