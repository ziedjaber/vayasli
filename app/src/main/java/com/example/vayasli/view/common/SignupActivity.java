package com.example.vayasli.view.common;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.CompoundButtonCompat;

import com.example.vayasli.R;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.view.candidate.OnboardingStep1Activity;

/**
 * Écran d'inscription d'un nouveau candidat avec acceptation des conditions.
 */
public class SignupActivity extends AppCompatActivity {

    private EditText champNomComplet, champEmail, champMotDePasse, champConfirmation;
    private CheckBox caseConditions;
    private TextView txtErreur;
    private ImageView btnVoirMdp1, btnVoirMdp2;
    private LinearLayout btnValider;
    private boolean mdp1Visible = false, mdp2Visible = false;
    private AuthManager gestionAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_signup);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.signup_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        champNomComplet = findViewById(R.id.et_signup_fullname);
        champEmail = findViewById(R.id.et_signup_email);
        champMotDePasse = findViewById(R.id.et_signup_password);
        champConfirmation = findViewById(R.id.et_signup_confirm);
        caseConditions = findViewById(R.id.cb_accept_terms);
        // Supprime la teinte automatique Material 3 pour afficher la coche blanche sur fond bleu
        CompoundButtonCompat.setButtonTintList(caseConditions, null);
        caseConditions.setButtonTintList(null);

        txtErreur = findViewById(R.id.tv_signup_error);
        btnVoirMdp1 = findViewById(R.id.btn_toggle_pwd_1);
        btnVoirMdp2 = findViewById(R.id.btn_toggle_pwd_2);
        btnValider = findViewById(R.id.btn_signup_submit);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        btnVoirMdp1.setOnClickListener(v -> {
            mdp1Visible = !mdp1Visible;
            basculerChampMotDePasse(champMotDePasse, btnVoirMdp1, mdp1Visible);
        });

        btnVoirMdp2.setOnClickListener(v -> {
            mdp2Visible = !mdp2Visible;
            basculerChampMotDePasse(champConfirmation, btnVoirMdp2, mdp2Visible);
        });

        caseConditions.setOnCheckedChangeListener((bouton, coche) -> {
            if (coche) {
                txtErreur.setVisibility(View.GONE);
            }
        });

        btnValider.setOnClickListener(v -> tenterInscription());

        findViewById(R.id.btn_go_login).setOnClickListener(v -> {
            startActivity(new Intent(SignupActivity.this, LoginActivity.class));
            finish();
        });
    }

    private void basculerChampMotDePasse(EditText champ, ImageView icone, boolean visible) {
        if (visible) {
            champ.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
            icone.setImageResource(R.drawable.ic_visibility_off);
        } else {
            champ.setTransformationMethod(PasswordTransformationMethod.getInstance());
            icone.setImageResource(R.drawable.ic_visibility);
        }
        champ.setSelection(champ.getText().length());
    }

    private void tenterInscription() {
        txtErreur.setVisibility(View.GONE);
        String nomComplet = champNomComplet.getText().toString();
        String email = champEmail.getText().toString();
        String motDePasse = champMotDePasse.getText().toString();
        String confirmation = champConfirmation.getText().toString();
        boolean accepte = caseConditions.isChecked();
        if (!accepte) {
            txtErreur.setText("Veuillez accepter les conditions d'utilisation pour créer votre compte.");
            txtErreur.setVisibility(View.VISIBLE);
            return;
        }

        String erreur = gestionAuth.inscrireCandidat(nomComplet, email, motDePasse, confirmation, accepte);
        if (erreur != null) {
            txtErreur.setText(erreur);
            txtErreur.setVisibility(View.VISIBLE);
            return;
        }

        Intent intent = new Intent(SignupActivity.this, OnboardingStep1Activity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
