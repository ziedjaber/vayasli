package com.example.vayasli.view.admin;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.Logement;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.AdminNavHelper;
import com.example.vayasli.util.VayasliDialogHelper;

import java.util.List;

/**
 * Gestion du catalogue de logements côté Administrateur :
 * liste, certification Visa-Ready, accès aux réservations et suppression.
 */
public class AdminHousingActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private LinearLayout conteneurLogements;
    private TextView txtCompteur, txtLibelleReservations;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerAdmin(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_housing);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_housing_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        conteneurLogements = findViewById(R.id.container_admin_housing);
        txtCompteur = findViewById(R.id.tv_admin_housing_count);
        txtLibelleReservations = findViewById(R.id.tv_admin_reservations_label);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_admin_open_reservations).setOnClickListener(v ->
                startActivity(new Intent(this, AdminReservationsActivity.class)));
        findViewById(R.id.btn_admin_add_housing).setOnClickListener(v ->
                startActivity(new Intent(this, AdminHousingFormActivity.class)));

        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_LOGEMENTS);
        rafraichirListe();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth != null && conteneurLogements != null) {
            AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_LOGEMENTS);
            rafraichirListe();
        }
    }

    private void rafraichirListe() {
        List<Logement> liste = gestionAuth.logements().adminListerTous();
        txtCompteur.setText("LOGEMENTS ENREGISTRÉS (" + liste.size() + ")");
        int nbAttente = gestionAuth.logements().adminListerReservations("PENDING", null).size();
        txtLibelleReservations.setText("Suivi des Réservations Visa (" + nbAttente + " en attente)");

        conteneurLogements.removeAllViews();
        for (Logement logement : liste) {
            conteneurLogements.addView(construireCarteLogement(logement));
        }
    }

    private LinearLayout construireCarteLogement(Logement logement) {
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
        txtTitre.setText(logement.titre);
        txtTitre.setTextColor(Color.parseColor("#1D211F"));
        txtTitre.setTextSize(15.5f);
        txtTitre.setTypeface(null, Typeface.BOLD);
        txtTitre.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        entete.addView(txtTitre);

        TextView txtBadge = new TextView(this);
        txtBadge.setText(logement.estEligibleVisa ? "✓ VISA-READY" : "NON CERTIFIÉ");
        txtBadge.setTextSize(10f);
        txtBadge.setTypeface(null, Typeface.BOLD);
        txtBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        txtBadge.setBackgroundResource(logement.estEligibleVisa ? R.drawable.bg_badge_green_soft : R.drawable.bg_pill_inactive);
        txtBadge.setTextColor(logement.estEligibleVisa ? Color.parseColor("#1F6047") : Color.parseColor("#475569"));
        entete.addView(txtBadge);
        carte.addView(entete);

        TextView txtMeta = new TextView(this);
        String places = ("COLIVING".equalsIgnoreCase(logement.typeLogement)
                || "COLOCATION".equalsIgnoreCase(logement.typeLogement))
                ? " • " + logement.placesOccupees + "/" + logement.placesTotales + " places" : "";
        txtMeta.setText(logement.ville + " (" + logement.pays + ") • "
                + logement.loyerMensuel + logement.symboleDevise + "/mois • "
                + logement.surfaceM2 + "m² • " + logement.typeLogement + places
                + "\n" + logement.adresse + " • Hébergeur : " + logement.nomHebergeur);
        txtMeta.setTextColor(Color.parseColor("#6E7571"));
        txtMeta.setTextSize(12.5f);
        txtMeta.setPadding(0, dp(6), 0, dp(12));
        carte.addView(txtMeta);

        // Ligne 1 : Modifier | Activer/Désactiver Visa-Ready
        LinearLayout actions1 = new LinearLayout(this);
        actions1.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnModifier = creerBouton("Modifier", "#1D4ED8", R.drawable.bg_input_box);
        btnModifier.setOnClickListener(v -> {
            Intent intention = new Intent(this, AdminHousingFormActivity.class);
            intention.putExtra("housingId", logement.id);
            startActivity(intention);
        });
        actions1.addView(btnModifier);

        TextView btnBasculerVisa = creerBouton(
                logement.estEligibleVisa ? "Désactiver Visa" : "Activer Visa-Ready",
                logement.estEligibleVisa ? "#D97706" : "#1F6047",
                logement.estEligibleVisa ? R.drawable.bg_icon_amber : R.drawable.bg_badge_green_soft);
        ((LinearLayout.LayoutParams) btnBasculerVisa.getLayoutParams()).leftMargin = dp(8);
        btnBasculerVisa.setOnClickListener(v -> {
            gestionAuth.logements().adminBasculerEligibleVisa(logement.id, !logement.estEligibleVisa);
            Toast.makeText(this, !logement.estEligibleVisa
                    ? "Logement certifié Visa-Ready"
                    : "Badge Visa-Ready désactivé", Toast.LENGTH_SHORT).show();
            AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_LOGEMENTS);
            rafraichirListe();
        });
        actions1.addView(btnBasculerVisa);
        carte.addView(actions1);

        // Ligne 2 : Voir réservations | Supprimer
        LinearLayout actions2 = new LinearLayout(this);
        actions2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lpA2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpA2.topMargin = dp(8);
        actions2.setLayoutParams(lpA2);

        TextView btnReservations = creerBouton("Voir réservations", "#1D4ED8", R.drawable.bg_chip_selected_soft);
        btnReservations.setOnClickListener(v -> {
            Intent intention = new Intent(this, AdminReservationsActivity.class);
            intention.putExtra("housingId", logement.id);
            startActivity(intention);
        });
        actions2.addView(btnReservations);

        TextView btnSupprimer = creerBouton("Supprimer", "#DC2626", R.drawable.bg_error_banner);
        ((LinearLayout.LayoutParams) btnSupprimer.getLayoutParams()).leftMargin = dp(8);
        btnSupprimer.setOnClickListener(v -> VayasliDialogHelper.afficherConfirmation(
                this,
                "CATALOGUE • LOGEMENTS",
                "Supprimer ce logement ?",
                "Supprimer « " + logement.titre + " » de la base SQLite ?",
                "Supprimer",
                "Annuler",
                true,
                () -> {
                    gestionAuth.logements().adminSupprimer(logement.id);
                    Toast.makeText(this, "Logement supprimé.", Toast.LENGTH_SHORT).show();
                    AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_LOGEMENTS);
                    rafraichirListe();
                }));
        actions2.addView(btnSupprimer);
        carte.addView(actions2);

        return carte;
    }

    private TextView creerBouton(String texte, String couleurHex, int fondRes) {
        TextView tv = new TextView(this);
        tv.setText(texte);
        tv.setTextColor(Color.parseColor(couleurHex));
        tv.setTextSize(12f);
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
