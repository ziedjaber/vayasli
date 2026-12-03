package com.example.vayasli.view.admin;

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
import com.example.vayasli.model.HousingReservation;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.AdminNavHelper;

import java.util.List;

/**
 * Suivi des demandes de réservation de logement côté Administrateur :
 * permet de valider (et débloquer l'attestation d'hébergement) ou d'annuler une demande.
 */
public class AdminReservationsActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private LinearLayout conteneur;
    private TextView txtCompteur, pastilleAttente, pastilleConfirmees, pastilleAnnulees, pastilleToutes;
    private String filtreActif = "PENDING";
    private String filtreIdLogement = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerAdmin(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_reservations);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_reservations_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        filtreIdLogement = getIntent().getStringExtra("housingId");

        conteneur = findViewById(R.id.container_admin_reservations);
        txtCompteur = findViewById(R.id.tv_admin_res_count);
        pastilleAttente = findViewById(R.id.chip_res_pending);
        pastilleConfirmees = findViewById(R.id.chip_res_confirmed);
        pastilleAnnulees = findViewById(R.id.chip_res_cancelled);
        pastilleToutes = findViewById(R.id.chip_res_all);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        pastilleAttente.setOnClickListener(v -> appliquerFiltre("PENDING", 0));
        pastilleConfirmees.setOnClickListener(v -> appliquerFiltre("CONFIRMED", 1));
        pastilleAnnulees.setOnClickListener(v -> appliquerFiltre("CANCELLED", 2));
        pastilleToutes.setOnClickListener(v -> appliquerFiltre("ALL", 3));

        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_LOGEMENTS);
        if (filtreIdLogement != null && !filtreIdLogement.isEmpty()) {
            appliquerFiltre("ALL", 3);
        } else {
            rafraichirListe();
        }
    }

    private void appliquerFiltre(String filtre, int indexSelectionne) {
        filtreActif = filtre;
        TextView[] pastilles = {pastilleAttente, pastilleConfirmees, pastilleAnnulees, pastilleToutes};
        int[] couleurs = {
                Color.parseColor("#D97706"),
                Color.parseColor("#2A7B5B"),
                Color.parseColor("#DC2626"),
                Color.parseColor("#334155")
        };
        for (int i = 0; i < pastilles.length; i++) {
            if (i == indexSelectionne) {
                pastilles[i].setBackgroundResource(R.drawable.bg_pill_active);
                pastilles[i].setTextColor(Color.WHITE);
            } else {
                pastilles[i].setBackgroundResource(R.drawable.bg_auth_card);
                pastilles[i].setTextColor(couleurs[i]);
            }
        }
        rafraichirListe();
    }

    private void rafraichirListe() {
        List<HousingReservation> liste = gestionAuth.logements().adminListerReservations(filtreActif, filtreIdLogement);
        txtCompteur.setText("RÉSERVATIONS TROUVÉES (" + liste.size() + ")");
        conteneur.removeAllViews();

        if (liste.isEmpty()) {
            TextView vide = new TextView(this);
            vide.setText("Aucune demande de réservation pour ce filtre.");
            vide.setTextColor(Color.parseColor("#6E7571"));
            vide.setGravity(Gravity.CENTER);
            vide.setPadding(dp(16), dp(48), dp(16), dp(48));
            conteneur.addView(vide);
            return;
        }

        for (HousingReservation reservation : liste) {
            conteneur.addView(construireCarte(reservation));
        }
    }

    private LinearLayout construireCarte(HousingReservation res) {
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

        TextView txtNom = new TextView(this);
        txtNom.setText(res.nomCandidat);
        txtNom.setTextColor(Color.parseColor("#1D211F"));
        txtNom.setTextSize(15.5f);
        txtNom.setTypeface(null, Typeface.BOLD);
        txtNom.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        entete.addView(txtNom);

        TextView txtBadge = new TextView(this);
        txtBadge.setTextSize(10f);
        txtBadge.setTypeface(null, Typeface.BOLD);
        txtBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        if ("CONFIRMED".equalsIgnoreCase(res.statut)) {
            txtBadge.setText("CONFIRMÉE • ATTESTATION");
            txtBadge.setBackgroundResource(R.drawable.bg_badge_green_soft);
            txtBadge.setTextColor(Color.parseColor("#1F6047"));
        } else if ("CANCELLED".equalsIgnoreCase(res.statut)) {
            txtBadge.setText("ANNULÉE");
            txtBadge.setBackgroundResource(R.drawable.bg_error_banner);
            txtBadge.setTextColor(Color.parseColor("#DC2626"));
        } else {
            txtBadge.setText("EN ATTENTE");
            txtBadge.setBackgroundResource(R.drawable.bg_icon_amber);
            txtBadge.setTextColor(Color.parseColor("#D97706"));
        }
        entete.addView(txtBadge);
        carte.addView(entete);

        TextView txtMeta = new TextView(this);
        txtMeta.setText(res.titreLogement + "\n"
                + res.adresseLogement + " • " + res.loyerMensuel + res.symboleDevise + "/mois\n"
                + "Candidat : " + res.emailCandidat + " • " + res.dateCreation);
        txtMeta.setTextColor(Color.parseColor("#6E7571"));
        txtMeta.setTextSize(12.5f);
        txtMeta.setPadding(0, dp(8), 0, dp(12));
        carte.addView(txtMeta);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnValider = new TextView(this);
        btnValider.setText("Valider & Délivrer l'Attestation");
        btnValider.setTextColor(Color.WHITE);
        btnValider.setTextSize(12f);
        btnValider.setTypeface(null, Typeface.BOLD);
        btnValider.setGravity(Gravity.CENTER);
        btnValider.setBackgroundResource(R.drawable.bg_pill_active);
        btnValider.getBackground().setTint(Color.parseColor("#2A7B5B"));
        btnValider.setLayoutParams(new LinearLayout.LayoutParams(0, dp(40), 2f));
        btnValider.setOnClickListener(v -> {
            String erreur = gestionAuth.logements().adminTraiterReservation(res.id, "CONFIRMED");
            if (erreur == null) {
                Toast.makeText(this, "Réservation confirmée & Attestation officielle délivrée !", Toast.LENGTH_LONG).show();
                rafraichirListe();
            } else {
                Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
            }
        });
        actions.addView(btnValider);

        TextView btnAnnuler = new TextView(this);
        btnAnnuler.setText("Annuler");
        btnAnnuler.setTextColor(Color.parseColor("#DC2626"));
        btnAnnuler.setTextSize(12f);
        btnAnnuler.setTypeface(null, Typeface.BOLD);
        btnAnnuler.setGravity(Gravity.CENTER);
        btnAnnuler.setBackgroundResource(R.drawable.bg_error_banner);
        LinearLayout.LayoutParams lpAnnuler = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lpAnnuler.leftMargin = dp(8);
        btnAnnuler.setLayoutParams(lpAnnuler);
        btnAnnuler.setOnClickListener(v -> {
            String erreur = gestionAuth.logements().adminTraiterReservation(res.id, "CANCELLED");
            if (erreur == null) {
                Toast.makeText(this, "Réservation annulée.", Toast.LENGTH_SHORT).show();
                rafraichirListe();
            } else {
                Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
            }
        });
        actions.addView(btnAnnuler);

        carte.addView(actions);
        return carte;
    }

    private int dp(int valeur) {
        return Math.round(valeur * getResources().getDisplayMetrics().density);
    }
}
