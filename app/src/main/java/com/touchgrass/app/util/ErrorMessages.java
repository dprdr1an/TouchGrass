package com.touchgrass.app.util;

import android.content.Context;

import com.touchgrass.app.R;
import com.touchgrass.app.api.ApiException;

/** User-facing text for a failed request. */
public final class ErrorMessages {

    /**
     * Codes that mean the app sent a request the server couldn't read (wrong content type, missing
     * or broken body, too large). Their server text is written for developers, so users never see it.
     */
    private static final String[] REQUEST_FORMAT_CODES = {"UNSUPPORTED_MEDIA_TYPE", "BAD_REQUEST", "PAYLOAD_TOO_LARGE"};

    /** Check-in failures whose server text is already written for users. */
    private static final String[] CHECK_IN_USER_CODES = {"QUEST_EXPIRED", "QUEST_UNAVAILABLE", "NOT_FOUND", "RATE_LIMITED"};

    private ErrorMessages() { }

    public static String of(Context context, ApiException e) {
        if (e.isNetworkError()) return context.getString(R.string.error_network);
        if (e.isServerError() || "INTERNAL".equals(e.getCode()) || ApiException.INVALID_RESPONSE.equals(e.getCode())) {
            return context.getString(R.string.error_server);
        }
        if (isRequestFormatError(e)) return context.getString(R.string.error_request);
        String message = e.getMessage();
        return message == null || message.isEmpty() ? context.getString(R.string.error_server) : message;
    }

    /**
     * Text for a failed check-in. The quest is still active whenever this is shown (the server
     * completes a quest only in a successful response), so the message says so and invites a retry.
     */
    public static String checkInFailure(Context context, ApiException e) {
        if (e.isNetworkError()) return context.getString(R.string.check_in_failed_network);
        for (String code : CHECK_IN_USER_CODES) {
            if (code.equals(e.getCode()) && e.getMessage() != null && !e.getMessage().isEmpty()) return e.getMessage();
        }
        return context.getString(R.string.check_in_failed);
    }

    static boolean isRequestFormatError(ApiException e) {
        for (String code : REQUEST_FORMAT_CODES) {
            if (code.equals(e.getCode())) return true;
        }
        return false;
    }
}
