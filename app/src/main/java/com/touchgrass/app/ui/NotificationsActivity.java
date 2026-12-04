package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.AppContainer;
import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.adapter.NotificationAdapter;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.AppNotification;
import com.touchgrass.app.model.NotificationsPage;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.Ui;

import java.time.Clock;
import java.util.Collections;

public class NotificationsActivity extends AppCompatActivity {

    private static final int PAGE_SIZE = 50;

    private final TaskScope tasks = new TaskScope();
    private NotificationAdapter adapter;
    private StateView state;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        RecyclerView rv = findViewById(R.id.rv_notifications);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotificationAdapter(this::open, Clock.systemDefaultZone());
        rv.setAdapter(adapter);
        state = new StateView(findViewById(R.id.state_root), rv);

        findViewById(R.id.tv_mark_all).setOnClickListener(v -> markRead(null));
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
        tasks.add(Tasks.run(() -> c.profile.notifications(PAGE_SIZE), new Tasks.Callback<NotificationsPage>() {
            @Override public void onSuccess(NotificationsPage page) {
                adapter.setItems(page.getItems());
                if (page.getItems().isEmpty()) state.showEmpty(getString(R.string.notifications_empty));
                else state.showContent();
            }

            @Override public void onError(ApiException error) {
                if (error.isUnauthorized()) return;
                state.showError(ErrorMessages.of(NotificationsActivity.this, error), NotificationsActivity.this::load);
            }
        }));
    }

    /** ids == null marks everything read. */
    private void markRead(String id) {
        AppContainer c = TouchGrassApp.container(this);
        if (id != null) adapter.markReadLocally(id);
        tasks.add(Tasks.run(() -> c.profile.markNotificationsRead(id == null ? null : Collections.singletonList(id)),
                new Tasks.Callback<Integer>() {
                    @Override public void onSuccess(Integer unread) {
                        if (id == null) load();
                    }

                    @Override public void onError(ApiException error) {
                        if (error.isUnauthorized()) return;
                        Toast.makeText(NotificationsActivity.this, ErrorMessages.of(NotificationsActivity.this, error),
                                Toast.LENGTH_SHORT).show();
                        if (id != null) load(); // undo the optimistic change
                    }
                }));
    }

    private void open(AppNotification n) {
        if (!n.isRead()) markRead(n.getId());
        String target = n.getTargetType();
        if (AppNotification.TARGET_QUEST.equals(target) && n.getTargetId() != null) {
            Ui.openQuest(this, n.getTargetId());
        } else if (AppNotification.TARGET_USER_QUEST.equals(target)) {
            MainActivity.open(this, MainActivity.TAB_QUESTS);
        } else if (AppNotification.TARGET_ACHIEVEMENTS.equals(target)) {
            startActivity(new Intent(this, AchievementsActivity.class));
        }
    }
}
