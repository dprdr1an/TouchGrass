package com.touchgrass.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

public class FilterStateTest {

    @Test
    public void defaults_matchThePrototypeSelections() {
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("category", "Outdoors");
        expected.put("duration", "under60");
        expected.put("location", "near");
        assertEquals(expected, new FilterState().toQueryParams());
    }

    @Test
    public void clearAll_sendsNoFilters() {
        FilterState f = new FilterState();
        f.clear();
        assertTrue(f.toQueryParams().isEmpty());
    }

    @Test
    public void everyOptionMapsToADocumentedApiValue() {
        FilterState f = new FilterState();
        f.difficulty = "Hard";
        f.duration = "1–2 hours";
        f.location = "At home";
        f.activityType = "With friends";
        Map<String, String> p = f.toQueryParams();
        assertEquals("Hard", p.get("difficulty"));
        assertEquals("60to120", p.get("duration"));
        assertEquals("home", p.get("location"));
        assertEquals("group", p.get("activity"));

        f.duration = "Under 30 min";
        f.activityType = "Solo";
        assertEquals("under30", f.toQueryParams().get("duration"));
        assertEquals("solo", f.toQueryParams().get("activity"));
        f.duration = "Half day";
        assertEquals("halfday", f.toQueryParams().get("duration"));
    }

    @Test
    public void draftCopy_isIndependentUntilApplied() {
        FilterState live = new FilterState();
        FilterState draft = live.copy();
        draft.category = "Food";
        assertEquals("Outdoors", live.category); // cancel = just drop the draft
        live.applyFrom(draft);
        assertEquals("Food", live.category);
    }
}
