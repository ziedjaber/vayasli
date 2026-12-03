package com.example.vayasli.view.candidate;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;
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
import com.example.vayasli.model.Logement;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.VisaDocument;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.repository.HousingRepository;
import com.example.vayasli.util.CandidateNavHelper;
import com.example.vayasli.util.ImageLoader;
import com.example.vayasli.util.MapsHelper;
import com.example.vayasli.util.VayasliDialogHelper;

import java.util.List;

/**
 * Catalogue des logements éligibles au visa : filtres par prix, ville, type,
 * ouverture sur Google Maps et suivi des demandes de réservation.
 */
public class HousingActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private LinearLayout conteneurLogements;
    private TextView txtTitreEntete;
    private TextView txtCompteurLogements;
    private TextView txtFiltrePrix;
    private TextView txtFiltreVille;
    private LinearLayout pastilleVisaFriendly;

    private boolean filtreVisaSeulement = false;
    private int loyerMax = 2000;
    private String filtreVille = null;
    private String filtreType = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerCandidat(this) == null) return;

        setContentView(R.layout.activity_housing);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.housing_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        txtTitreEntete = findViewById(R.id.tv_housing_header_title);
        txtCompteurLogements = findViewById(R.id.tv_housing_units_count);
        txtFiltrePrix = findViewById(R.id.tv_filter_price_label);
        txtFiltreVille = findViewById(R.id.tv_filter_city_label);
        pastilleVisaFriendly = findViewById(R.id.pill_visa_friendly);
        conteneurLogements = findViewById(R.id.container_housing_listings);

        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
        String villeCible = profil != null ? profil.villeCible : "Paris";
        txtTitreEntete.setText("Logements à " + villeCible);

        actualiserStylePastilleVisa();
        pastilleVisaFriendly.setOnClickListener(v -> {
            filtreVisaSeulement = !filtreVisaSeulement;
            actualiserStylePastilleVisa();
            chargerLogements();
        });

        findViewById(R.id.pill_price).setOnClickListener(v -> {
            String[] libelles = {"Tous les prix", "≤ 600€/mois", "≤ 800€/mois", "≤ 1 000€/mois", "≤ 1 200€/mois"};
            int[] valeurs = {2000, 600, 800, 1000, 1200};
            new AlertDialog.Builder(this)
                    .setTitle("Loyer mensuel maximum")
                    .setItems(libelles, (dialog, index) -> {
                        loyerMax = valeurs[index];
                        txtFiltrePrix.setText(index == 0 ? "Prix" : "≤ " + loyerMax + "€");
                        chargerLogements();
                    })
                    .show();
        });

        findViewById(R.id.pill_city).setOnClickListener(v -> {
            String pays = profil != null ? profil.paysDestination : "France";
            String[] villesPays = gestionAuth.mobilite().getVillesPourPays(pays);
            String[] options = new String[villesPays.length + 1];
            options[0] = "Toutes les villes";
            System.arraycopy(villesPays, 0, options, 1, villesPays.length);

            new AlertDialog.Builder(this)
                    .setTitle("Filtrer par ville")
                    .setItems(options, (dialog, index) -> {
                        filtreVille = index == 0 ? null : options[index];
                        if (filtreVille == null) {
                            txtFiltreVille.setText("Ville");
                            txtTitreEntete.setText("Logements à " + villeCible);
                        } else {
                            txtFiltreVille.setText(filtreVille);
                            txtTitreEntete.setText("Logements à " + filtreVille);
                        }
                        chargerLogements();
                    })
                    .show();
        });

        findViewById(R.id.btn_tune).setOnClickListener(v -> {
            String[] libelles = {"Tous les types", "Studio", "Colocation", "Appartement"};
            String[] codes = {null, "STUDIO", "COLOCATION", "APARTMENT"};
            new AlertDialog.Builder(this)
                    .setTitle("Type de logement")
                    .setItems(libelles, (dialog, index) -> {
                        filtreType = codes[index];
                        chargerLogements();
                    })
                    .show();
        });

        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_LOGEMENTS);
    }

    private void actualiserStylePastilleVisa() {
        pastilleVisaFriendly.setBackgroundResource(
                filtreVisaSeulement ? R.drawable.bg_pill_active : R.drawable.bg_pill_inactive);
        int couleurTexte = ContextCompat.getColor(
                this, filtreVisaSeulement ? R.color.white : R.color.text_slate_700);
        for (int i = 0; i < pastilleVisaFriendly.getChildCount(); i++) {
            android.view.View enfant = pastilleVisaFriendly.getChildAt(i);
            if (enfant instanceof TextView) {
                ((TextView) enfant).setTextColor(couleurTexte);
            } else if (enfant instanceof ImageView) {
                ((ImageView) enfant).setColorFilter(couleurTexte);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth.estConnecte()) {
            chargerLogements();
        }
    }

    private void chargerLogements() {
        conteneurLogements.removeAllViews();
        List<Logement> logements = gestionAuth.logements().rechercherLogements(
                filtreVisaSeulement, loyerMax, filtreVille, filtreType);
        txtCompteurLogements.setText(logements.size() + " logement(s) disponible(s)");

        float d = getResources().getDisplayMetrics().density;

        if (logements.isEmpty()) {
            TextView vide = new TextView(this);
            vide.setText("Aucun logement disponible pour ces critères.\nEssayez d'élargir vos filtres.");
            vide.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
            vide.setTextSize(14f);
            vide.setPadding((int) (16 * d), (int) (32 * d), (int) (16 * d), (int) (32 * d));
            conteneurLogements.addView(vide);
            return;
        }

        for (Logement logement : logements) {
            conteneurLogements.addView(construireCarteLogement(logement, d));
        }
    }

    private LinearLayout construireCarteLogement(Logement logement, float d) {
        LinearLayout carte = new LinearLayout(this);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setBackgroundResource(R.drawable.bg_card_white);
        LinearLayout.LayoutParams paramsCarte = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsCarte.bottomMargin = (int) (16 * d);
        carte.setLayoutParams(paramsCarte);

        // Visuel + badges prix et éligibilité visa
        FrameLayout zoneHero = new FrameLayout(this);
        zoneHero.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (190 * d)));

        ImageView image = new ImageView(this);
        image.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ImageLoader.chargerDans(image, logement.urlImage, HousingRepository.resoudreImageDefaut(logement.clePhoto));
        zoneHero.addView(image);

        if (logement.estEligibleVisa) {
            TextView badge = new TextView(this);
            badge.setText("✓ VISA-READY");
            badge.setTextSize(11f);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setTextColor(ContextCompat.getColor(this, R.color.white));
            badge.setBackgroundResource(R.drawable.bg_pill_active);
            badge.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (4 * d));
            FrameLayout.LayoutParams paramsBadge = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            paramsBadge.leftMargin = (int) (12 * d);
            paramsBadge.topMargin = (int) (12 * d);
            badge.setLayoutParams(paramsBadge);
            zoneHero.addView(badge);
        }

        TextView pastillePrix = new TextView(this);
        pastillePrix.setText(logement.loyerMensuel + logement.symboleDevise + "/mois");
        pastillePrix.setTextSize(13f);
        pastillePrix.setTypeface(null, android.graphics.Typeface.BOLD);
        pastillePrix.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        pastillePrix.setBackgroundResource(R.drawable.bg_card_white);
        pastillePrix.setPadding((int) (10 * d), (int) (5 * d), (int) (10 * d), (int) (5 * d));
        FrameLayout.LayoutParams paramsPrix = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP | android.view.Gravity.END);
        paramsPrix.rightMargin = (int) (12 * d);
        paramsPrix.topMargin = (int) (12 * d);
        pastillePrix.setLayoutParams(paramsPrix);
        zoneHero.addView(pastillePrix);

        carte.addView(zoneHero);

        // Informations principales du logement
        LinearLayout corps = new LinearLayout(this);
        corps.setOrientation(LinearLayout.VERTICAL);
        corps.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (16 * d));

        TextView txtTitre = new TextView(this);
        txtTitre.setText(logement.titre);
        txtTitre.setTextSize(16f);
        txtTitre.setTypeface(null, android.graphics.Typeface.BOLD);
        txtTitre.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        corps.addView(txtTitre);

        TextView txtAdresse = new TextView(this);
        txtAdresse.setText(logement.adresse);
        txtAdresse.setTextSize(12f);
        txtAdresse.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        txtAdresse.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_location, 0, 0, 0);
        txtAdresse.setCompoundDrawablePadding((int) (4 * d));
        LinearLayout.LayoutParams paramsAdresse = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsAdresse.topMargin = (int) (4 * d);
        txtAdresse.setLayoutParams(paramsAdresse);
        corps.addView(txtAdresse);

        // Bouton Google Maps
        TextView btnMaps = new TextView(this);
        btnMaps.setText("Voir l'emplacement sur Google Maps");
        btnMaps.setTextSize(12f);
        btnMaps.setTypeface(null, android.graphics.Typeface.BOLD);
        btnMaps.setTextColor(ContextCompat.getColor(this, R.color.primary));
        btnMaps.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_map, 0, 0, 0);
        btnMaps.setCompoundDrawablePadding((int) (6 * d));
        btnMaps.setBackgroundResource(R.drawable.bg_chip_selected_soft);
        btnMaps.setPadding((int) (10 * d), (int) (6 * d), (int) (10 * d), (int) (6 * d));
        LinearLayout.LayoutParams paramsMaps = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsMaps.topMargin = (int) (8 * d);
        btnMaps.setLayoutParams(paramsMaps);
        btnMaps.setOnClickListener(v ->
                MapsHelper.ouvrirDansGoogleMaps(this, logement.latitude, logement.longitude, logement.titre));
        corps.addView(btnMaps);

        String libelleType = ("COLOCATION".equalsIgnoreCase(logement.typeLogement)
                || "COLIVING".equalsIgnoreCase(logement.typeLogement)) ? "Colocation"
                : ("STUDIO".equalsIgnoreCase(logement.typeLogement) ? "Studio" : "Appartement");
        String libellePlaces = logement.placesTotales > 1
                ? (logement.placesOccupees + "/" + logement.placesTotales + " places occupées")
                : "Logement privé";

        TextView txtSpecs = new TextView(this);
        txtSpecs.setText(logement.surfaceM2 + "m²  •  " + libelleType + "  •  " + libellePlaces);
        txtSpecs.setTextSize(12f);
        txtSpecs.setTextColor(ContextCompat.getColor(this, R.color.text_slate_600));
        LinearLayout.LayoutParams paramsSpecs = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsSpecs.topMargin = (int) (8 * d);
        txtSpecs.setLayoutParams(paramsSpecs);
        corps.addView(txtSpecs);

        // Bouton de demande de logement ou d'accès à l'attestation PDF
        String statutDemande = gestionAuth.logements().getStatutDemandeCandidat(logement.id);
        TextView btnAction = new TextView(this);
        btnAction.setTextSize(13f);
        btnAction.setTypeface(null, android.graphics.Typeface.BOLD);
        btnAction.setGravity(android.view.Gravity.CENTER);
        btnAction.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
        LinearLayout.LayoutParams paramsAction = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsAction.topMargin = (int) (12 * d);
        btnAction.setLayoutParams(paramsAction);

        if ("CONFIRMED".equals(statutDemande)) {
            btnAction.setText("Accepté — Voir mon document de logement");
            btnAction.setTextColor(ContextCompat.getColor(this, R.color.success));
            btnAction.setBackgroundResource(R.drawable.bg_badge_green_soft);
            btnAction.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_verified, 0, 0, 0);
            btnAction.setCompoundDrawablePadding((int) (6 * d));
            btnAction.setOnClickListener(v -> ouvrirAttestationLogement(logement));
        } else if ("PENDING".equals(statutDemande)) {
            btnAction.setText("Demande en attente de validation admin");
            btnAction.setTextColor(ContextCompat.getColor(this, R.color.text_slate_700));
            btnAction.setBackgroundResource(R.drawable.bg_pill_inactive);
            btnAction.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_info, 0, 0, 0);
            btnAction.setCompoundDrawablePadding((int) (6 * d));
            btnAction.setOnClickListener(v -> Toast.makeText(
                    this, "Votre demande est en cours de vérification par l'administrateur.", Toast.LENGTH_SHORT).show());
        } else {
            btnAction.setText("Faire une demande de logement");
            btnAction.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnAction.setBackgroundResource(R.drawable.bg_button_primary);
            btnAction.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_home, 0, 0, 0);
            btnAction.setCompoundDrawablePadding((int) (6 * d));
            btnAction.setOnClickListener(v -> confirmerDemandeLogement(logement));
        }
        corps.addView(btnAction);

        carte.addView(corps);

        carte.setOnClickListener(v -> {
            Intent intention = new Intent(this, HousingDetailActivity.class);
            intention.putExtra("housingId", logement.id);
            startActivity(intention);
        });

        return carte;
    }

    private void ouvrirAttestationLogement(Logement logement) {
        VisaDocument doc = gestionAuth.documents().genererDocumentOfficiel(VisaDocument.Type.ATTESTATION_LOGEMENT);
        Intent intention = new Intent(this, DocumentPreviewActivity.class);
        if (doc != null) {
            intention.putExtra("docId", doc.id);
            intention.putExtra("docType", doc.type.name());
            intention.putExtra("docCode", doc.codeDocument);
        }
        intention.putExtra("housingTitle", logement.titre);
        intention.putExtra("housingAddress", logement.adresse);
        intention.putExtra("hostFullName", logement.nomHebergeur);
        intention.putExtra("hostBirthInfo", logement.infoNaissanceHebergeur);
        startActivity(intention);
    }

    private void confirmerDemandeLogement(Logement logement) {
        VayasliDialogHelper.afficherConfirmation(
                this,
                "DEMANDE LOGEMENT",
                "Réserver ce logement ?",
                "Souhaitez-vous envoyer une demande pour « " + logement.titre + " » ? L'attestation visa sera débloquée dès validation admin.",
                "Envoyer la demande",
                "Annuler",
                false,
                () -> {
                    String erreur = gestionAuth.logements().demanderLogement(logement.id);
                    if (erreur == null) {
                        Toast.makeText(this, "Demande envoyée ! En attente de validation admin.", Toast.LENGTH_SHORT).show();
                        chargerLogements();
                    } else {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }
}
