package com.touchgrass.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.touchgrass.app.R;
import com.touchgrass.app.adapter.AchievementAdapter;
import com.touchgrass.app.data.DataRepository;

/** Every badge, unlocked or still locked. */
public class AchievementsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_achievements);

        DataRepository repo = DataRepository.get();
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tv_unlocked)).setText(getString(R.string.unlocked_count,
                repo.getUnlockedCount(), repo.getAchievements().size()));

        RecyclerView rv = findViewById(R.id.rv_achievements);
        rv.setLayoutManager(new GridLayoutManager(this, 3));
        rv.setAdapter(new AchievementAdapter(repo.getAchievements()));
    }
}
