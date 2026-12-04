package com.touchgrass.app;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.touchgrass.app.api.ApiClient;
import com.touchgrass.app.api.UrlConnectionTransport;
import com.touchgrass.app.location.PlatformLocationSource;
import com.touchgrass.app.repo.RemoteAuthRepository;
import com.touchgrass.app.repo.RemoteChallengeRepository;
import com.touchgrass.app.repo.RemotePlacesRepository;
import com.touchgrass.app.repo.RemoteProfileRepository;
import com.touchgrass.app.repo.RemoteProgressRepository;
import com.touchgrass.app.repo.RemoteQuestRepository;
import com.touchgrass.app.session.KeystoreTokenStore;
import com.touchgrass.app.session.SessionManager;
import com.touchgrass.app.ui.WelcomeActivity;

import java.time.Clock;

public class TouchGrassApp extends Application {

    private static AppContainer override;
    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        SessionManager session = new SessionManager(new KeystoreTokenStore(this), Clock.systemUTC());
        ApiClient api = new ApiClient(BuildConfig.API_BASE_URL, new UrlConnectionTransport(), session);
        container = new AppContainer(new RemoteAuthRepository(api, session), new RemoteQuestRepository(api),
                new RemoteProfileRepository(api), new RemoteProgressRepository(api), new RemoteChallengeRepository(api),
                new RemotePlacesRepository(api), new PlatformLocationSource(this));

        // The server rejected the session (revoked, expired, account deleted): back to sign-in.
        Handler main = new Handler(Looper.getMainLooper());
        session.setListener(() -> main.post(() -> {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
            Intent i = new Intent(this, WelcomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        }));
    }

    public static AppContainer container(Context context) {
        if (override != null) return override;
        return ((TouchGrassApp) context.getApplicationContext()).container;
    }

    /** Instrumented UI tests install fakes here before launching an activity. */
    public static void setContainerForTests(AppContainer testContainer) {
        override = testContainer;
    }
}
