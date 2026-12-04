package com.touchgrass.app.api;

import java.io.IOException;
import java.util.Map;

/** Minimal HTTP abstraction so the API client can be unit-tested with a fake. */
public interface HttpTransport {

    final class Request {
        public final String method;
        public final String url;
        public final Map<String, String> headers;
        /** UTF-8 JSON body, or null. */
        public final String body;

        public Request(String method, String url, Map<String, String> headers, String body) {
            this.method = method;
            this.url = url;
            this.headers = headers;
            this.body = body;
        }
    }

    final class Response {
        public final int status;
        public final String body;
        public final String requestId;

        public Response(int status, String body, String requestId) {
            this.status = status;
            this.body = body;
            this.requestId = requestId;
        }
    }

    /** Performs the request. Throws IOException only for connectivity problems. */
    Response execute(Request request) throws IOException;
}
