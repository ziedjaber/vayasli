package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private ImageView btnTogglePassword, iconArrow;
    private TextView tvError, tvBtnLabel;
    private ProgressBar progressLogin;
    private LinearLayout btnSubmit;
    private boolean isPasswordVisible = false;
    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);

        // Si déjà authentifié, redirection immédiate selon le rôle (ADMIN / CANDIDAT)
        if (authManager.isLoggedIn()) {
            authManager.redirectAfterAuth(this);
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.login_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etEmail = findViewById(R.id.et_login_email);
        etPassword = findViewById(R.id.et_login_password);
        btnTogglePassword = findViewById(R.id.btn_toggle_password);
        tvError = findViewById(R.id.tv_login_error);
        progressLogin = findViewById(R.id.progress_login);
        tvBtnLabel = findViewById(R.id.tv_login_btn_label);
        iconArrow = findViewById(R.id.icon_login_arrow);
        btnSubmit = findViewById(R.id.btn_login_submit);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // Boutons de pré-remplissage rapide des comptes de test (Seed)
        findViewById(R.id.btn_demo_candidat).setOnClickListener(v -> {
            etEmail.setText("candidat@vayasli.com");
            etPassword.setText("Candidat123!");
            tvError.setVisibility(View.GONE);
        });

        findViewById(R.id.btn_demo_admin).setOnClickListener(v -> {
            etEmail.setText("admin@vayasli.com");
            etPassword.setText("Admin123!");
            tvError.setVisibility(View.GONE);
        });

        // Afficher / Masquer le mot de passe
        btnTogglePassword.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            if (isPasswordVisible) {
                etPassword.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
                btnTogglePassword.setImageResource(R.drawable.ic_visibility_off);
            } else {
                etPassword.setTransformationMethod(PasswordTransformationMethod.getInstance());
                btnTogglePassword.setImageResource(R.drawable.ic_visibility);
            }
            etPassword.setSelection(etPassword.getText().length());
        });

        // Mot de passe oublié
        findViewById(R.id.btn_forgot_password).setOnClickListener(v -> {
            String currentEmail = etEmail.getText().toString().trim();
            new AlertDialog.Builder(this)
                    .setTitle("Réinitialiser le mot de passe")
                    .setMessage(currentEmail.isEmpty()
                            ? "Saisissez d'abord votre adresse e-mail dans le champ EMAIL pour recevoir un lien de réinitialisation."
                            : "Un lien sécurisé de réinitialisation a été envoyé à " + currentEmail + ".")
                    .setPositiveButton("OK", null)
                    .show();
        });

        // Soumission Connexion avec état de chargement (spinner)
        btnSubmit.setOnClickListener(v -> attemptLogin());

        // Google OAuth -> attribue le rôle CANDIDAT par défaut
        findViewById(R.id.btn_google_oauth).setOnClickListener(v -> {
            setLoading(true);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                AuthManager.AuthResult res = authManager.loginWithGoogleOAuth(
                        "google.candidat@vayasli.com", "Candidat Google");
                setLoading(false);
                if (res.success) {
                    Toast.makeText(this, "Connecté avec Google (Rôle: CANDIDAT)", Toast.LENGTH_SHORT).show();
                    authManager.redirectAfterAuth(this);
                }
            }, 400);
        });

        // Lien vers Signup
        findViewById(R.id.btn_go_signup).setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, SignupActivity.class)));
    }

    private void attemptLogin() {
        tvError.setVisibility(View.GONE);
        String email = etEmail.getText().toString();
        String password = etPassword.getText().toString();

        setLoading(true);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            AuthManager.AuthResult result = authManager.login(email, password);
            setLoading(false);

            if (!result.success) {
                tvError.setText(result.errorMessage);
                tvError.setVisibility(View.VISIBLE);
                return;
            }

            authManager.redirectAfterAuth(this);
        }, 350);
    }

    private void setLoading(boolean loading) {
        btnSubmit.setEnabled(!loading);
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        iconArrow.setVisibility(loading ? View.GONE : View.VISIBLE);
        tvBtnLabel.setText(loading ? "Connexion en cours..." : "Se connecter");
    }
}
