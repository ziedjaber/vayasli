package com.example.vayasli.view.candidate;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.OffreTravail;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.repository.JobRepository;
import com.example.vayasli.util.CandidateNavHelper;
import com.example.vayasli.util.ImageLoader;
import com.example.vayasli.util.MapsHelper;
import com.example.vayasli.util.ProfileAvatarHelper;
import com.example.vayasli.util.VayasliDialogHelper;

import java.util.List;
import java.util.Locale;

/**
 * Liste des jobs étudiants compatibles visa : recherche, filtres par catégorie,
 * suivi des candidatures et blocage tant que le dossier visa n'est pas à 100%.
 */
public class JobsActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private LinearLayout conteneurOffres;
    private TextView txtCompteurOffres;
    private TextView[] pastillesFiltre;
    private ImageView btnAvatar;

    private String categorieActive = null;
    private String termeRecherche = "";
    private boolean mesCandidaturesSeulement = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerCandidat(this) == null) return;

        setContentView(R.layout.activity_jobs);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.jobs_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        txtCompteurOffres = findViewById(R.id.tv_jobs_count);
        conteneurOffres = findViewById(R.id.container_job_offers);
        btnAvatar = findViewById(R.id.btn_avatar);

        EditText champRecherche = findViewById(R.id.et_search_jobs);
        champRecherche.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                termeRecherche = s.toString().trim();
                chargerOffres();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        pastillesFiltre = new TextView[]{
                findViewById(R.id.filter_max_20h),
                findViewById(R.id.filter_tutorat),
                findViewById(R.id.filter_service),
                findViewById(R.id.filter_vente),
                findViewById(R.id.filter_tech),
                findViewById(R.id.filter_my_apps)
        };
        String[] categories = {null, "Tutorat", "Service", "Vente", "Tech", "__APPS__"};

        for (int i = 0; i < pastillesFiltre.length; i++) {
            final int index = i;
            pastillesFiltre[i].setOnClickListener(v -> {
                if ("__APPS__".equals(categories[index])) {
                    mesCandidaturesSeulement = true;
                    categorieActive = null;
                } else {
                    mesCandidaturesSeulement = false;
                    categorieActive = categories[index];
                }
                mettreAJourStyleFiltres(index);
                chargerOffres();
            });
        }

        btnAvatar.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_EMPLOIS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth.estConnecte()) {
            ProfileAvatarHelper.chargerAvatar(btnAvatar, gestionAuth.getUtilisateurConnecte());
            chargerOffres();
        }
    }

    private void mettreAJourStyleFiltres(int indexActif) {
        for (int i = 0; i < pastillesFiltre.length; i++) {
            boolean actif = i == indexActif;
            pastillesFiltre[i].setBackground(ContextCompat.getDrawable(
                    this, actif ? R.drawable.bg_pill_active : R.drawable.bg_pill_inactive));
            pastillesFiltre[i].setTextColor(ContextCompat.getColor(
                    this, actif ? R.color.white : R.color.text_slate_700));
        }
    }

    private void chargerOffres() {
        conteneurOffres.removeAllViews();
        List<OffreTravail> offres = gestionAuth.emplois().rechercherOffres(
                termeRecherche, categorieActive, mesCandidaturesSeulement);

        txtCompteurOffres.setText(mesCandidaturesSeulement
                ? offres.size() + " candidature(s) envoyée(s)"
                : offres.size() + " offres disponibles");

        float d = getResources().getDisplayMetrics().density;
        if (offres.isEmpty()) {
            TextView vide = new TextView(this);
            vide.setText(mesCandidaturesSeulement
                    ? "Vous n'avez envoyé aucune candidature pour le moment."
                    : "Aucune offre ne correspond à votre recherche.");
            vide.setTextSize(14f);
            vide.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
            vide.setPadding((int) (16 * d), (int) (32 * d), (int) (16 * d), (int) (32 * d));
            conteneurOffres.addView(vide);
            return;
        }

        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
        int scoreVisa = profil != null ? profil.scoreVisa : 0;

        for (OffreTravail offre : offres) {
            conteneurOffres.addView(construireCarteOffre(offre, scoreVisa, d));
        }
    }

    private LinearLayout construireCarteOffre(OffreTravail offre, int scoreVisa, float d) {
        LinearLayout carte = new LinearLayout(this);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setBackgroundResource(R.drawable.bg_card_white);
        carte.setPadding((int) (16 * d), (int) (16 * d), (int) (16 * d), (int) (16 * d));
        LinearLayout.LayoutParams paramsCarte = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsCarte.bottomMargin = (int) (14 * d);
        carte.setLayoutParams(paramsCarte);

        // En-tête : logo + poste + entreprise
        LinearLayout entete = new LinearLayout(this);
        entete.setOrientation(LinearLayout.HORIZONTAL);
        entete.setGravity(Gravity.CENTER_VERTICAL);

        ImageView logo = new ImageView(this);
        LinearLayout.LayoutParams paramsLogo = new LinearLayout.LayoutParams((int) (48 * d), (int) (48 * d));
        paramsLogo.setMarginEnd((int) (12 * d));
        logo.setLayoutParams(paramsLogo);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setBackgroundResource(R.drawable.bg_card_dark);
        ImageLoader.chargerDans(logo, offre.urlLogoEntreprise, JobRepository.resoudreImageOffre(offre));
        entete.addView(logo);

        LinearLayout blocTitre = new LinearLayout(this);
        blocTitre.setOrientation(LinearLayout.VERTICAL);
        blocTitre.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView txtTitre = new TextView(this);
        txtTitre.setText(offre.titre);
        txtTitre.setTextSize(15f);
        txtTitre.setTypeface(null, android.graphics.Typeface.BOLD);
        txtTitre.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        blocTitre.addView(txtTitre);

        TextView txtEntreprise = new TextView(this);
        txtEntreprise.setText(offre.nomEntreprise + " • " + offre.typeContrat);
        txtEntreprise.setTextSize(12f);
        txtEntreprise.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        blocTitre.addView(txtEntreprise);
        entete.addView(blocTitre);
        carte.addView(entete);

        // Badges visa & volume horaire
        LinearLayout ligneBadges = new LinearLayout(this);
        ligneBadges.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams paramsBadges = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsBadges.topMargin = (int) (10 * d);
        ligneBadges.setLayoutParams(paramsBadges);

        if (offre.estCompatibleVisa) {
            TextView badgeVisa = new TextView(this);
            badgeVisa.setText("✓ Visa-compatible");
            badgeVisa.setTextSize(11f);
            badgeVisa.setTypeface(null, android.graphics.Typeface.BOLD);
            badgeVisa.setTextColor(ContextCompat.getColor(this, R.color.success));
            badgeVisa.setBackgroundResource(R.drawable.bg_badge_green_soft);
            badgeVisa.setPadding((int) (8 * d), (int) (3 * d), (int) (8 * d), (int) (3 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd((int) (8 * d));
            badgeVisa.setLayoutParams(lp);
            ligneBadges.addView(badgeVisa);
        }

        TextView badgeHeures = new TextView(this);
        badgeHeures.setText(offre.heuresSemaine);
        badgeHeures.setTextSize(11f);
        badgeHeures.setTextColor(ContextCompat.getColor(this, R.color.text_slate_700));
        badgeHeures.setBackgroundResource(R.drawable.bg_pill_inactive);
        badgeHeures.setPadding((int) (8 * d), (int) (3 * d), (int) (8 * d), (int) (3 * d));
        ligneBadges.addView(badgeHeures);
        carte.addView(ligneBadges);

        // Ligne salaire + lieu Google Maps
        LinearLayout ligneInfos = new LinearLayout(this);
        ligneInfos.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams paramsInfos = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsInfos.topMargin = (int) (12 * d);
        ligneInfos.setLayoutParams(paramsInfos);

        LinearLayout blocSalaire = new LinearLayout(this);
        blocSalaire.setOrientation(LinearLayout.VERTICAL);
        blocSalaire.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView lblSalaire = new TextView(this);
        lblSalaire.setText("SALAIRE");
        lblSalaire.setTextSize(10f);
        lblSalaire.setTextColor(ContextCompat.getColor(this, R.color.text_slate_400));
        blocSalaire.addView(lblSalaire);

        TextView valSalaire = new TextView(this);
        valSalaire.setText(String.format(Locale.FRANCE, "%.2f%s/h", offre.tauxHoraire, offre.symboleDevise));
        valSalaire.setTextSize(14f);
        valSalaire.setTypeface(null, android.graphics.Typeface.BOLD);
        valSalaire.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        blocSalaire.addView(valSalaire);
        ligneInfos.addView(blocSalaire);

        LinearLayout blocLieu = new LinearLayout(this);
        blocLieu.setOrientation(LinearLayout.VERTICAL);
        blocLieu.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));

        TextView lblLieu = new TextView(this);
        lblLieu.setText("LIEU");
        lblLieu.setTextSize(10f);
        lblLieu.setTextColor(ContextCompat.getColor(this, R.color.text_slate_400));
        blocLieu.addView(lblLieu);

        TextView valLieu = new TextView(this);
        valLieu.setText(offre.lieu);
        valLieu.setTextSize(12f);
        valLieu.setTypeface(null, android.graphics.Typeface.BOLD);
        valLieu.setTextColor(ContextCompat.getColor(this, R.color.primary));
        valLieu.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_location, 0, 0, 0);
        valLieu.setCompoundDrawablePadding((int) (4 * d));
        valLieu.setOnClickListener(v ->
                MapsHelper.ouvrirDansGoogleMaps(this, offre.latitude, offre.longitude, offre.nomEntreprise));
        blocLieu.addView(valLieu);
        ligneInfos.addView(blocLieu);
        carte.addView(ligneInfos);

        // Bouton de candidature
        String statutCandidature = gestionAuth.emplois().getStatutCandidature(offre.id);
        TextView btnPostuler = new TextView(this);
        btnPostuler.setTextSize(13f);
        btnPostuler.setTypeface(null, android.graphics.Typeface.BOLD);
        btnPostuler.setGravity(Gravity.CENTER);
        btnPostuler.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        LinearLayout.LayoutParams paramsBtn = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsBtn.topMargin = (int) (12 * d);
        btnPostuler.setLayoutParams(paramsBtn);

        if (statutCandidature != null) {
            btnPostuler.setText("Candidature envoyée (" + statutCandidature + ")");
            btnPostuler.setBackgroundResource(R.drawable.bg_badge_green_soft);
            btnPostuler.setTextColor(ContextCompat.getColor(this, R.color.success));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_verified, 0, 0, 0);
            btnPostuler.setCompoundDrawablePadding((int) (6 * d));
        } else if (scoreVisa < 100) {
            btnPostuler.setText("Dossier 100% requis (" + scoreVisa + "%)");
            btnPostuler.setBackgroundResource(R.drawable.bg_pill_inactive);
            btnPostuler.setTextColor(ContextCompat.getColor(this, R.color.text_slate_600));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_lock, 0, 0, 0);
            btnPostuler.setCompoundDrawablePadding((int) (6 * d));
            btnPostuler.setOnClickListener(v -> VayasliDialogHelper.afficherConfirmation(
                    this,
                    "DOSSIER VISA",
                    "Dossier à " + scoreVisa + "%",
                    "Votre dossier visa doit être complété et validé à 100% avant de pouvoir postuler aux offres d'emploi.",
                    "Voir mon tableau de bord",
                    "Fermer",
                    false,
                    () -> startActivity(new Intent(this, DashboardActivity.class))
            ));
        } else {
            btnPostuler.setText("Postuler maintenant");
            btnPostuler.setBackgroundResource(R.drawable.bg_button_primary);
            btnPostuler.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_work, 0, 0, 0);
            btnPostuler.setCompoundDrawablePadding((int) (6 * d));
            btnPostuler.setOnClickListener(v -> {
                String erreur = gestionAuth.emplois().postuler(offre.id);
                if (erreur == null) {
                    Toast.makeText(this, "Candidature envoyée à " + offre.nomEntreprise + " !", Toast.LENGTH_SHORT).show();
                    chargerOffres();
                } else {
                    Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                }
            });
        }
        carte.addView(btnPostuler);

        carte.setOnClickListener(v -> {
            Intent intention = new Intent(this, JobDetailActivity.class);
            intention.putExtra("jobId", offre.id);
            startActivity(intention);
        });

        return carte;
    }
}
