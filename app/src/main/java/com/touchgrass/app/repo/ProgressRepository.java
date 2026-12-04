package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.OutdoorSession;
import com.touchgrass.app.model.WeeklyProgress;

/** Weekly progress and the self-reported outdoor-session timer. Blocking: call from a background task. */
public interface ProgressRepository {

    /** The current week in the user's timezone. */
    WeeklyProgress week() throws ApiException;

    /** Starts a session, or returns the one already running (the server allows one at a time). */
    OutdoorSession startSession() throws ApiException;

    /** Stops a session. Repeating it returns the same finished session. */
    OutdoorSession finishSession(String sessionId) throws ApiException;
}
