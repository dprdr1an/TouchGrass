package com.touchgrass.app.data;

import com.touchgrass.app.R;
import com.touchgrass.app.model.Achievement;
import com.touchgrass.app.model.AppNotification;
import com.touchgrass.app.model.HistoryEntry;
import com.touchgrass.app.model.Quest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * In-memory dummy data for the prototype. Everything lives for as long as the app process
 * does, so accepting / checking in to quests is reflected across every screen.
 */
public final class DataRepository {

    private static DataRepository instance;

    public static DataRepository get() {
        if (instance == null) {
            instance = new DataRepository();
        }
        return instance;
    }

    private static final int XP_PER_LEVEL = 1000;
    private static final int BASE_LEVEL = 5;

    private final Map<String, Quest> quests = new LinkedHashMap<>();
    private final List<String> activeIds = new ArrayList<>();
    private final List<HistoryEntry> completed = new ArrayList<>();
    private final List<HistoryEntry> expired = new ArrayList<>();
    private final List<AppNotification> notifications = new ArrayList<>();
    private final List<Achievement> achievements = new ArrayList<>();
    private final FilterState filters = new FilterState();

    // ----- User profile -----
    private String firstName = "Alex";
    private String lastName = "Morgan";
    private String email = "alex@example.com";
    private final String memberSince = "March 2025";
    private int totalXp = 2680;
    private int streakDays = 12;
    private int offlineHours = 46;
    private int questsDone = 38;

    private DataRepository() {
        seedQuests();
        activeIds.add("park_loop");
        activeIds.add("call_someone");

        String[][] done = {
                {"golden_hour", "Today"}, {"no_phone_coffee", "Yesterday"},
                {"cloud_watch", "Mon, May 18"}, {"tree_spotting", "Sun, May 17"},
                {"picnic", "Sat, May 16"}, {"sketch_park", "Fri, May 15"},
                {"bird_watch", "Thu, May 14"}, {"golden_hour", "Wed, May 13"},
                {"farmers_market", "Sat, May 9"}, {"stargazing", "Fri, May 8"},
                {"frisbee", "Sun, May 3"}, {"plant_something", "Sat, May 2"}};
        for (String[] d : done) {
            completed.add(new HistoryEntry(d[0], d[1]));
        }
        expired.add(new HistoryEntry("sunrise_stretch", "Expired yesterday"));

        notifications.add(new AppNotification("Your quest starts soon",
                "Golden Hour Walk is best between 6:45–7:45 PM.", "12 min ago",
                R.drawable.ic_flag, R.drawable.bg_icon_tile_light, R.color.green, false,
                AppNotification.Target.QUEST, "golden_hour"));
        notifications.add(new AppNotification("Two hours left",
                "Park Loop Challenge expires at sunset. You’ve got this.", "1 hour ago",
                R.drawable.ic_clock, R.drawable.bg_icon_tile_orange, R.color.orange_dark, false,
                AppNotification.Target.QUEST, "park_loop"));
        notifications.add(new AppNotification("Quest complete",
                "You earned 180 XP for No-Phone Coffee.", "Yesterday",
                R.drawable.ic_check, R.drawable.bg_icon_tile_soft, R.color.green, true,
                AppNotification.Target.MY_QUESTS, null));
        notifications.add(new AppNotification("New badge unlocked!",
                "On Fire is yours. That 7-day streak looks good on you.", "2 days ago",
                R.drawable.ic_sparkles, R.drawable.bg_icon_tile_yellow, R.color.yellow_dark, true,
                AppNotification.Target.ACHIEVEMENTS, null));

        achievements.add(new Achievement("First Step", "Complete your first quest", R.drawable.ic_leaf, true));
        achievements.add(new Achievement("On Fire", "Keep a 7-day streak", R.drawable.ic_flame, true));
        achievements.add(new Achievement("Trail Scout", "Finish 10 outdoor quests", R.drawable.ic_flag, true));
        achievements.add(new Achievement("Social Butterfly", "Do 5 quests with friends", R.drawable.ic_user, true));
        achievements.add(new Achievement("Early Bird", "Check in before 7 AM", R.drawable.ic_sun, false));
        achievements.add(new Achievement("Explorer", "Visit 15 different places", R.drawable.ic_pin, false));
        achievements.add(new Achievement("Offline Legend", "Spend 100 hours offline", R.drawable.ic_clock, false));
        achievements.add(new Achievement("Star Gazer", "Finish 3 night quests", R.drawable.ic_sparkles, false));
        achievements.add(new Achievement("Champion", "Reach Level 10", R.drawable.ic_trophy, false));
    }

    private void seedQuests() {
        int photo = R.drawable.photo_hike;
        add(new Quest("golden_hour", "Golden Hour Walk", "Outdoors", "Easy", 250, 30, "0.8 mi",
                "Riverside Park", false, false, "Today, 7:48 PM",
                "Trade blue light for golden light. Take an easy walk while the sky puts on its best show.",
                new String[]{"Head to Riverside Park before sunset.",
                        "Walk the river loop for at least 30 minutes.",
                        "Check in within the marked quest zone."},
                "Bring water and invite a friend for bonus good vibes.", photo));
        add(new Quest("park_loop", "Park Loop Challenge", "Outdoors", "Medium", 200, 45, "1.2 mi",
                "Central Park Loop", false, false, "Today, before sunset",
                "Lace up and finish one full lap of the park loop. No scrolling, only scenery.",
                new String[]{"Start at the main park gate.",
                        "Complete one full lap of the loop trail.",
                        "Check in at the finish marker before sunset."},
                "Keep your phone in your pocket and count the dogs you pass instead.", photo));
        add(new Quest("picnic", "Picnic With Friends", "Social", "Easy", 220, 30, "0.8 mi",
                "Riverside Park", false, true, "Sat, 12:00 PM",
                "Pack some snacks, grab a blanket and catch up with your people, face to face.",
                new String[]{"Invite at least one friend.",
                        "Set up your picnic somewhere green.",
                        "Check in together at the park."},
                "Everyone brings one snack. Nobody brings their phone to the blanket.", photo));
        add(new Quest("sketch_park", "Sketch in the Park", "Creative", "Easy", 180, 45, "0.5 mi",
                "Maple Square Park", false, false, "Tomorrow, 5:00 PM",
                "Grab a pencil and draw what you see. Skill level: irrelevant. Vibes: immaculate.",
                new String[]{"Bring a notebook and something to draw with.",
                        "Pick one spot and sketch it for 30 minutes.",
                        "Check in when your masterpiece is done."},
                "Try drawing the same tree twice: once fast, once slow.", photo));
        add(new Quest("call_someone", "Call Someone You Miss", "Social", "Easy", 150, 30, "0.8 mi",
                "Your favorite bench", false, false, "Today, 9:00 PM",
                "Step outside, find a nice spot, and call someone you haven’t talked to in a while.",
                new String[]{"Walk to a bench or quiet spot outside.",
                        "Call (not text!) someone you miss.",
                        "Check in after you hang up."},
                "Ask them about something you used to do together.", photo));
        add(new Quest("tree_spotting", "Tree Spotting", "Outdoors", "Easy", 160, 40, "0.6 mi",
                "Botanical Garden", false, false, "Sun, 4:00 PM",
                "How many kinds of trees live near you? Go find out and meet at least five.",
                new String[]{"Head to the Botanical Garden.",
                        "Find five different kinds of trees.",
                        "Check in at the garden’s main lawn."},
                "Look at the leaves and the bark. They’re the easiest clues.", photo));
        add(new Quest("bird_watch", "Bird Watching", "Outdoors", "Easy", 170, 30, "0.9 mi",
                "Lakeside Path", false, false, "Tomorrow, 7:30 AM",
                "Slow down, look up and listen. Spot three different birds along the lake.",
                new String[]{"Walk to the Lakeside Path in the morning.",
                        "Spot and note three different birds.",
                        "Check in at the lake viewpoint."},
                "Birds are most active right after sunrise.", photo));
        add(new Quest("bike_brunch", "Bike to Brunch", "Outdoors", "Medium", 260, 60, "2.4 mi",
                "Harbor Bike Path", false, true, "Sun, 11:00 AM",
                "Earn your pancakes. Ride the harbor path to brunch with a friend.",
                new String[]{"Meet your friend at the start of the bike path.",
                        "Ride the harbor path to your brunch spot.",
                        "Check in when you arrive."},
                "Wear a helmet and pick a place with outdoor seating.", photo));
        add(new Quest("hilltop_hike", "Hilltop Hike", "Outdoors", "Hard", 400, 150, "4.1 mi",
                "Eagle Hill Trail", false, false, "Sat, 3:00 PM",
                "A proper climb with a proper view. Reach the top and soak it in.",
                new String[]{"Start at the Eagle Hill trailhead.",
                        "Hike all the way to the summit marker.",
                        "Check in at the top and enjoy the view."},
                "Pack a snack and at least one liter of water.", photo));
        add(new Quest("plant_something", "Plant Something", "Outdoors", "Easy", 140, 30, "0 mi",
                "At home", true, false, "This week",
                "Grow something of your own: a herb, a flower or a tiny succulent.",
                new String[]{"Get a pot, soil and seeds or a small plant.",
                        "Plant it and give it some water.",
                        "Check in with your new leafy friend."},
                "Basil and mint are almost impossible to mess up.", photo));
        add(new Quest("no_phone_coffee", "No-Phone Coffee", "Food", "Easy", 180, 30, "0.3 mi",
                "Corner Café", false, false, "Today, 6:00 PM",
                "Order a coffee and enjoy it with zero screens. Just you, your drink and the world.",
                new String[]{"Walk to a nearby café.",
                        "Leave your phone face-down in your bag.",
                        "Check in when your cup is empty."},
                "People-watching counts as an activity.", photo));
        add(new Quest("farmers_market", "Farmers Market Haul", "Food", "Medium", 200, 60, "1.5 mi",
                "Saturday Market", false, true, "Sat, 10:00 AM",
                "Meet the people who grow your food and bring home something fresh.",
                new String[]{"Visit the Saturday Market.",
                        "Buy one fruit or vegetable you’ve never tried.",
                        "Check in at the market entrance."},
                "Go early: the best stuff sells out fast.", photo));
        add(new Quest("sunrise_stretch", "Sunrise Stretch", "Fitness", "Easy", 150, 20, "0.2 mi",
                "Your nearest park", false, false, "Tomorrow, 6:30 AM",
                "Wake up with the sun and stretch it out in the fresh morning air.",
                new String[]{"Head outside before 6:30 AM.",
                        "Do a 15-minute stretch routine.",
                        "Check in as the sun comes up."},
                "Bring a towel or mat if the grass is wet.", photo));
        add(new Quest("trail_run", "Trail Run 5K", "Fitness", "Hard", 350, 45, "3.1 mi",
                "Ridge Trail", false, false, "Sun, 8:00 AM",
                "Swap the treadmill for dirt, roots and fresh air. Run (or jog) a full 5K.",
                new String[]{"Warm up at the Ridge Trail entrance.",
                        "Run the 5K loop at your own pace.",
                        "Check in at the finish post."},
                "Start slower than you think. Hills are sneaky.", photo));
        add(new Quest("frisbee", "Frisbee in the Park", "Social", "Medium", 210, 60, "0.7 mi",
                "Riverside Park", false, true, "Sat, 4:00 PM",
                "Round up a crew and toss a frisbee until someone makes an epic catch.",
                new String[]{"Invite two or more friends.",
                        "Play for at least 45 minutes.",
                        "Check in together before you leave."},
                "No frisbee? A ball works too.", photo));
        add(new Quest("cloud_watch", "Cloud Watching", "Relax", "Easy", 120, 20, "0.4 mi",
                "Open Field", false, false, "Today, 5:00 PM",
                "Lie on the grass and find shapes in the clouds. Literally touch grass.",
                new String[]{"Find an open, grassy spot.",
                        "Lie back and watch the sky for 15 minutes.",
                        "Check in and name your best cloud."},
                "A dragon-shaped cloud is worth bragging about.", photo));
        add(new Quest("stargazing", "Stargazing Session", "Relax", "Easy", 200, 45, "1.0 mi",
                "Lookout Point", false, true, "Tonight, 11:00 PM",
                "Leave the city lights behind for a bit and count the stars instead.",
                new String[]{"Go to Lookout Point after dark.",
                        "Let your eyes adjust for 10 minutes.",
                        "Check in and spot at least one constellation."},
                "Bring a blanket. It gets chilly at night.", photo));
    }

    private void add(Quest q) {
        quests.put(q.getId(), q);
    }

    // ----- Quests -----

    public Quest getQuest(String id) {
        return quests.get(id);
    }

    public List<Quest> getRecommended() {
        List<Quest> list = new ArrayList<>();
        String[] ids = {"golden_hour", "picnic", "sketch_park", "tree_spotting", "stargazing"};
        for (String id : ids) {
            list.add(quests.get(id));
        }
        return list;
    }

    public List<Quest> getActiveQuests() {
        List<Quest> list = new ArrayList<>();
        for (String id : activeIds) {
            list.add(quests.get(id));
        }
        return list;
    }

    public List<HistoryEntry> getCompleted() {
        return completed;
    }

    public List<HistoryEntry> getExpired() {
        return expired;
    }

    public boolean isActive(String questId) {
        return activeIds.contains(questId);
    }

    public void acceptQuest(String questId) {
        if (!activeIds.contains(questId)) {
            activeIds.add(questId);
        }
    }

    /**
     * Completes an active quest and awards its XP.
     * @return true if this check-in pushed the user up a level.
     */
    public boolean checkIn(String questId) {
        int levelBefore = getLevel();
        Quest q = quests.get(questId);
        activeIds.remove(questId);
        completed.add(0, new HistoryEntry(questId, "Today"));
        totalXp += q.getXp();
        questsDone++;
        return getLevel() > levelBefore;
    }

    // ----- Explore + filters -----

    public FilterState getFilters() {
        return filters;
    }

    public List<Quest> search(FilterState f, String query) {
        List<Quest> result = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        for (Quest quest : quests.values()) {
            if (matches(quest, f) && (q.isEmpty()
                    || quest.getTitle().toLowerCase(Locale.US).contains(q)
                    || quest.getCategory().toLowerCase(Locale.US).contains(q)
                    || quest.getLocation().toLowerCase(Locale.US).contains(q))) {
                result.add(quest);
            }
        }
        return result;
    }

    public int count(FilterState f) {
        return search(f, null).size();
    }

    private boolean matches(Quest q, FilterState f) {
        if (f.category != null && !f.category.equals(q.getCategory())) return false;
        if (!"Any".equals(f.difficulty) && !f.difficulty.equals(q.getDifficulty())) return false;
        if (f.duration != null) {
            int m = q.getDurationMinutes();
            switch (f.duration) {
                case "Under 30 min": if (m > 30) return false; break;
                case "Under 1 hour": if (m > 60) return false; break;
                case "1–2 hours": if (m < 60 || m > 120) return false; break;
                case "Half day": if (m <= 120) return false; break;
                default: break;
            }
        }
        if ("Near me".equals(f.location) && q.isAtHome()) return false;
        if ("At home".equals(f.location) && !q.isAtHome()) return false;
        if ("Solo".equals(f.activityType) && q.isWithFriends()) return false;
        if ("With friends".equals(f.activityType) && !q.isWithFriends()) return false;
        return true;
    }

    // ----- Notifications & achievements -----

    public List<AppNotification> getNotifications() {
        return notifications;
    }

    public boolean hasUnread() {
        for (AppNotification n : notifications) {
            if (!n.isRead()) return true;
        }
        return false;
    }

    public void markAllRead() {
        for (AppNotification n : notifications) {
            n.setRead(true);
        }
    }

    public List<Achievement> getAchievements() {
        return achievements;
    }

    public int getUnlockedCount() {
        int c = 0;
        for (Achievement a : achievements) {
            if (a.isUnlocked()) c++;
        }
        return c;
    }

    // ----- User -----

    public void signUp(String firstName, String email) {
        this.firstName = firstName;
        this.lastName = "";
        this.email = email;
    }

    public void logIn(String email) {
        this.email = email;
    }

    public String getFirstName() { return firstName; }

    public String getFullName() {
        return lastName.isEmpty() ? firstName : firstName + " " + lastName;
    }

    public String getInitial() {
        return firstName.isEmpty() ? "?" : firstName.substring(0, 1).toUpperCase(Locale.US);
    }

    public String getEmail() { return email; }
    public String getMemberSince() { return memberSince; }
    public int getTotalXp() { return totalXp; }
    public int getStreakDays() { return streakDays; }
    public int getOfflineHours() { return offlineHours; }
    public int getQuestsDone() { return questsDone; }

    public int getLevel() {
        return BASE_LEVEL + totalXp / XP_PER_LEVEL;
    }

    public int getXpIntoLevel() {
        return totalXp % XP_PER_LEVEL;
    }

    public int getXpPerLevel() {
        return XP_PER_LEVEL;
    }

    public String getLevelTitle() {
        int level = getLevel();
        if (level < 5) return "Explorer";
        if (level < 10) return "Trailblazer";
        return "Pathfinder";
    }
}
