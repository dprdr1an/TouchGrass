package com.touchgrass.app.util;

import android.content.Context;

import com.touchgrass.app.R;
import com.touchgrass.app.api.ApiException;

/** User-facing text for a failed request. */
public final class ErrorMessages {

    private ErrorMessages() { }

    public static String of(Context context, ApiException e) {
        if (e.isNetworkError()) return context.getString(R.string.error_network);
        if (e.isServerError() || "INTERNAL".equals(e.getCode()) || ApiException.INVALID_RESPONSE.equals(e.getCode())) {
            return context.getString(R.string.error_server);
        }
        String message = e.getMessage();
        return message == null || message.isEmpty() ? context.getString(R.string.error_server) : message;
    }
}
