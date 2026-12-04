package com.touchgrass.app.location;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PermissionFlowTest {

    @Test
    public void grantedFetchesLocation() {
        assertEquals(PermissionFlow.Outcome.GRANTED, PermissionFlow.afterRequest(true, false));
    }

    @Test
    public void deniedOnceCanAskAgain() {
        assertEquals(PermissionFlow.Outcome.DENIED, PermissionFlow.afterRequest(false, true));
    }

    @Test
    public void deniedWithoutRationaleNeedsSettings() {
        assertEquals(PermissionFlow.Outcome.PERMANENTLY_DENIED, PermissionFlow.afterRequest(false, false));
    }
}
