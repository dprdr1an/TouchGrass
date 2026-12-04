package com.touchgrass.app.api;

import java.util.Collections;
import java.util.Map;

/**
 * A failed API call. Either a server error envelope (code + message + field details) or a
 * connectivity problem (code NETWORK_ERROR, status 0).
 */
public class ApiException extends Exception {

    public static final String NETWORK_ERROR = "NETWORK_ERROR";
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String INVALID_RESPONSE = "INVALID_RESPONSE";

    private final int status;
    private final String code;
    private final Map<String, String> fieldErrors;
    private final String requestId;

    public ApiException(int status, String code, String message, Map<String, String> fieldErrors, String requestId) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors == null ? Collections.<String, String>emptyMap() : fieldErrors;
        this.requestId = requestId;
    }

    public static ApiException network(Throwable cause) {
        ApiException e = new ApiException(0, NETWORK_ERROR, "Network unavailable", null, null);
        e.initCause(cause);
        return e;
    }

    public static ApiException unauthorized() {
        return new ApiException(401, UNAUTHORIZED, "Please sign in again.", null, null);
    }

    public int getStatus() { return status; }
    public String getCode() { return code; }
    /** Field name -> message, from VALIDATION_ERROR details. */
    public Map<String, String> getFieldErrors() { return fieldErrors; }
    public String getRequestId() { return requestId; }

    public boolean isNetworkError() { return NETWORK_ERROR.equals(code); }
    public boolean isUnauthorized() { return status == 401; }
    public boolean isServerError() { return status >= 500; }
    public boolean is(String errorCode) { return errorCode.equals(code); }
}
