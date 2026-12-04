package com.touchgrass.app.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.touchgrass.app.R;
import com.touchgrass.app.testing.Fixtures;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

/** Every seeded quest (captured from the real API) maps to its own bundled illustration. */
public class QuestImagesTest {

    @Test
    public void everySeededQuestHasItsOwnIllustration() throws Exception {
        JSONObject all = Fixtures.json("quests_all");
        JSONArray items = all.getJSONArray("items");
        assertEquals("fixture should hold the whole catalog", all.getInt("total"), items.length());
        Set<Integer> drawables = new HashSet<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject q = items.getJSONObject(i);
            int res = Icons.questPhoto(q.getString("imageKey"));
            assertNotEquals(q.getString("slug") + " fell back to the default image", R.drawable.quest_default, res);
            assertTrue(q.getString("slug") + " reuses another quest's image", drawables.add(res));
        }
        assertEquals(17, drawables.size());
    }

    @Test
    public void unknownOrMissingKeysFallBackSafely() {
        assertEquals(R.drawable.quest_default, Icons.questPhoto(null));
        assertEquals(R.drawable.quest_default, Icons.questPhoto(""));
        assertEquals(R.drawable.quest_default, Icons.questPhoto("hike"));       // legacy key
        assertEquals(R.drawable.quest_default, Icons.questPhoto("new_quest_2027"));
    }

    @Test
    public void knownKeysMapToMatchingArt() {
        assertEquals(R.drawable.quest_golden_hour, Icons.questPhoto("golden_hour"));
        assertEquals(R.drawable.quest_no_phone_coffee, Icons.questPhoto("no_phone_coffee"));
        assertEquals(R.drawable.quest_stargazing, Icons.questPhoto("stargazing"));
    }
}
