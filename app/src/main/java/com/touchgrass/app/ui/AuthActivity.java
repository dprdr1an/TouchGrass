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
import com.touchgrass.app.TouchGrassApp;
import com.touchgrass.app.api.ApiException;
import com.touchgrass.app.async.TaskScope;
import com.touchgrass.app.async.Tasks;
import com.touchgrass.app.model.UserProfile;
import com.touchgrass.app.repo.AuthRepository;
import com.touchgrass.app.util.ErrorMessages;
import com.touchgrass.app.util.TimeFormat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Sign Up and Log In share one screen with a segmented switch at the top. Input is checked
 * on the device first, then by the server; server field errors are shown inline.
 */
public class AuthActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    public static final String MODE_SIGN_UP = "sign_up";
    public static final String MODE_LOG_IN = "log_in";
    private static final String STATE_SIGN_UP = "is_sign_up";
    private static final int MINIMUM_AGE = 13;

    private final TaskScope tasks = new TaskScope();
    private boolean isSignUp = true;
    private boolean submitting = false;

    private TextView eyebrow, title, subtitle, tabSignUp, tabLogIn, submitText, formError;
    private View groupFirstName, groupBirthday, groupConfirm, submitButton, submitProgress;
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
        submitButton = findViewById(R.id.btn_submit);
        submitProgress = findViewById(R.id.submit_progress);
        formError = findViewById(R.id.tv_form_error);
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
        submitButton.setOnClickListener(v -> submit());

        setMode(isSignUp);
    }

    @Override
    protected void onDestroy() {
        tasks.cancelAll();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_SIGN_UP, isSignUp);
    }

    private void setMode(boolean signUp) {
        if (submitting) return;
        isSignUp = signUp;
        eyebrow.setText(signUp ? R.string.signup_eyebrow : R.string.login_eyebrow);
        title.setText(signUp ? R.string.signup_title : R.string.login_title);
        subtitle.setText(signUp ? R.string.signup_subtitle : R.string.login_subtitle);
        submitText.setText(signUp ? R.string.create_account : R.string.log_in);

        int visibility = signUp ? View.VISIBLE : View.GONE;
        groupFirstName.setVisibility(visibility);
        groupBirthday.setVisibility(visibility);
        groupConfirm.setVisibility(visibility);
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

    /** Age check on the device only. The birthday is never sent or stored (data minimisation). */
    private boolean isOldEnough() {
        Calendar cutoff = Calendar.getInstance();
        cutoff.add(Calendar.YEAR, -MINIMUM_AGE);
        return !birthday.after(cutoff);
    }

    private void clearErrors() {
        etFirstName.setError(null);
        etBirthday.setError(null);
        etEmail.setError(null);
        etPassword.setError(null);
        etConfirm.setError(null);
        formError.setVisibility(View.GONE);
    }

    private void submit() {
        if (submitting) return;
        clearErrors();
        String firstName = etFirstName.getText().toString().trim();
        String email = etEmail.getText().toString().trim().toLowerCase(Locale.US);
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
            } else if (!isOldEnough()) {
                etBirthday.setError(getString(R.string.error_age));
                if (firstInvalid == null) firstInvalid = etBirthday;
            }
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError(getString(TextUtils.isEmpty(email) ? R.string.error_required : R.string.error_email));
            if (firstInvalid == null) firstInvalid = etEmail;
        }
        if (isSignUp ? password.length() < 8 : password.isEmpty()) {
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

        setSubmitting(true);
        AuthRepository auth = TouchGrassApp.container(this).auth;
        final boolean signUp = isSignUp;
        tasks.add(Tasks.run(
                () -> signUp
                        ? auth.register(firstName, email, password, TimeFormat.deviceTimeZoneId(TimeZone.getDefault()))
                        : auth.login(email, password),
                new Tasks.Callback<UserProfile>() {
                    @Override public void onSuccess(UserProfile user) {
                        Intent i = new Intent(AuthActivity.this, MainActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        finish();
                    }

                    @Override public void onError(ApiException error) {
                        setSubmitting(false);
                        showServerError(error);
                    }
                }));
    }

    private void setSubmitting(boolean value) {
        submitting = value;
        submitButton.setEnabled(!value);
        submitProgress.setVisibility(value ? View.VISIBLE : View.GONE);
        if (value) submitText.setText(isSignUp ? R.string.creating_account : R.string.signing_in);
        else submitText.setText(isSignUp ? R.string.create_account : R.string.log_in);
    }

    /** Server field errors go next to their fields; anything else above the button. */
    private void showServerError(ApiException error) {
        if (error.is("EMAIL_TAKEN")) {
            etEmail.setError(error.getMessage());
            etEmail.requestFocus();
            return;
        }
        if (error.is("INVALID_CREDENTIALS")) {
            etPassword.setError(error.getMessage());
            etPassword.requestFocus();
            return;
        }
        boolean placed = false;
        for (Map.Entry<String, String> e : error.getFieldErrors().entrySet()) {
            EditText field = fieldFor(e.getKey());
            if (field != null) {
                field.setError(e.getValue());
                placed = true;
            }
        }
        if (!placed) {
            formError.setText(ErrorMessages.of(this, error));
            formError.setVisibility(View.VISIBLE);
        }
    }

    private EditText fieldFor(String apiField) {
        switch (apiField) {
            case "firstName": return etFirstName;
            case "email": return etEmail;
            case "password": return etPassword;
            default: return null;
        }
    }
}
