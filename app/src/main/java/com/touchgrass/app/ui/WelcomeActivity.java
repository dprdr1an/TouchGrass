package com.touchgrass.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.touchgrass.app.R;

/** Launch screen: introduces the app and leads to Sign Up or Log In. */
public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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
