package com.touchgrass.app;

import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.location.LocationSource;
import com.touchgrass.app.repo.AuthRepository;
import com.touchgrass.app.repo.ChallengeRepository;
import com.touchgrass.app.repo.PlacesRepository;
import com.touchgrass.app.repo.ProfileRepository;
import com.touchgrass.app.repo.ProgressRepository;
import com.touchgrass.app.repo.QuestRepository;

/** The app's dependencies. Tests can build one with fake repositories. */
public final class AppContainer {

    public final AuthRepository auth;
    public final QuestRepository quests;
    public final ProfileRepository profile;
    public final ProgressRepository progress;
    public final ChallengeRepository challenges;
    public final PlacesRepository places;
    /** One-shot foreground location, used only when the user taps "Use my location". */
    public final LocationSource location;
    /** Explore filters: UI state for this app session (not persisted). */
    public final FilterState filters = new FilterState();

    public AppContainer(AuthRepository auth, QuestRepository quests, ProfileRepository profile,
                        ProgressRepository progress, ChallengeRepository challenges, PlacesRepository places,
                        LocationSource location) {
        this.auth = auth;
        this.quests = quests;
        this.profile = profile;
        this.progress = progress;
        this.challenges = challenges;
        this.places = places;
        this.location = location;
    }
}
