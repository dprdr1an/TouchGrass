package com.touchgrass.app.testing;

import com.touchgrass.app.api.HttpTransport;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Scripted HTTP: answers each request with a handler; records what was sent. */
public final class FakeTransport implements HttpTransport {

    public interface Handler {
        Response handle(Request request) throws IOException;
    }

    public final List<Request> requests = Collections.synchronizedList(new ArrayList<>());
    private volatile Handler handler;

    public FakeTransport(Handler handler) {
        this.handler = handler;
    }

    public void setHandler(Handler handler) {
        this.handler = handler;
    }

    @Override
    public Response execute(Request request) throws IOException {
        requests.add(request);
        return handler.handle(request);
    }

    public long count(String method, String pathSuffix) {
        synchronized (requests) {
            return requests.stream().filter(r -> r.method.equals(method) && r.url.contains(pathSuffix)).count();
        }
    }

    public static Response json(int status, String body) {
        return new Response(status, body, "req-test");
    }
}
