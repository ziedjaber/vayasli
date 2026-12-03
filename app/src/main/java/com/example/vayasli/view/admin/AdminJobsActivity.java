package com.example.vayasli.view.admin;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.AdminJobApplicationItem;
import com.example.vayasli.model.OffreTravail;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.AdminNavHelper;
import com.example.vayasli.util.VayasliDialogHelper;

import java.util.List;
import java.util.Locale;

/**
 * Gestion des offres d'emploi et des candidatures côté Administrateur :
 * publication, édition, suppression et changement de statut des candidatures reçues.
 */
public class AdminJobsActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private LinearLayout conteneurOffres;
    private TextView txtCompteur;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerAdmin(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_jobs);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_jobs_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        conteneurOffres = findViewById(R.id.container_admin_jobs);
        txtCompteur = findViewById(R.id.tv_admin_jobs_count);

        findViewById(R.id.btn_admin_logout).setOnClickListener(v -> gestionAuth.deconnecter(this));
        findViewById(R.id.btn_admin_add_job).setOnClickListener(v ->
                startActivity(new Intent(this, AdminJobFormActivity.class)));

        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_EMPLOIS);
        rafraichirListe();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth != null && conteneurOffres != null) {
            rafraichirListe();
        }
    }

    private void rafraichirListe() {
        List<OffreTravail> offres = gestionAuth.emplois().adminListerToutes();
        txtCompteur.setText("OFFRES PUBLIÉES (" + offres.size() + ")");
        conteneurOffres.removeAllViews();

        for (OffreTravail offre : offres) {
            conteneurOffres.addView(construireCarteOffre(offre));
        }
    }

    private LinearLayout construireCarteOffre(OffreTravail offre) {
        LinearLayout carte = new LinearLayout(this);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setBackgroundResource(R.drawable.bg_auth_card);
        int marge = dp(16);
        carte.setPadding(marge, marge, marge, marge);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        carte.setLayoutParams(lp);

        LinearLayout entete = new LinearLayout(this);
        entete.setOrientation(LinearLayout.HORIZONTAL);
        entete.setGravity(Gravity.CENTER_VERTICAL);

        TextView txtTitre = new TextView(this);
        txtTitre.setText(offre.titre);
        txtTitre.setTextColor(Color.parseColor("#1D211F"));
        txtTitre.setTextSize(15.5f);
        txtTitre.setTypeface(null, Typeface.BOLD);
        txtTitre.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        entete.addView(txtTitre);

        TextView txtBadge = new TextView(this);
        txtBadge.setText(offre.estCompatibleVisa ? "✓ VISA-OK" : "STANDARD");
        txtBadge.setTextSize(10f);
        txtBadge.setTypeface(null, Typeface.BOLD);
        txtBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        txtBadge.setBackgroundResource(offre.estCompatibleVisa ? R.drawable.bg_badge_green_soft : R.drawable.bg_pill_inactive);
        txtBadge.setTextColor(offre.estCompatibleVisa ? Color.parseColor("#1F6047") : Color.parseColor("#475569"));
        entete.addView(txtBadge);
        carte.addView(entete);

        TextView txtMeta = new TextView(this);
        txtMeta.setText(offre.nomEntreprise + " • " + offre.typeContrat + " • " + offre.categorie + "\n"
                + String.format(Locale.FRANCE, "%.2f%s/h", offre.tauxHoraire, offre.symboleDevise.trim())
                + " • " + offre.heuresSemaine + " • " + offre.lieu + " (" + offre.pays + ")");
        txtMeta.setTextColor(Color.parseColor("#6E7571"));
        txtMeta.setTextSize(12.5f);
        txtMeta.setPadding(0, dp(6), 0, dp(12));
        carte.addView(txtMeta);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnCandidats = creerBouton("Candidats (" + offre.nombreCandidatures + ")", "#1D4ED8", R.drawable.bg_chip_selected_soft);
        btnCandidats.setOnClickListener(v -> afficherDialogCandidatures(offre));
        actions.addView(btnCandidats);

        TextView btnModifier = creerBouton("Modifier", "#334155", R.drawable.bg_input_box);
        ((LinearLayout.LayoutParams) btnModifier.getLayoutParams()).leftMargin = dp(8);
        btnModifier.setOnClickListener(v -> {
            Intent intention = new Intent(this, AdminJobFormActivity.class);
            intention.putExtra("jobId", offre.id);
            startActivity(intention);
        });
        actions.addView(btnModifier);

        TextView btnSupprimer = creerBouton("Supprimer", "#DC2626", R.drawable.bg_error_banner);
        ((LinearLayout.LayoutParams) btnSupprimer.getLayoutParams()).leftMargin = dp(8);
        btnSupprimer.setOnClickListener(v -> VayasliDialogHelper.afficherConfirmation(
                this,
                "CATALOGUE • OFFRES D'EMPLOI",
                "Supprimer cette offre ?",
                "Supprimer « " + offre.titre + " » chez " + offre.nomEntreprise + " ?",
                "Supprimer",
                "Annuler",
                true,
                () -> {
                    gestionAuth.emplois().adminSupprimer(offre.id);
                    Toast.makeText(this, "Offre supprimée.", Toast.LENGTH_SHORT).show();
                    rafraichirListe();
                }));
        actions.addView(btnSupprimer);

        carte.addView(actions);
        return carte;
    }

    private void afficherDialogCandidatures(OffreTravail offre) {
        List<AdminJobApplicationItem> candidatures = gestionAuth.emplois().adminListerCandidaturesPourOffre(offre.id);
        if (candidatures.isEmpty()) {
            VayasliDialogHelper.afficherInfo(
                    this,
                    "CANDIDATURES",
                    offre.titre,
                    "Aucun candidat n'a encore postulé à cette offre.",
                    "Fermer");
            return;
        }

        ScrollView defilement = new ScrollView(this);
        LinearLayout listeLayout = new LinearLayout(this);
        listeLayout.setOrientation(LinearLayout.VERTICAL);
        listeLayout.setPadding(dp(16), dp(12), dp(16), dp(8));
        defilement.addView(listeLayout);

        String[] statuts = {"ENVOYEE", "VUE", "ACCEPTEE", "REFUSEE"};

        for (AdminJobApplicationItem candidature : candidatures) {
            LinearLayout ligne = new LinearLayout(this);
            ligne.setOrientation(LinearLayout.VERTICAL);
            ligne.setBackgroundResource(R.drawable.bg_auth_card);
            ligne.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lpLigne = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpLigne.bottomMargin = dp(10);
            ligne.setLayoutParams(lpLigne);

            TextView txtCandidat = new TextView(this);
            txtCandidat.setText(candidature.nomCandidat + " (" + candidature.nationalite + ")");
            txtCandidat.setTextColor(Color.parseColor("#1D211F"));
            txtCandidat.setTextSize(14.5f);
            txtCandidat.setTypeface(null, Typeface.BOLD);
            ligne.addView(txtCandidat);

            TextView txtInfo = new TextView(this);
            txtInfo.setText(candidature.niveauEtudes + " • Score Visa : " + candidature.scoreVisa + "% • " + candidature.statutVisa
                    + "\nStatut actuel : " + candidature.statutCandidature + " (" + candidature.dateCandidature + ")");
            txtInfo.setTextColor(Color.parseColor("#6E7571"));
            txtInfo.setTextSize(12f);
            txtInfo.setPadding(0, dp(4), 0, dp(8));
            ligne.addView(txtInfo);

            TextView btnChangerStatut = creerBouton(
                    "Changer statut (" + candidature.statutCandidature + ") ▾",
                    "#1D4ED8",
                    R.drawable.bg_chip_selected_soft);
            btnChangerStatut.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)));
            btnChangerStatut.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Statut pour " + candidature.nomCandidat)
                    .setItems(statuts, (d, index) -> {
                        gestionAuth.emplois().adminModifierStatutCandidature(candidature.idCandidature, statuts[index]);
                        Toast.makeText(this, "Statut mis à jour : " + statuts[index], Toast.LENGTH_SHORT).show();
                        btnChangerStatut.setText("Changer statut (" + statuts[index] + ") ▾");
                    })
                    .show());
            ligne.addView(btnChangerStatut);

            listeLayout.addView(ligne);
        }

        new AlertDialog.Builder(this)
                .setTitle("Candidats — " + offre.titre)
                .setView(defilement)
                .setPositiveButton("Fermer", (d, w) -> rafraichirListe())
                .show();
    }

    private TextView creerBouton(String texte, String couleurHex, int fondRes) {
        TextView tv = new TextView(this);
        tv.setText(texte);
        tv.setTextColor(Color.parseColor(couleurHex));
        tv.setTextSize(11.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(fondRes);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
        return tv;
    }

    private int dp(int valeur) {
        return Math.round(valeur * getResources().getDisplayMetrics().density);
    }
}
