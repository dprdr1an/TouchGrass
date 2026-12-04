package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.touchgrass.app.R;
import com.touchgrass.app.TouchGrassApp;

/** Launch screen: restores a saved session, or introduces the app and leads to Sign Up / Log In. */
public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Session restore: a stored refresh token means the user is still signed in. The first
        // API call exchanges it for a fresh access token; if the server rejects it, the app
        // returns here (see TouchGrassApp's session listener).
        if (TouchGrassApp.container(this).auth.hasSession()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_welcome);

        findViewById(R.id.btn_get_started).setOnClickListener(v -> openAuth(AuthActivity.MODE_SIGN_UP));
        findViewById(R.id.btn_have_account).setOnClickListener(v -> openAuth(AuthActivity.MODE_LOG_IN));
    }

    private void openAuth(String mode) {
        Intent i = new Intent(this, AuthActivity.class);
        i.putExtra(AuthActivity.EXTRA_MODE, mode);
        startActivity(i);
    }
}
