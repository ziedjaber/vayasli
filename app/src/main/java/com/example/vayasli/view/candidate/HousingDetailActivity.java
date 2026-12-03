package com.example.vayasli.view.candidate;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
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
import com.example.vayasli.model.VisaDocument;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.repository.HousingRepository;
import com.example.vayasli.util.CandidateNavHelper;
import com.example.vayasli.util.ImageLoader;
import com.example.vayasli.util.MapsHelper;
import com.example.vayasli.util.VayasliDialogHelper;

import java.util.List;

/**
 * Fiche détaillée d'un logement : galerie multi-photos, emplacement Google Maps,
 * description complète et suivi de la demande de réservation.
 */
public class HousingDetailActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private Logement logement;
    private List<String> galeriePhotos;
    private int indexPhoto = 0;
    private boolean descriptionEtendue = false;

    private ImageView imgHero;
    private TextView txtCompteurGalerie;
    private TextView txtDescription;
    private TextView btnLirePlus;
    private LinearLayout conteneurMiniatures;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerCandidat(this) == null) return;

        setContentView(R.layout.activity_coliving_detail);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.coliving_detail_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        String idLogement = getIntent().getStringExtra("housingId");
        logement = idLogement != null ? gestionAuth.logements().getParId(idLogement) : null;
        if (logement == null) {
            List<Logement> tous = gestionAuth.logements().rechercherLogements(false, 2500, null, null);
            if (!tous.isEmpty()) logement = tous.get(0);
        }

        imgHero = findViewById(R.id.img_detail_hero);
        txtCompteurGalerie = findViewById(R.id.tv_gallery_counter);
        txtDescription = findViewById(R.id.tv_detail_description);
        btnLirePlus = findViewById(R.id.btn_read_more);
        conteneurMiniatures = findViewById(R.id.container_gallery_thumbs);

        if (logement != null) {
            ((TextView) findViewById(R.id.tv_detail_title)).setText(logement.titre);
            TextView txtAdresse = findViewById(R.id.tv_detail_address);
            txtAdresse.setText(logement.adresse + "  •  Google Maps ↗");
            txtAdresse.setOnClickListener(v ->
                    MapsHelper.ouvrirDansGoogleMaps(this, logement.latitude, logement.longitude, logement.titre));

            findViewById(R.id.card_detail_map).setOnClickListener(v ->
                    MapsHelper.ouvrirDansGoogleMaps(this, logement.latitude, logement.longitude, logement.titre));
            findViewById(R.id.btn_detail_open_maps).setOnClickListener(v ->
                    MapsHelper.ouvrirDansGoogleMaps(this, logement.latitude, logement.longitude, logement.titre));

            TextView txtCoords = findViewById(R.id.tv_detail_map_coords);
            if (txtCoords != null) {
                txtCoords.setText(logement.ville + " • " + logement.adresse);
            }

            ((TextView) findViewById(R.id.tv_detail_price))
                    .setText(logement.loyerMensuel + logement.symboleDevise + "/mois");
            txtDescription.setText(logement.description);

            View sectionColocs = findViewById(R.id.section_colocs);
            if (logement.placesTotales > 1) {
                sectionColocs.setVisibility(View.VISIBLE);
                ((TextView) findViewById(R.id.tv_detail_spots))
                        .setText(logement.placesOccupees + "/" + logement.placesTotales + " places occupées");
            } else {
                sectionColocs.setVisibility(View.GONE);
            }

            galeriePhotos = logement.getListeGalerie();
            construireMiniatures();
            afficherPhotoGalerie();
            mettreAJourBoutonDemande();
        }

        btnLirePlus.setOnClickListener(v -> {
            descriptionEtendue = !descriptionEtendue;
            if (descriptionEtendue) {
                txtDescription.setMaxLines(Integer.MAX_VALUE);
                txtDescription.setEllipsize(null);
                btnLirePlus.setText("Réduire");
            } else {
                txtDescription.setMaxLines(3);
                txtDescription.setEllipsize(TextUtils.TruncateAt.END);
                btnLirePlus.setText("Lire la suite");
            }
        });

        findViewById(R.id.btn_gallery_prev).setOnClickListener(v -> {
            if (galeriePhotos != null && !galeriePhotos.isEmpty()) {
                indexPhoto = (indexPhoto - 1 + galeriePhotos.size()) % galeriePhotos.size();
                afficherPhotoGalerie();
            }
        });

        findViewById(R.id.btn_gallery_next).setOnClickListener(v -> {
            if (galeriePhotos != null && !galeriePhotos.isEmpty()) {
                indexPhoto = (indexPhoto + 1) % galeriePhotos.size();
                afficherPhotoGalerie();
            }
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_LOGEMENTS);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (logement != null && gestionAuth.estConnecte()) {
            mettreAJourBoutonDemande();
        }
    }

    private void afficherPhotoGalerie() {
        if (galeriePhotos == null || galeriePhotos.isEmpty()) return;
        int secours = logement != null
                ? HousingRepository.resoudreImageDefaut(logement.clePhoto)
                : R.drawable.photo_housing_lyon;
        ImageLoader.chargerDans(imgHero, galeriePhotos.get(indexPhoto), secours);
        txtCompteurGalerie.setText((indexPhoto + 1) + "/" + galeriePhotos.size());
    }

    private void construireMiniatures() {
        conteneurMiniatures.removeAllViews();
        if (galeriePhotos == null || galeriePhotos.size() <= 1) return;
        float d = getResources().getDisplayMetrics().density;
        int secours = logement != null
                ? HousingRepository.resoudreImageDefaut(logement.clePhoto)
                : R.drawable.photo_housing_lyon;

        for (int i = 0; i < galeriePhotos.size(); i++) {
            final int idx = i;
            ImageView miniature = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (68 * d), (int) (50 * d));
            lp.setMarginEnd((int) (8 * d));
            miniature.setLayoutParams(lp);
            miniature.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ImageLoader.chargerDans(miniature, galeriePhotos.get(i), secours);
            miniature.setOnClickListener(v -> {
                indexPhoto = idx;
                afficherPhotoGalerie();
            });
            conteneurMiniatures.addView(miniature);
        }
    }

    private void mettreAJourBoutonDemande() {
        View btn = findViewById(R.id.btn_reserve_visa);
        TextView libelle = findViewById(R.id.tv_reserve_visa_label);
        String statut = gestionAuth.logements().getStatutDemandeCandidat(logement.id);

        if ("CONFIRMED".equals(statut)) {
            libelle.setText("Voir mon document");
            libelle.setTextColor(ContextCompat.getColor(this, R.color.success));
            btn.setBackgroundResource(R.drawable.bg_badge_green_soft);
            btn.setOnClickListener(v -> ouvrirAttestationLogement());
        } else if ("PENDING".equals(statut)) {
            libelle.setText("En attente admin");
            libelle.setTextColor(ContextCompat.getColor(this, R.color.text_slate_700));
            btn.setBackgroundResource(R.drawable.bg_pill_inactive);
            btn.setOnClickListener(v -> Toast.makeText(
                    this, "Votre demande est en cours de validation par l'administrateur.", Toast.LENGTH_SHORT).show());
        } else {
            libelle.setText("Faire une demande");
            libelle.setTextColor(ContextCompat.getColor(this, R.color.white));
            btn.setBackgroundResource(R.drawable.bg_button_primary);
            btn.setOnClickListener(v -> confirmerDemande());
        }
    }

    private void ouvrirAttestationLogement() {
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

    private void confirmerDemande() {
        VayasliDialogHelper.afficherConfirmation(
                this,
                "DEMANDE LOGEMENT",
                "Envoyer une demande ?",
                "L'administrateur vérifiera la disponibilité de « " + logement.titre + " » avant de générer votre attestation visa.",
                "Envoyer",
                "Annuler",
                false,
                () -> {
                    String erreur = gestionAuth.logements().demanderLogement(logement.id);
                    if (erreur == null) {
                        Toast.makeText(this, "Demande envoyée ! En attente de validation admin.", Toast.LENGTH_SHORT).show();
                        mettreAJourBoutonDemande();
                    } else {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }
}
