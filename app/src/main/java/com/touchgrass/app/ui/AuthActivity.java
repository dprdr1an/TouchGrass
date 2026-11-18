package com.touchgrass.app.ui;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.touchgrass.app.R;
import com.touchgrass.app.data.DataRepository;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Sign Up and Log In share one screen with a segmented switch at the top. */
public class AuthActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    public static final String MODE_SIGN_UP = "sign_up";
    public static final String MODE_LOG_IN = "log_in";
    private static final String STATE_SIGN_UP = "is_sign_up";

    private boolean isSignUp = true;

    private TextView eyebrow, title, subtitle, tabSignUp, tabLogIn, submitText;
    private View groupFirstName, groupBirthday, groupConfirm;
    private EditText etFirstName, etBirthday, etEmail, etPassword, etConfirm;
    private final Calendar birthday = Calendar.getInstance();
    private boolean birthdayPicked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        eyebrow = findViewById(R.id.tv_eyebrow);
        title = findViewById(R.id.tv_title);
        subtitle = findViewById(R.id.tv_subtitle);
        tabSignUp = findViewById(R.id.tab_signup);
        tabLogIn = findViewById(R.id.tab_login);
        submitText = findViewById(R.id.tv_submit);
        groupFirstName = findViewById(R.id.group_first_name);
        groupBirthday = findViewById(R.id.group_birthday);
        groupConfirm = findViewById(R.id.group_confirm);
        etFirstName = findViewById(R.id.et_first_name);
        etBirthday = findViewById(R.id.et_birthday);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm);

        if (savedInstanceState != null) {
            isSignUp = savedInstanceState.getBoolean(STATE_SIGN_UP, true);
        } else {
            isSignUp = !MODE_LOG_IN.equals(getIntent().getStringExtra(EXTRA_MODE));
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tabSignUp.setOnClickListener(v -> setMode(true));
        tabLogIn.setOnClickListener(v -> setMode(false));
        etBirthday.setOnClickListener(v -> pickBirthday());
        findViewById(R.id.btn_submit).setOnClickListener(v -> submit());

        setMode(isSignUp);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_SIGN_UP, isSignUp);
    }

    private void setMode(boolean signUp) {
        isSignUp = signUp;
        eyebrow.setText(signUp ? R.string.signup_eyebrow : R.string.login_eyebrow);
        title.setText(signUp ? R.string.signup_title : R.string.login_title);
        subtitle.setText(signUp ? R.string.signup_subtitle : R.string.login_subtitle);
        submitText.setText(signUp ? R.string.create_account : R.string.log_in);

        int visibility = signUp ? View.VISIBLE : View.GONE;
        groupFirstName.setVisibility(visibility);
        groupBirthday.setVisibility(visibility);
        groupConfirm.setVisibility(visibility);
        // When the first-name field is hidden, give the email label the top spacing instead.
        View emailLabel = findViewById(R.id.label_email);
        android.view.ViewGroup.MarginLayoutParams lp =
                (android.view.ViewGroup.MarginLayoutParams) emailLabel.getLayoutParams();
        lp.topMargin = Math.round(getResources().getDisplayMetrics().density * (signUp ? 16 : 20));
        emailLabel.setLayoutParams(lp);

        styleTab(tabSignUp, signUp);
        styleTab(tabLogIn, !signUp);
        clearErrors();
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setBackgroundResource(selected ? R.drawable.bg_segment_thumb : 0);
        tab.setElevation(selected ? getResources().getDisplayMetrics().density * 2 : 0);
        tab.setTextColor(ContextCompat.getColor(this, selected ? R.color.text_primary : R.color.text_muted));
    }

    private void pickBirthday() {
        Calendar initial = Calendar.getInstance();
        if (birthdayPicked) {
            initial = birthday;
        } else {
            initial.set(2000, Calendar.JANUARY, 1);
        }
        DatePickerDialog dialog = new DatePickerDialog(this, (picker, year, month, day) -> {
            birthday.set(year, month, day);
            birthdayPicked = true;
            etBirthday.setText(new SimpleDateFormat("MMMM d, yyyy", Locale.US).format(birthday.getTime()));
            etBirthday.setError(null);
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void clearErrors() {
        etFirstName.setError(null);
        etBirthday.setError(null);
        etEmail.setError(null);
        etPassword.setError(null);
        etConfirm.setError(null);
    }

    private void submit() {
        clearErrors();
        String firstName = etFirstName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirm = etConfirm.getText().toString();
        EditText firstInvalid = null;

        if (isSignUp) {
            if (TextUtils.isEmpty(firstName)) {
                etFirstName.setError(getString(R.string.error_required));
                firstInvalid = etFirstName;
            }
            if (!birthdayPicked) {
                etBirthday.setError(getString(R.string.error_required));
                if (firstInvalid == null) firstInvalid = etBirthday;
            }
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError(getString(TextUtils.isEmpty(email) ? R.string.error_required : R.string.error_email));
            if (firstInvalid == null) firstInvalid = etEmail;
        }
        if (password.length() < 8) {
            etPassword.setError(getString(TextUtils.isEmpty(password) ? R.string.error_required : R.string.error_password));
            if (firstInvalid == null) firstInvalid = etPassword;
        }
        if (isSignUp && !confirm.equals(password)) {
            etConfirm.setError(getString(R.string.error_confirm));
            if (firstInvalid == null) firstInvalid = etConfirm;
        }

        if (firstInvalid != null) {
            if (firstInvalid != etBirthday) firstInvalid.requestFocus();
            return;
        }

        if (isSignUp) {
            DataRepository.get().signUp(firstName, email);
        } else {
            DataRepository.get().logIn(email);
        }
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
