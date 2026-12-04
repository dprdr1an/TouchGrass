package com.touchgrass.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.adapter.AchievementAdapter;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.util.ErrorMessages;

import java.util.List;

/** Every badge with your unlock state, from the server. */
public class AchievementsActivity extends AppCompatActivity {

    private final TaskScope tasks = new TaskScope();
    private final AchievementAdapter adapter = new AchievementAdapter();
    private StateView state;
    private TextView unlocked;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_achievements);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        unlocked = findViewById(R.id.tv_unlocked);
        RecyclerView rv = findViewById(R.id.rv_achievements);
        rv.setLayoutManager(new GridLayoutManager(this, 3));
        rv.setAdapter(adapter);
        state = new StateView(findViewById(R.id.state_root), rv);
        load();
    }

    @Override
    protected void onDestroy() {
        tasks.cancelAll();
        super.onDestroy();
    }

    private void load() {
        state.showLoading();
        AppContainer c = TouchGrassApp.container(this);
        tasks.add(Tasks.run(c.profile::achievements, new Tasks.Callback<List<Achievement>>() {
            @Override public void onSuccess(List<Achievement> list) {
                int count = 0;
                for (Achievement a : list) if (a.isUnlocked()) count++;
                unlocked.setText(getString(R.string.unlocked_count, count, list.size()));
                adapter.setItems(list);
                if (list.isEmpty()) state.showEmpty(getString(R.string.achievements_empty));
                else state.showContent();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                state.showError(ErrorMessages.of(AchievementsActivity.this, error), AchievementsActivity.this::load);
            }
        }));
    }
}
