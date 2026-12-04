package com.touchgrass.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.adapter.ChallengeAdapter;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.Task;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.Challenge;
import com.touchgrass.app.util.ErrorMessages;

import java.util.List;

/** Community challenges: Active (running now) and Joined tabs. */
public class ChallengesActivity extends AppCompatActivity implements ChallengeAdapter.Listener {

    static final int TAB_ACTIVE = 0;
    static final int TAB_JOINED = 1;
    private static final String KEY_TAB = "tab";

    private final TaskScope tasks = new TaskScope();
    private final int[] tabIds = {R.id.tab_active, R.id.tab_joined};
    private final int[] labelIds = {R.id.tab_active_label, R.id.tab_joined_label};
    private final int[] countIds = {R.id.tab_active_count, R.id.tab_joined_count};
    private final int[] indicatorIds = {R.id.tab_active_indicator, R.id.tab_joined_indicator};
    private ChallengeAdapter adapter;
    private StateView state;
    private int tab = TAB_ACTIVE;
    private boolean loadedOnce;
    private Task loadTask;

    public static Intent intent(Context context) {
        return new Intent(context, ChallengesActivity.class);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_challenges);
        if (savedInstanceState != null) tab = savedInstanceState.getInt(KEY_TAB, TAB_ACTIVE);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        adapter = new ChallengeAdapter(this);
        RecyclerView rv = findViewById(R.id.rv_challenges);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);
        state = new StateView(findViewById(R.id.state_root), rv);
        for (int i = 0; i < tabIds.length; i++) {
            final int index = i;
            findViewById(tabIds[i]).setOnClickListener(v -> selectTab(index));
        }
        styleTabs();
    }

    @Override
    protected void onResume() {
        super.onResume();
        load(); // also refreshes after returning from a detail screen
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, tab);
    }

    @Override
    protected void onDestroy() {
        tasks.cancelAll();
        super.onDestroy();
    }

    private void selectTab(int index) {
        if (tab == index) return;
        tab = index;
        loadedOnce = false;
        styleTabs();
        load();
    }

    private void styleTabs() {
        int green = getColor(R.color.green);
        int muted = getColor(R.color.text_muted);
        for (int i = 0; i < tabIds.length; i++) {
            boolean selected = i == tab;
            ((TextView) findViewById(labelIds[i])).setTextColor(selected ? green : muted);
            ((TextView) findViewById(countIds[i])).setTextColor(selected ? green : muted);
            findViewById(indicatorIds[i]).setVisibility(selected ? android.view.View.VISIBLE : android.view.View.INVISIBLE);
            findViewById(tabIds[i]).setSelected(selected);
        }
    }

    private void load() {
        if (loadTask != null) loadTask.cancel(); // a newer load wins; joins keep running
        if (!loadedOnce) state.showLoading();
        AppContainer c = TouchGrassApp.container(this);
        final int requested = tab;
        loadTask = tasks.add(Tasks.run(() -> {
            Lists lists = new Lists();
            lists.active = c.challenges.active();
            lists.joined = c.challenges.joined();
            return lists;
        }, new Tasks.Callback<Lists>() {
            @Override public void onSuccess(Lists lists) {
                if (requested != tab) return;
                loadedOnce = true;
                ((TextView) findViewById(R.id.tab_active_count)).setText(String.valueOf(lists.active.size()));
                ((TextView) findViewById(R.id.tab_joined_count)).setText(String.valueOf(lists.joined.size()));
                List<Challenge> shown = tab == TAB_ACTIVE ? lists.active : lists.joined;
                adapter.setItems(shown);
                if (shown.isEmpty()) {
                    if (tab == TAB_ACTIVE) state.showEmpty(getString(R.string.challenges_empty_active));
                    else state.showMessage(getString(R.string.challenges_empty_joined), getString(R.string.challenges_browse),
                            () -> selectTab(TAB_ACTIVE));
                } else {
                    state.showContent();
                }
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                state.showError(ErrorMessages.of(ChallengesActivity.this, error), ChallengesActivity.this::load);
            }
        }));
    }

    @Override
    public void onOpen(Challenge challenge) {
        startActivity(ChallengeDetailActivity.intent(this, challenge.getId()));
    }

    @Override
    public void onJoin(Challenge challenge) {
        if (adapter.isPending(challenge.getId())) return;
        adapter.setPending(challenge.getId(), true);
        AppContainer c = TouchGrassApp.container(this);
        tasks.add(Tasks.run(() -> c.challenges.join(challenge.getId()), new Tasks.Callback<Challenge>() {
            @Override public void onSuccess(Challenge joined) {
                adapter.setPending(challenge.getId(), false);
                Toast.makeText(ChallengesActivity.this, getString(R.string.challenge_joined_toast, joined.getTitle()),
                        Toast.LENGTH_SHORT).show();
                load();
            }

            @Override public void onError(ApiException error) {
                adapter.setPending(challenge.getId(), false);
                if (error.isUnauthorized()) return;
                Toast.makeText(ChallengesActivity.this, ErrorMessages.of(ChallengesActivity.this, error),
                        Toast.LENGTH_LONG).show();
                load();
            }
        }));
    }

    private static final class Lists {
        List<Challenge> active;
        List<Challenge> joined;
    }
}
