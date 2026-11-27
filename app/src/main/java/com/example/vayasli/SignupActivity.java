package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class SignupActivity extends AppCompatActivity {

    private EditText etFullName, etEmail, etPassword, etConfirm;
    private CheckBox cbAcceptTerms;
    private TextView tvError, tvStrength, tvBtnLabel;
    private View bar1, bar2, bar3, bar4;
    private ProgressBar progressSignup;
    private ImageView iconArrow, btnToggle1, btnToggle2;
    private LinearLayout btnSubmit;
    private boolean pwd1Visible = false, pwd2Visible = false;
    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_signup);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.signup_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etFullName = findViewById(R.id.et_signup_fullname);
        etEmail = findViewById(R.id.et_signup_email);
        etPassword = findViewById(R.id.et_signup_password);
        etConfirm = findViewById(R.id.et_signup_confirm);
        cbAcceptTerms = findViewById(R.id.cb_accept_terms);
        tvError = findViewById(R.id.tv_signup_error);
        tvStrength = findViewById(R.id.tv_password_strength);
        bar1 = findViewById(R.id.strength_bar_1);
        bar2 = findViewById(R.id.strength_bar_2);
        bar3 = findViewById(R.id.strength_bar_3);
        bar4 = findViewById(R.id.strength_bar_4);
        progressSignup = findViewById(R.id.progress_signup);
        tvBtnLabel = findViewById(R.id.tv_signup_btn_label);
        iconArrow = findViewById(R.id.icon_signup_arrow);
        btnToggle1 = findViewById(R.id.btn_toggle_pwd_1);
        btnToggle2 = findViewById(R.id.btn_toggle_pwd_2);
        btnSubmit = findViewById(R.id.btn_signup_submit);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        btnToggle1.setOnClickListener(v -> {
            pwd1Visible = !pwd1Visible;
            togglePasswordField(etPassword, btnToggle1, pwd1Visible);
        });

        btnToggle2.setOnClickListener(v -> {
            pwd2Visible = !pwd2Visible;
            togglePasswordField(etConfirm, btnToggle2, pwd2Visible);
        });

        etPassword.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePasswordStrength(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnSubmit.setOnClickListener(v -> attemptSignup());

        findViewById(R.id.btn_go_login).setOnClickListener(v -> {
            startActivity(new Intent(SignupActivity.this, LoginActivity.class));
            finish();
        });
    }

    private void togglePasswordField(EditText field, ImageView icon, boolean visible) {
        if (visible) {
            field.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
            icon.setImageResource(R.drawable.ic_visibility_off);
        } else {
            field.setTransformationMethod(PasswordTransformationMethod.getInstance());
            icon.setImageResource(R.drawable.ic_visibility);
        }
        field.setSelection(field.getText().length());
    }

    private void updatePasswordStrength(String pwd) {
        int score = 0;
        if (pwd.length() >= 8) score++;
        if (pwd.matches(".*[A-Z].*") && pwd.matches(".*[a-z].*")) score++;
        if (pwd.matches(".*\\d.*")) score++;
        if (pwd.matches(".*[^a-zA-Z0-9].*")) score++;

        int inactive = Color.parseColor("#E2E8F0");
        int activeColor;
        String label;

        if (pwd.isEmpty()) {
            activeColor = inactive;
            label = "Force du mot de passe : En attente";
        } else if (score <= 1) {
            activeColor = Color.parseColor("#EF4444");
            label = "Force du mot de passe : Faible";
        } else if (score == 2) {
            activeColor = Color.parseColor("#F59E0B");
            label = "Force du mot de passe : Moyen";
        } else if (score == 3) {
            activeColor = Color.parseColor("#1D4ED8");
            label = "Force du mot de passe : Bon";
        } else {
            activeColor = Color.parseColor("#10B981");
            label = "Force du mot de passe : Très fort";
        }

        View[] bars = {bar1, bar2, bar3, bar4};
        for (int i = 0; i < bars.length; i++) {
            bars[i].setBackgroundColor(i < score ? activeColor : inactive);
        }
        tvStrength.setText(label);
        tvStrength.setTextColor(pwd.isEmpty() ? Color.parseColor("#64748B") : activeColor);
    }

    private void attemptSignup() {
        tvError.setVisibility(View.GONE);
        String fullName = etFullName.getText().toString();
        String email = etEmail.getText().toString();
        String password = etPassword.getText().toString();
        String confirm = etConfirm.getText().toString();
        boolean accepted = cbAcceptTerms.isChecked();

        setLoading(true);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            AuthManager.AuthResult result = authManager.signupCandidat(fullName, email, password, confirm, accepted);
            setLoading(false);

            if (!result.success) {
                tvError.setText(result.errorMessage);
                tvError.setVisibility(View.VISIBLE);
                return;
            }

            // Rôle CANDIDAT + onboardingCompleted: false -> Redirection immédiate vers Step 1 of 4
            Intent intent = new Intent(SignupActivity.this, OnboardingStep1Activity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        }, 400);
    }

    private void setLoading(boolean loading) {
        btnSubmit.setEnabled(!loading);
        progressSignup.setVisibility(loading ? View.VISIBLE : View.GONE);
        iconArrow.setVisibility(loading ? View.GONE : View.VISIBLE);
        tvBtnLabel.setText(loading ? "Création du compte..." : "Créer mon compte");
    }
}
