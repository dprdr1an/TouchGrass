package com.touchgrass.app.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.touchgrass.app.api.ApiException;

import org.junit.Test;

public class ErrorMessagesTest {

    private static ApiException e(int status, String code) {
        return new ApiException(status, code, "raw server text", null, "req");
    }

    @Test
    public void requestFormatErrorsAreNeverShownAsRawServerText() {
        assertTrue(ErrorMessages.isRequestFormatError(e(415, "UNSUPPORTED_MEDIA_TYPE")));
        assertTrue(ErrorMessages.isRequestFormatError(e(400, "BAD_REQUEST")));
        assertTrue(ErrorMessages.isRequestFormatError(e(413, "PAYLOAD_TOO_LARGE")));
    }

    @Test
    public void userFacingErrorsKeepTheirOwnText() {
        assertFalse(ErrorMessages.isRequestFormatError(e(409, "QUEST_EXPIRED")));
        assertFalse(ErrorMessages.isRequestFormatError(e(400, "VALIDATION_ERROR")));
        assertFalse(ErrorMessages.isRequestFormatError(e(429, "RATE_LIMITED")));
    }
}
