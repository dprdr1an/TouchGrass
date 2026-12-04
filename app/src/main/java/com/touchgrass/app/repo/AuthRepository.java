package com.touchgrass.app.repo;

import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.model.UserProfile;

/** Sign-up, sign-in, sign-out. Blocking: call from a background task. */
public interface AuthRepository {

    UserProfile register(String firstName, String email, String password, String timezone) throws ApiException;

    UserProfile login(String email, String password) throws ApiException;

    /** Revokes the session on the server (best effort) and always clears it locally. */
    void logout();

    /** Permanently deletes the account after confirming the password; clears the session. */
    void deleteAccount(String password) throws ApiException;

    boolean hasSession();
}
