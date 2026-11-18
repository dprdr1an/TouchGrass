package com.touchgrass.app.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;

import com.touchgrass.app.R;

/** Hosts the four main tabs (Home, Explore, My Quests, Profile) and the bottom navigation. */
public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_TAB = "tab";
    public static final int TAB_HOME = 0;
    public static final int TAB_EXPLORE = 1;
    public static final int TAB_QUESTS = 2;
    public static final int TAB_PROFILE = 3;
    private static final String STATE_TAB = "current_tab";

    private final int[] navItems = {R.id.nav_home, R.id.nav_explore, R.id.nav_quests, R.id.nav_profile};
    private final int[] navIcons = {R.id.nav_home_icon, R.id.nav_explore_icon, R.id.nav_quests_icon, R.id.nav_profile_icon};
    private final int[] navLabels = {R.id.nav_home_label, R.id.nav_explore_label, R.id.nav_quests_label, R.id.nav_profile_label};

    private int currentTab = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        for (int i = 0; i < navItems.length; i++) {
            final int tab = i;
            findViewById(navItems[i]).setOnClickListener(v -> selectTab(tab));
        }

        if (savedInstanceState != null) {
            // FragmentManager restores the visible fragment; just restore the nav highlight.
            currentTab = savedInstanceState.getInt(STATE_TAB, TAB_HOME);
            updateNav();
        } else {
            selectTab(getIntent().getIntExtra(EXTRA_TAB, TAB_HOME));
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (currentTab != TAB_HOME) {
                    selectTab(TAB_HOME);
                } else {
                    finish();
                }
            }
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.hasExtra(EXTRA_TAB)) {
            selectTab(intent.getIntExtra(EXTRA_TAB, TAB_HOME));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, currentTab);
    }

    public void selectTab(int tab) {
        if (tab == currentTab) return;
        currentTab = tab;
        Fragment fragment;
        switch (tab) {
            case TAB_EXPLORE: fragment = new ExploreFragment(); break;
            case TAB_QUESTS: fragment = new MyQuestsFragment(); break;
            case TAB_PROFILE: fragment = new ProfileFragment(); break;
            default: fragment = new HomeFragment(); break;
        }
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, fragment)
                .commit();
        updateNav();
    }

    private void updateNav() {
        int active = ContextCompat.getColor(this, R.color.green);
        int inactive = ContextCompat.getColor(this, R.color.text_muted);
        for (int i = 0; i < navItems.length; i++) {
            boolean selected = i == currentTab;
            ImageView icon = findViewById(navIcons[i]);
            TextView label = findViewById(navLabels[i]);
            icon.setImageTintList(ColorStateList.valueOf(selected ? active : inactive));
            label.setTextColor(selected ? active : inactive);
            label.setTypeface(ResourcesCompat.getFont(this, selected ? R.font.dmsans_bold : R.font.dmsans_medium));
            findViewById(navItems[i]).setSelected(selected);
        }
    }

    /** Opens the main screen on a given tab from anywhere in the app. */
    public static void open(android.content.Context context, int tab) {
        Intent i = new Intent(context, MainActivity.class);
        i.putExtra(EXTRA_TAB, tab);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        context.startActivity(i);
    }
}
