package com.touchgrass.app.location;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Looper;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * {@link LocationSource} on the platform LocationManager (no Play services needed). Requests a
 * single update and stops listening as soon as it has one or the timeout passes.
 */
public final class PlatformLocationSource implements LocationSource {

    /** A last-known fix younger than this is good enough for "parks near me". */
    private static final long MAX_LAST_KNOWN_AGE_MS = 10 * 60 * 1000L;

    private final Context context;

    public PlatformLocationSource(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public boolean hasPermission() {
        return granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private boolean granted(String permission) {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission") // checked by hasPermission()
    @SuppressWarnings("deprecation") // requestSingleUpdate is the only one-shot API before Android 11
    @Override
    public Fix currentLocation(long timeoutMillis) {
        if (!hasPermission()) return null;
        LocationManager lm = context.getSystemService(LocationManager.class);
        if (lm == null) return null;
        String provider = pickProvider(lm);
        if (provider == null) return null;

        Location recent = lm.getLastKnownLocation(provider);
        if (recent != null && System.currentTimeMillis() - recent.getTime() < MAX_LAST_KNOWN_AGE_MS) {
            return new Fix(recent.getLatitude(), recent.getLongitude());
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Location> result = new AtomicReference<>();
        CancellationSignal cancel = new CancellationSignal();
        LocationListener listener = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lm.getCurrentLocation(provider, cancel, Runnable::run, location -> {
                result.set(location);
                latch.countDown();
            });
        } else {
            listener = new SingleListener(result, latch);
            lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
        }
        try {
            latch.await(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            cancel.cancel();
            if (listener != null) lm.removeUpdates(listener);
        }
        Location fix = result.get();
        if (fix == null) fix = recent;
        return fix == null ? null : new Fix(fix.getLatitude(), fix.getLongitude());
    }

    private String pickProvider(LocationManager lm) {
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) return LocationManager.NETWORK_PROVIDER;
        // Approximate-only grants can use GPS from Android 12; before that GPS needs FINE.
        boolean gpsAllowed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                || granted(Manifest.permission.ACCESS_FINE_LOCATION);
        if (gpsAllowed && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) return LocationManager.GPS_PROVIDER;
        return null;
    }

    /** Implements every callback explicitly: pre-Android 11 devices have no default methods here. */
    @SuppressWarnings("deprecation")
    private static final class SingleListener implements LocationListener {
        private final AtomicReference<Location> result;
        private final CountDownLatch latch;

        SingleListener(AtomicReference<Location> result, CountDownLatch latch) {
            this.result = result;
            this.latch = latch;
        }

        @Override public void onLocationChanged(Location location) {
            result.set(location);
            latch.countDown();
        }

        @Override public void onStatusChanged(String provider, int status, Bundle extras) { }

        @Override public void onProviderEnabled(String provider) { }

        @Override public void onProviderDisabled(String provider) {
            latch.countDown();
        }
    }
}
