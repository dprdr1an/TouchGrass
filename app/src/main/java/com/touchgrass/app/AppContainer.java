package com.touchgrass.app;

import com.touchgrass.app.data.FilterState;
import com.touchgrass.app.repo.AuthRepository;
import com.touchgrass.app.repo.ProfileRepository;
import com.touchgrass.app.repo.QuestRepository;

/** The app's dependencies. Tests can build one with fake repositories. */
public final class AppContainer {

    public final AuthRepository auth;
    public final QuestRepository quests;
    public final ProfileRepository profile;
    /** Explore filters: UI state for this app session (not persisted). */
    public final FilterState filters = new FilterState();

    public AppContainer(AuthRepository auth, QuestRepository quests, ProfileRepository profile) {
        this.auth = auth;
        this.quests = quests;
        this.profile = profile;
    }
}
