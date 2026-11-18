package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.adapter.NotificationAdapter;
import com.touchgrass.app.data.DataRepository;
import com.touchgrass.app.model.AppNotification;
import com.touchgrass.app.util.Ui;

public class NotificationsActivity extends AppCompatActivity {

    private NotificationAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        RecyclerView rv = findViewById(R.id.rv_notifications);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotificationAdapter(DataRepository.get().getNotifications(), this::open);
        rv.setAdapter(adapter);

        findViewById(R.id.tv_mark_all).setOnClickListener(v -> {
            DataRepository.get().markAllRead();
            adapter.notifyDataSetChanged();
        });
    }

    private void open(AppNotification n) {
        n.setRead(true);
        adapter.notifyDataSetChanged();
        switch (n.getTarget()) {
            case QUEST:
                Ui.openQuest(this, n.getQuestId());
                break;
            case MY_QUESTS:
                MainActivity.open(this, MainActivity.TAB_QUESTS);
                break;
            case ACHIEVEMENTS:
                startActivity(new Intent(this, AchievementsActivity.class));
                break;
        }
    }
}
