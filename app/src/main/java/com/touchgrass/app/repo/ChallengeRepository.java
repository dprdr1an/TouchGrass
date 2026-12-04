package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.Challenge;

import java.util.List;

/** Community challenges. Blocking: call from a background task. */
public interface ChallengeRepository {

    /** Challenges running now. */
    List<Challenge> active() throws ApiException;

    /** Challenges the user has joined (and not left). */
    List<Challenge> joined() throws ApiException;

    Challenge detail(String challengeId) throws ApiException;

    /** Joins; repeating it is harmless. Returns the updated challenge. */
    Challenge join(String challengeId) throws ApiException;

    /** Leaves; repeating it is harmless. */
    void leave(String challengeId) throws ApiException;
}
