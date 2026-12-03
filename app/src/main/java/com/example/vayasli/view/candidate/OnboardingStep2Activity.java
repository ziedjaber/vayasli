package com.example.vayasli.view.candidate;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.repository.MobilityRepository;
import com.example.vayasli.util.VayasliDialogHelper;

/**
 * Étape 2 de l'onboarding : niveau d'études et ville cible.
 */
public class OnboardingStep2Activity extends AppCompatActivity {

    private TextView txtNiveauEtudes, txtVilleCible;
    private String paysSelectionne = "France";
    private String[] villesCibles;

    private final String[] niveauxEtudes = {
            "Licence",
            "Master",
            "Doctorat",
            "Cours de langue",
            "Jeune actif / Emploi"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AuthManager.getInstance(this).exigerConnexion(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step2);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step2_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        String paysRecu = getIntent().getStringExtra("pays");
        if (paysRecu != null && !paysRecu.trim().isEmpty()) {
            paysSelectionne = paysRecu.trim();
        }
        villesCibles = MobilityRepository.getVillesPourPays(paysSelectionne);

        txtNiveauEtudes = findViewById(R.id.tv_education_value);
        txtVilleCible = findViewById(R.id.tv_city_value);

        txtNiveauEtudes.setText("Master");
        txtVilleCible.setText(villesCibles[0]);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                VayasliDialogHelper.afficherInfo(this,
                        "AIDE • ÉTAPE 2/4",
                        "Votre projet d'études",
                        "Indiquez votre niveau d'études ou projet professionnel ainsi que votre ville cible en " + paysSelectionne + ".",
                        "Compris"));

        findViewById(R.id.selector_education).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Niveau d'études")
                        .setItems(niveauxEtudes, (dialog, index) -> txtNiveauEtudes.setText(niveauxEtudes[index]))
                        .show());

        findViewById(R.id.selector_city).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Ville cible (" + paysSelectionne + ")")
                        .setItems(villesCibles, (dialog, index) -> txtVilleCible.setText(villesCibles[index]))
                        .show());

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            Intent intent = new Intent(OnboardingStep2Activity.this, OnboardingStep3Activity.class);
            intent.putExtra("pays", paysSelectionne);
            intent.putExtra("niveauEtudes", txtNiveauEtudes.getText().toString());
            intent.putExtra("ville", txtVilleCible.getText().toString());
            startActivity(intent);
        });

        findViewById(R.id.nav_home).setOnClickListener(v -> startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_housing).setOnClickListener(v -> startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v -> startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
    }
}
