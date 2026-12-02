package com.sinux.pocketboard.preferences;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.sinux.pocketboard.R;
import com.sinux.pocketboard.spellchecker.LearnedWords;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Lists the words the keyboard has learned, with a search box.
 * Words can be deleted (with undo), added by hand and cleared all at
 * once. Changes take effect immediately: the keyboard and the spell
 * checker read the same store.
 */
public class LearnedWordsActivity extends AppCompatActivity {

    private enum Sort {
        ALPHABETICAL,
        MOST_USED,
        RECENT
    }

    private LearnedWords store;

    private final List<LearnedWords.Item> all = new ArrayList<>();
    private final List<LearnedWords.Item> shown = new ArrayList<>();

    private Sort sort = Sort.ALPHABETICAL;

    private EditText search;
    private Button addButton;
    private TextView status;
    private TextView empty;
    private RecyclerView list;
    private WordAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_learned_words);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        setTitle(R.string.ime_learned_words);

        store = LearnedWords.get(this);

        search = findViewById(R.id.learned_words_search);
        addButton = findViewById(R.id.learned_words_add);
        status = findViewById(R.id.learned_words_status);
        empty = findViewById(R.id.learned_words_empty);
        list = findViewById(R.id.learned_words_list);

        adapter = new WordAdapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter();
            }
        });

        // Enter on a physical keyboard adds the typed word when it can be added.
        search.setOnEditorActionListener((view, actionId, event) -> {
            boolean enter = actionId == EditorInfo.IME_ACTION_DONE
                    || (actionId == EditorInfo.IME_NULL
                    && event != null
                    && event.getAction() == KeyEvent.ACTION_DOWN);

            if (enter && addButton.getVisibility() == View.VISIBLE) {
                addTypedWord();
            }
            return true;
        });

        addButton.setOnClickListener(view -> addTypedWord());

        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The keyboard may have learned words while this screen was in the background.
        reload();
    }

    /*
     * ============================================================
     * DATA
     * ============================================================
     */

    private void reload() {
        all.clear();
        all.addAll(store.listLearned());
        sortAll();
        applyFilter();
    }

    private void sortAll() {
        Comparator<LearnedWords.Item> byWord = (a, b) -> a.word.compareTo(b.word);

        switch (sort) {
            case MOST_USED:
                Collections.sort(all, (a, b) -> {
                    int byCount = Integer.compare(b.count, a.count);
                    return byCount != 0 ? byCount : byWord.compare(a, b);
                });
                break;

            case RECENT:
                Collections.sort(all, (a, b) -> {
                    int byTime = Long.compare(b.lastUsed, a.lastUsed);
                    return byTime != 0 ? byTime : byWord.compare(a, b);
                });
                break;

            default:
                Collections.sort(all, byWord);
                break;
        }
    }

    /**
     * Lower case and without accents, so "martin" finds "martín".
     */
    private static String fold(CharSequence text) {
        return Normalizer
                .normalize(text.toString(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private void applyFilter() {
        String query = fold(search.getText());

        shown.clear();

        for (LearnedWords.Item item : all) {
            if (query.isEmpty() || fold(item.word).contains(query)) {
                shown.add(item);
            }
        }

        adapter.notifyDataSetChanged();

        boolean nothingLearned = all.isEmpty();
        boolean noMatches = !nothingLearned && shown.isEmpty();

        list.setVisibility(shown.isEmpty() ? View.GONE : View.VISIBLE);

        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText(nothingLearned
                ? R.string.ime_learned_words_empty
                : R.string.ime_learned_words_no_match);

        status.setText(query.isEmpty()
                ? getString(R.string.ime_learned_words_count, all.size())
                : getString(R.string.ime_learned_words_shown, shown.size(), all.size()));

        String typed = search.getText().toString().trim();

        addButton.setVisibility(
                !typed.isEmpty()
                        && LearnedWords.isLearnable(typed)
                        && !store.contains(typed)
                        ? View.VISIBLE
                        : View.GONE
        );

        if (noMatches && addButton.getVisibility() == View.VISIBLE) {
            empty.setText(R.string.ime_learned_words_no_match_add);
        }
    }

    /*
     * ============================================================
     * ACTIONS
     * ============================================================
     */

    private void addTypedWord() {
        String typed = search.getText().toString().trim();

        if (!LearnedWords.isLearnable(typed) || store.contains(typed)) {
            return;
        }

        store.keepAsTyped(typed);

        search.setText("");

        reload();

        Snackbar.make(
                list,
                getString(R.string.ime_learned_words_added, typed.toLowerCase(Locale.ROOT)),
                Snackbar.LENGTH_SHORT
        ).show();
    }

    private void deleteItem(@NonNull LearnedWords.Item item) {
        store.forget(item.word);

        reload();

        Snackbar.make(
                list,
                getString(R.string.ime_learned_words_deleted, item.word),
                Snackbar.LENGTH_LONG
        ).setAction(R.string.ime_learned_words_undo, view -> {
            store.restore(item);
            reload();
        }).show();
    }

    private void confirmClearAll() {
        if (all.isEmpty()) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.ime_clear_learned_words)
                .setMessage(R.string.ime_clear_learned_words_confirm)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    store.clear();
                    reload();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /*
     * ============================================================
     * MENU
     * ============================================================
     */

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.learned_words, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == android.R.id.home) {
            getOnBackPressedDispatcher().onBackPressed();
            return true;
        }

        if (id == R.id.learned_words_clear_all) {
            confirmClearAll();
            return true;
        }

        Sort selected = null;

        if (id == R.id.learned_words_sort_az) {
            selected = Sort.ALPHABETICAL;
        } else if (id == R.id.learned_words_sort_most_used) {
            selected = Sort.MOST_USED;
        } else if (id == R.id.learned_words_sort_recent) {
            selected = Sort.RECENT;
        }

        if (selected != null) {
            sort = selected;
            item.setChecked(true);
            sortAll();
            applyFilter();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    /*
     * ============================================================
     * LIST
     * ============================================================
     */

    private class WordAdapter extends RecyclerView.Adapter<WordAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(
                    LayoutInflater
                            .from(parent.getContext())
                            .inflate(R.layout.item_learned_word, parent, false)
            );
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            LearnedWords.Item item = shown.get(position);

            holder.word.setText(item.word);
            holder.count.setText(getString(R.string.ime_learned_words_times, item.count));

            holder.delete.setOnClickListener(view -> {
                int current = holder.getBindingAdapterPosition();

                if (current != RecyclerView.NO_POSITION && current < shown.size()) {
                    deleteItem(shown.get(current));
                }
            });
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }

        private class Holder extends RecyclerView.ViewHolder {

            final TextView word;
            final TextView count;
            final ImageButton delete;

            Holder(@NonNull View view) {
                super(view);

                word = view.findViewById(R.id.learned_word_text);
                count = view.findViewById(R.id.learned_word_count);
                delete = view.findViewById(R.id.learned_word_delete);
            }
        }
    }
}
