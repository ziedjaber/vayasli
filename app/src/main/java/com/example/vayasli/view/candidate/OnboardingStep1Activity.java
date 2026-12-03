package com.example.vayasli.view.candidate;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.VayasliDialogHelper;

/**
 * Étape 1 de l'onboarding : choix du pays de destination.
 */
public class OnboardingStep1Activity extends AppCompatActivity {

    private LinearLayout carteFrance, carteAllemagne, carteCanada, carteAustralie;
    private ImageView cocheFrance, cocheAllemagne, cocheCanada, cocheAustralie;
    private String paysSelectionne = "France";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AuthManager.getInstance(this).exigerConnexion(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step1);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step1_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        carteFrance = findViewById(R.id.card_france);
        carteAllemagne = findViewById(R.id.card_germany);
        carteCanada = findViewById(R.id.card_canada);
        carteAustralie = findViewById(R.id.card_australia);

        cocheFrance = findViewById(R.id.icon_check_france);
        cocheAllemagne = findViewById(R.id.icon_check_germany);
        cocheCanada = findViewById(R.id.icon_check_canada);
        cocheAustralie = findViewById(R.id.icon_check_australia);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                VayasliDialogHelper.afficherInfo(this,
                        "AIDE • ÉTAPE 1/4",
                        "Choisissez votre destination",
                        "Sélectionnez le pays dans lequel vous souhaitez étudier ou travailler. Vayasli adaptera automatiquement les villes, la devise et la checklist de documents visa.",
                        "Compris"));

        carteFrance.setOnClickListener(v -> choisirPays(0, "France"));
        carteAllemagne.setOnClickListener(v -> choisirPays(1, "Allemagne"));
        carteCanada.setOnClickListener(v -> choisirPays(2, "Canada"));
        carteAustralie.setOnClickListener(v -> choisirPays(3, "Australie"));

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            Intent intent = new Intent(OnboardingStep1Activity.this, OnboardingStep2Activity.class);
            intent.putExtra("pays", paysSelectionne);
            startActivity(intent);
        });

        findViewById(R.id.nav_home).setOnClickListener(v -> startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_housing).setOnClickListener(v -> startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v -> startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void choisirPays(int index, String nomPays) {
        paysSelectionne = nomPays;
        LinearLayout[] cartes = {carteFrance, carteAllemagne, carteCanada, carteAustralie};
        ImageView[] coches = {cocheFrance, cocheAllemagne, cocheCanada, cocheAustralie};

        for (int i = 0; i < cartes.length; i++) {
            if (i == index) {
                cartes[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_country_selected));
                coches[i].setImageResource(R.drawable.ic_check_circle);
            } else {
                cartes[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_country_unselected));
                coches[i].setImageResource(R.drawable.ic_radio_unchecked);
            }
        }
    }
}
