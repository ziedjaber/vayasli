package com.example.vayasli.view.candidate;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.repository.MobilityRepository;
import com.example.vayasli.util.VayasliDialogHelper;

import java.text.DateFormatSymbols;
import java.util.Locale;

/**
 * Étape 3 de l'onboarding : budget mensuel estimé et date d'arrivée prévue.
 */
public class OnboardingStep3Activity extends AppCompatActivity {

    private TextView txtBudget, txtDateArrivee;
    private int anneeSelectionnee = 2026, moisSelectionne = 8, jourSelectionne = 1;
    private int montantBudget = 1200;
    private String paysSelectionne = "France";
    private String niveauSelectionne = "Master";
    private String villeSelectionnee = "Paris";
    private String symboleDevise = "€";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AuthManager.getInstance(this).exigerConnexion(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step3);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step3_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        String p = getIntent().getStringExtra("pays");
        String e = getIntent().getStringExtra("niveauEtudes");
        String vCible = getIntent().getStringExtra("ville");
        if (p != null && !p.isEmpty()) paysSelectionne = p;
        if (e != null && !e.isEmpty()) niveauSelectionne = e;
        if (vCible != null && !vCible.isEmpty()) villeSelectionnee = vCible;
        symboleDevise = MobilityRepository.getDevisePourPays(paysSelectionne);

        txtBudget = findViewById(R.id.tv_budget_value);
        txtDateArrivee = findViewById(R.id.tv_arrival_date);
        TextView txtBudgetMin = findViewById(R.id.tv_budget_min);
        TextView txtBudgetMax = findViewById(R.id.tv_budget_max);
        SeekBar curseurBudget = findViewById(R.id.seek_budget);

        txtBudgetMin.setText(symboleDevise + "500");
        txtBudgetMax.setText(symboleDevise + "3 000+");
        txtBudget.setText(formaterBudget(montantBudget, false));
        txtDateArrivee.setText("1 septembre 2026");

        curseurBudget.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progres, boolean parUtilisateur) {
                montantBudget = 500 + (progres * 100);
                txtBudget.setText(formaterBudget(montantBudget, progres == 25));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        findViewById(R.id.box_arrival_date).setOnClickListener(v -> {
            DatePickerDialog selecteur = new DatePickerDialog(
                    this,
                    (vue, annee, mois, jour) -> {
                        anneeSelectionnee = annee;
                        moisSelectionne = mois;
                        jourSelectionne = jour;
                        String nomMois = new DateFormatSymbols(Locale.FRANCE).getMonths()[mois];
                        txtDateArrivee.setText(jour + " " + nomMois + " " + annee);
                    },
                    anneeSelectionnee, moisSelectionne, jourSelectionne
            );
            selecteur.show();
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                VayasliDialogHelper.afficherInfo(this,
                        "AIDE • ÉTAPE 3/4",
                        "Budget et date d'arrivée",
                        "Définissez votre budget mensuel estimé (" + symboleDevise.trim() + ") pour le logement et la vie quotidienne, ainsi que votre date d'arrivée prévue à " + villeSelectionnee + ".",
                        "Compris"));

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            Intent intent = new Intent(OnboardingStep3Activity.this, OnboardingStep4Activity.class);
            intent.putExtra("pays", paysSelectionne);
            intent.putExtra("niveauEtudes", niveauSelectionne);
            intent.putExtra("ville", villeSelectionnee);
            intent.putExtra("montantBudget", montantBudget);
            intent.putExtra("dateArrivee", txtDateArrivee.getText().toString());
            startActivity(intent);
        });

        findViewById(R.id.nav_home).setOnClickListener(v -> startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_housing).setOnClickListener(v -> startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v -> startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
    }

    private String formaterBudget(int montant, boolean plus) {
        return String.format(Locale.FRANCE, "%s%,d%s", symboleDevise, montant, plus ? "+" : "");
    }
}
