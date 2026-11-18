# Touch Grass — MCO2 Interactive Prototype

Native Android app (Java + XML layouts) recreating the Touch Grass Figma prototype.
All data is dummy data held in memory (`data/DataRepository.java`), so actions such as
accepting or checking in to a quest update every screen until the app is closed.

**Requirements:** Android Studio (Ladybug or newer), compileSdk 35, minSdk 26.
Open the `TouchGrass` folder in Android Studio, let Gradle sync, then Run ▶.

## Screens

| Screen | Class | Layout |
|---|---|---|
| Welcome | `ui/WelcomeActivity` | `activity_welcome.xml` |
| Sign Up / Log In | `ui/AuthActivity` | `activity_auth.xml` |
| Home (tab) | `ui/HomeFragment` | `fragment_home.xml` |
| Explore (tab) | `ui/ExploreFragment` | `fragment_explore.xml` |
| My Quests (tab) | `ui/MyQuestsFragment` | `fragment_my_quests.xml` |
| Profile (tab) | `ui/ProfileFragment` | `fragment_profile.xml` |
| Quest Detail | `ui/QuestDetailActivity` | `activity_quest_detail.xml` |
| Filters | `ui/FiltersActivity` | `activity_filters.xml` |
| Notifications | `ui/NotificationsActivity` | `activity_notifications.xml` |
| Achievements | `ui/AchievementsActivity` | `activity_achievements.xml` |

`ui/MainActivity` hosts the four tabs and the bottom navigation bar.

## Navigation map

- **Welcome** → Get Started → Sign Up · I already have an account → Log In
- **Sign Up / Log In** → segmented switch toggles the form; fields are validated
  (required, email format, 8+ character password, matching confirmation, birthday picker) → Home
- **Bottom navigation** (Home · Explore · My Quests · Profile) on every main screen; Back returns to Home
- **Home** → avatar / level card → Profile · See all → Explore · quest card → Quest Detail · Up Next → Quest Detail
- **Explore** → search box and category chips filter the list live · filter button → Filters ·
  bell → Notifications · quest card → Quest Detail
- **Filters** → one choice per section, live "Show N quests" count · Clear all · Show N quests applies and returns
- **Quest Detail** → Accept Quest (adds it to My Quests) → button becomes Check In → completes the quest and awards XP
- **My Quests** → Active / Completed / Expired tabs · Check In completes the in-progress quest
- **Profile** → View all / any badge → Achievements · Recent win → Quest Detail · Log out → Welcome
- **Notifications** → tap to open the related quest, My Quests or Achievements · Mark all read

## Assets

- Fonts: Nunito (headings) and DM Sans (body), SIL Open Font License, bundled in `res/font`.
- Photo: "Photo by Kitera Dent · Unsplash" (credited on the Quest Detail screen).
- Illustration and icons are vector drawables (`res/drawable`).
