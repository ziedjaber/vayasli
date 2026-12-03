package com.example.vayasli.view.candidate;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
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
 * Fiche détaillée d'une offre d'emploi étudiant : salaire, note légale visa,
 * localisation sur Google Maps et bouton de candidature.
 */
public class JobDetailActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private OffreTravail offre;
    private TextView btnPostuler;
    private ImageView btnAvatar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerCandidat(this) == null) return;

        setContentView(R.layout.activity_job_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.job_detail_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        String idOffre = getIntent().getStringExtra("jobId");
        offre = idOffre != null ? gestionAuth.emplois().getParId(idOffre) : null;
        if (offre == null) {
            List<OffreTravail> toutes = gestionAuth.emplois().rechercherOffres("", null, false);
            if (!toutes.isEmpty()) offre = toutes.get(0);
        }

        btnPostuler = findViewById(R.id.btn_postuler);
        btnAvatar = findViewById(R.id.btn_avatar);

        if (offre != null) {
            ImageView imgHero = findViewById(R.id.iv_job_detail_hero);
            ImageLoader.chargerDans(imgHero, offre.urlLogoEntreprise, JobRepository.resoudreImageOffre(offre));

            ((TextView) findViewById(R.id.tv_job_title)).setText(offre.titre);
            ((TextView) findViewById(R.id.tv_job_company)).setText(offre.nomEntreprise);
            ((TextView) findViewById(R.id.tv_job_contract)).setText(offre.typeContrat);
            ((TextView) findViewById(R.id.tv_job_salary))
                    .setText(String.format(Locale.FRANCE, "%.2f%s/h", offre.tauxHoraire, offre.symboleDevise));
            ((TextView) findViewById(R.id.tv_job_hours)).setText(offre.heuresSemaine);
            ((TextView) findViewById(R.id.tv_job_location)).setText(offre.lieu);
            ((TextView) findViewById(R.id.tv_job_map_location)).setText(offre.lieu);
            ((TextView) findViewById(R.id.tv_job_description)).setText(offre.description);
            ((TextView) findViewById(R.id.tv_job_visa_note)).setText(offre.noteLegaleVisa);

            findViewById(R.id.btn_view_maps).setOnClickListener(v ->
                    MapsHelper.ouvrirDansGoogleMaps(this, offre.latitude, offre.longitude, offre.nomEntreprise));
            rafraichirEtatBouton();
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnAvatar.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));

        btnPostuler.setOnClickListener(v -> {
            if (offre == null) return;
            String dejaPostule = gestionAuth.emplois().getStatutCandidature(offre.id);
            if (dejaPostule != null) {
                Toast.makeText(this, "Vous avez déjà postulé (" + dejaPostule + ").", Toast.LENGTH_SHORT).show();
                return;
            }
            MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
            int score = profil != null ? profil.scoreVisa : 0;
            if (score < 100) {
                VayasliDialogHelper.afficherConfirmation(
                        this,
                        "DOSSIER VISA",
                        "Dossier visa incomplet (" + score + "%)",
                        "Tous vos justificatifs doivent être validés par l'administration (100%) avant de pouvoir postuler aux offres.",
                        "Compléter mon dossier",
                        "Plus tard",
                        false,
                        () -> startActivity(new Intent(this, DashboardActivity.class))
                );
                return;
            }
            String erreur = gestionAuth.emplois().postuler(offre.id);
            if (erreur == null) {
                Toast.makeText(this, "Candidature envoyée à " + offre.nomEntreprise + " !", Toast.LENGTH_SHORT).show();
                rafraichirEtatBouton();
            } else {
                Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
            }
        });

        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_EMPLOIS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth.estConnecte()) {
            ProfileAvatarHelper.chargerAvatar(btnAvatar, gestionAuth.getUtilisateurConnecte());
            if (offre != null) rafraichirEtatBouton();
        }
    }

    private void rafraichirEtatBouton() {
        String statut = gestionAuth.emplois().getStatutCandidature(offre.id);
        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
        int score = profil != null ? profil.scoreVisa : 0;

        if (statut != null) {
            btnPostuler.setText("DÉJÀ POSTULÉ (" + statut + ")");
            btnPostuler.setBackgroundResource(R.drawable.bg_badge_green_soft);
            btnPostuler.setTextColor(ContextCompat.getColor(this, R.color.success));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_verified, 0, 0, 0);
        } else if (score < 100) {
            btnPostuler.setText("DOSSIER 100% REQUIS (" + score + "%)");
            btnPostuler.setBackgroundResource(R.drawable.bg_pill_inactive);
            btnPostuler.setTextColor(ContextCompat.getColor(this, R.color.text_slate_600));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_lock, 0, 0, 0);
        } else {
            btnPostuler.setText("POSTULER");
            btnPostuler.setBackgroundResource(R.drawable.bg_button_primary);
            btnPostuler.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
        }
    }
}
