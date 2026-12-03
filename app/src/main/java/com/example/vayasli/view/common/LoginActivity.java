package com.example.vayasli.view.common;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.repository.AuthManager;

/**
 * Écran de connexion (Candidat ou Administrateur).
 */
public class LoginActivity extends AppCompatActivity {

    private EditText champEmail, champMotDePasse;
    private ImageView btnAfficherMotDePasse;
    private TextView txtErreur;
    private LinearLayout btnValider;
    private boolean motDePasseVisible = false;
    private AuthManager gestionAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.login_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        champEmail = findViewById(R.id.et_login_email);
        champMotDePasse = findViewById(R.id.et_login_password);
        btnAfficherMotDePasse = findViewById(R.id.btn_toggle_password);
        txtErreur = findViewById(R.id.tv_login_error);
        btnValider = findViewById(R.id.btn_login_submit);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // Accès rapide au compte Administrateur
        View btnAdminRapide = findViewById(R.id.btn_demo_admin);
        if (btnAdminRapide != null) {
            btnAdminRapide.setOnClickListener(v -> {
                champEmail.setText("admin@vayasli.com");
                champMotDePasse.setText("Admin123!");
                txtErreur.setVisibility(View.GONE);
            });
        }

        // Afficher ou masquer le mot de passe
        btnAfficherMotDePasse.setOnClickListener(v -> {
            motDePasseVisible = !motDePasseVisible;
            if (motDePasseVisible) {
                champMotDePasse.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
                btnAfficherMotDePasse.setImageResource(R.drawable.ic_visibility_off);
            } else {
                champMotDePasse.setTransformationMethod(PasswordTransformationMethod.getInstance());
                btnAfficherMotDePasse.setImageResource(R.drawable.ic_visibility);
            }
            champMotDePasse.setSelection(champMotDePasse.getText().length());
        });

        btnValider.setOnClickListener(v -> tenterConnexion());

        findViewById(R.id.btn_go_signup).setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, SignupActivity.class)));
    }

    private void tenterConnexion() {
        txtErreur.setVisibility(View.GONE);
        String email = champEmail.getText().toString();
        String motDePasse = champMotDePasse.getText().toString();

        String erreur = gestionAuth.connecter(email, motDePasse);
        if (erreur != null) {
            txtErreur.setText(erreur);
            txtErreur.setVisibility(View.VISIBLE);
            return;
        }

        gestionAuth.redirigerApresConnexion(this);
    }
}
