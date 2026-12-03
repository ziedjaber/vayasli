package com.example.vayasli.view.candidate;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.repository.MobilityRepository;
import com.example.vayasli.util.VayasliDialogHelper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Étape 4 de l'onboarding : choix de la nationalité, statut visa et création du dossier.
 */
public class OnboardingStep4Activity extends AppCompatActivity {

    private TextView pastilleSansVisa, pastilleEnCours, pastilleAccorde;
    private EditText champNationalite;
    private MobilityProfile.StatutVisa statutVisaSelectionne = MobilityProfile.StatutVisa.NO_VISA;
    private AuthManager gestionAuth;

    private String paysSelectionne = "France";
    private String niveauSelectionne = "Master";
    private String villeSelectionnee = "Paris";
    private int montantBudget = 1200;
    private String dateArrivee = "1 septembre 2026";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerConnexion(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step4);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step4_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        String p = getIntent().getStringExtra("pays");
        String e = getIntent().getStringExtra("niveauEtudes");
        String vCible = getIntent().getStringExtra("ville");
        int b = getIntent().getIntExtra("montantBudget", 1200);
        String d = getIntent().getStringExtra("dateArrivee");
        if (p != null && !p.isEmpty()) paysSelectionne = p;
        if (e != null && !e.isEmpty()) niveauSelectionne = e;
        if (vCible != null && !vCible.isEmpty()) villeSelectionnee = vCible;
        montantBudget = b;
        if (d != null && !d.isEmpty()) dateArrivee = d;

        champNationalite = findViewById(R.id.et_nationality);
        View zoneSelecteur = findViewById(R.id.box_nationality_picker);
        pastilleSansVisa = findViewById(R.id.chip_no_visa);
        pastilleEnCours = findViewById(R.id.chip_applied);
        pastilleAccorde = findViewById(R.id.chip_granted);

        View.OnClickListener ouvrirSelecteur = v -> afficherSelecteurNationalite();
        zoneSelecteur.setOnClickListener(ouvrirSelecteur);
        champNationalite.setOnClickListener(ouvrirSelecteur);

        pastilleSansVisa.setOnClickListener(v -> selectionnerStatutVisa(0, MobilityProfile.StatutVisa.NO_VISA));
        pastilleEnCours.setOnClickListener(v -> selectionnerStatutVisa(1, MobilityProfile.StatutVisa.APPLIED));
        pastilleAccorde.setOnClickListener(v -> selectionnerStatutVisa(2, MobilityProfile.StatutVisa.GRANTED));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                VayasliDialogHelper.afficherInfo(this,
                        "AIDE • ÉTAPE 4/4",
                        "Derniers détails visa",
                        "Sélectionnez votre nationalité dans la liste et indiquez l'état actuel de votre demande de visa. Nous initialiserons immédiatement votre checklist personnalisée.",
                        "Compris"));

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            String nationalite = champNationalite.getText().toString().trim();
            if (nationalite.isEmpty()) {
                Toast.makeText(this, "Veuillez sélectionner votre nationalité dans la liste.", Toast.LENGTH_SHORT).show();
                afficherSelecteurNationalite();
                return;
            }

            // Enregistre le profil 1-à-1, la checklist et les documents initiaux dans SQLite
            String erreur = gestionAuth.mobilite().enregistrerProfilOnboarding(
                    paysSelectionne,
                    niveauSelectionne,
                    villeSelectionnee,
                    montantBudget,
                    dateArrivee,
                    nationalite,
                    statutVisaSelectionne
            );

            if (erreur != null) {
                Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                return;
            }

            Toast.makeText(this, "Profil de mobilité enregistré ! Checklist visa prête.", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(OnboardingStep4Activity.this, DashboardActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        findViewById(R.id.nav_home).setOnClickListener(v -> startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_housing).setOnClickListener(v -> startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v -> startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void afficherSelecteurNationalite() {
        List<String> toutes = Arrays.asList(MobilityRepository.getToutesLesNationalites());
        List<String> filtrees = new ArrayList<>(toutes);

        float densite = getResources().getDisplayMetrics().density;
        int marge = Math.round(16 * densite);

        LinearLayout conteneur = new LinearLayout(this);
        conteneur.setOrientation(LinearLayout.VERTICAL);
        conteneur.setPadding(marge, Math.round(8 * densite), marge, 0);

        EditText champRecherche = new EditText(this);
        champRecherche.setHint("Rechercher un pays (ex : Tunisie, Maroc, Palestine...)");
        champRecherche.setSingleLine(true);
        conteneur.addView(champRecherche);

        ListView vueListe = new ListView(this);
        LinearLayout.LayoutParams paramsListe = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Math.round(320 * densite));
        paramsListe.topMargin = Math.round(8 * densite);
        vueListe.setLayoutParams(paramsListe);

        ArrayAdapter<String> adaptateur = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, filtrees);
        vueListe.setAdapter(adaptateur);
        conteneur.addView(vueListe);

        AlertDialog dialogue = new AlertDialog.Builder(this)
                .setTitle("Sélectionnez votre nationalité")
                .setView(conteneur)
                .setNegativeButton("Annuler", null)
                .create();

        champRecherche.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String requete = s.toString().toLowerCase(Locale.ROOT).trim();
                filtrees.clear();
                for (String nat : toutes) {
                    if (requete.isEmpty() || nat.toLowerCase(Locale.ROOT).contains(requete)) {
                        filtrees.add(nat);
                    }
                }
                adaptateur.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        vueListe.setOnItemClickListener((parent, vue, position, id) -> {
            champNationalite.setText(filtrees.get(position));
            champNationalite.setError(null);
            dialogue.dismiss();
        });

        dialogue.show();
    }

    private void selectionnerStatutVisa(int index, MobilityProfile.StatutVisa statut) {
        statutVisaSelectionne = statut;
        TextView[] pastilles = {pastilleSansVisa, pastilleEnCours, pastilleAccorde};
        int couleurPrincipale = ContextCompat.getColor(this, R.color.primary);
        int couleurSombre = ContextCompat.getColor(this, R.color.text_slate_900);

        for (int i = 0; i < pastilles.length; i++) {
            if (i == index) {
                pastilles[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_chip_selected_soft));
                pastilles[i].setTextColor(couleurPrincipale);
            } else {
                pastilles[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_input_box));
                pastilles[i].setTextColor(couleurSombre);
            }
        }
    }
}
