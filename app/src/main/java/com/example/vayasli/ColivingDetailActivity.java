package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;

public class ColivingDetailActivity extends AppCompatActivity {

    private AuthManager authManager;
    private HousingListing listing;
    private ImageView imgHero, icFav;
    private TextView tvCounter, tvDesc, btnReadMore;
    private LinearLayout thumbsContainer;
    private boolean descExpanded = false;
    private int photoIdx = 0;
    private final List<String> galleryPhotos = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireCandidate(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_coliving_detail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.coliving_detail_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String housingId = getIntent().getStringExtra("housingId");
        listing = authManager.housing().getById(housingId);
        if (listing == null) {
            List<HousingListing> all = authManager.housing().queryListings(false, 0, "ALL", "ALL");
            if (!all.isEmpty()) listing = all.get(0);
        }

        imgHero = findViewById(R.id.img_detail_hero);
        icFav = findViewById(R.id.ic_detail_favorite);
        tvCounter = findViewById(R.id.tv_gallery_counter);
        tvDesc = findViewById(R.id.tv_detail_description);
        btnReadMore = findViewById(R.id.btn_read_more);
        thumbsContainer = findViewById(R.id.container_gallery_thumbs);

        if (listing != null) {
            galleryPhotos.clear();
            galleryPhotos.addAll(listing.getGalleryList());
            showPhotoAt(0);
            buildThumbnailStrip();

            ((TextView) findViewById(R.id.tv_detail_title)).setText(listing.title);
            TextView tvAddr = findViewById(R.id.tv_detail_address);
            tvAddr.setText(listing.address + "  •  Google Maps ↗");
            tvAddr.setTextColor(Color.parseColor("#1D4ED8"));
            View.OnClickListener openMapsClick = v ->
                    MapsHelper.openInGoogleMaps(this, listing.latitude, listing.longitude, listing.title + " - " + listing.address);
            tvAddr.setOnClickListener(openMapsClick);
            View cardMap = findViewById(R.id.card_detail_map);
            if (cardMap != null) cardMap.setOnClickListener(openMapsClick);
            View btnOpenMaps = findViewById(R.id.btn_detail_open_maps);
            if (btnOpenMaps != null) btnOpenMaps.setOnClickListener(openMapsClick);
            TextView tvCoords = findViewById(R.id.tv_detail_map_coords);
            if (tvCoords != null) tvCoords.setText(listing.city + " • " + listing.address);
            ((TextView) findViewById(R.id.tv_detail_price)).setText(listing.monthlyRent + listing.currencySymbol);
            tvDesc.setText(listing.description);

            View sectionColocs = findViewById(R.id.section_colocs);
            if ("COLOCATION".equalsIgnoreCase(listing.housingType)) {
                sectionColocs.setVisibility(View.VISIBLE);
                ((TextView) findViewById(R.id.tv_detail_spots))
                        .setText(listing.occupiedSpots + "/" + listing.totalSpots + " places occupées");
            } else {
                sectionColocs.setVisibility(View.GONE);
            }
            updateFavIcon(authManager.housing().isFavorited(listing.id));
        }

        findViewById(R.id.btn_gallery_prev).setOnClickListener(v -> {
            if (!galleryPhotos.isEmpty()) {
                showPhotoAt((photoIdx - 1 + galleryPhotos.size()) % galleryPhotos.size());
            }
        });

        findViewById(R.id.btn_gallery_next).setOnClickListener(v -> {
            if (!galleryPhotos.isEmpty()) {
                showPhotoAt((photoIdx + 1) % galleryPhotos.size());
            }
        });

        btnReadMore.setOnClickListener(v -> {
            descExpanded = !descExpanded;
            tvDesc.setMaxLines(descExpanded ? 20 : 3);
            btnReadMore.setText(descExpanded ? "Réduire" : "Lire la suite");
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_share).setOnClickListener(v -> {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, "Logement Visa-Ready Vayasli : " + (listing != null ? listing.title + " — " + listing.address : "Paris"));
            startActivity(Intent.createChooser(share, "Partager ce logement"));
        });

        findViewById(R.id.btn_favorite).setOnClickListener(v -> {
            if (listing != null) {
                boolean nowFav = authManager.housing().toggleFavorite(listing.id);
                updateFavIcon(nowFav);
                Toast.makeText(this, nowFav ? "Ajouté à vos favoris" : "Retiré des favoris", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_chat_host).setOnClickListener(v ->
                startActivity(new Intent(this, MessagesActivity.class)));

        View btnReserve = findViewById(R.id.btn_reserve_visa);
        TextView tvReserveLabel = findViewById(R.id.tv_reserve_visa_label);
        refreshReserveButton(btnReserve, tvReserveLabel);

        btnReserve.setOnClickListener(v -> {
            if (listing == null) return;
            String bookingStatus = authManager.housing().getCandidateBookingStatus(listing.id);
            if ("CONFIRMED".equalsIgnoreCase(bookingStatus)) {
                VisaDocument doc = authManager.documents().generateOfficialDocument(VisaDocument.Type.ATTESTATION_LOGEMENT);
                Intent intent = new Intent(this, DocumentPreviewActivity.class);
                if (doc != null) {
                    intent.putExtra("docId", doc.id);
                    intent.putExtra("docType", doc.type.name());
                    intent.putExtra("docCode", doc.documentCode);
                }
                intent.putExtra("housingTitle", listing.title);
                intent.putExtra("housingAddress", listing.address);
                intent.putExtra("hostFullName", listing.hostFullName);
                intent.putExtra("hostBirthInfo", listing.hostBirthInfo);
                startActivity(intent);
                return;
            }
            if ("PENDING".equalsIgnoreCase(bookingStatus)) {
                Toast.makeText(this, "Votre demande est en cours d'examen par l'administrateur.", Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Envoyer une demande de logement ?")
                    .setMessage("Logement : " + listing.title + "\nAdresse : " + listing.address + "\nLoyer : " + listing.monthlyRent + listing.currencySymbol + "/mois\n\nL'administrateur examinera votre dossier. Une fois acceptée, vous recevrez votre document officiel de logement.")
                    .setPositiveButton("Envoyer la demande", (d, w) -> {
                        AuthResult res = authManager.housing().requestHousing(listing.id);
                        if (res.success) {
                            Toast.makeText(this, "Demande envoyée ! En attente de validation admin.", Toast.LENGTH_LONG).show();
                            refreshReserveButton(btnReserve, tvReserveLabel);
                        } else {
                            Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                        }
                    })
                    .setNegativeButton("Annuler", null)
                    .show();
        });

        // Barre de navigation inférieure unifiée Candidat
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_HOUSING);
    }

    private void showPhotoAt(int index) {
        if (galleryPhotos.isEmpty()) return;
        photoIdx = Math.max(0, Math.min(index, galleryPhotos.size() - 1));
        int fallback = listing != null ? HousingRepository.resolveDrawable(listing.photoKey) : R.drawable.photo_housing_bastille;
        ImageLoader.loadInto(imgHero, galleryPhotos.get(photoIdx), fallback);
        tvCounter.setText((photoIdx + 1) + "/" + galleryPhotos.size());
    }

    private void buildThumbnailStrip() {
        if (thumbsContainer == null) return;
        thumbsContainer.removeAllViews();
        int fallback = listing != null ? HousingRepository.resolveDrawable(listing.photoKey) : R.drawable.photo_housing_bastille;

        for (int i = 0; i < galleryPhotos.size(); i++) {
            final int idx = i;
            CardView card = new CardView(this);
            card.setRadius(dp(10));
            card.setCardElevation(dp(1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(74), dp(54));
            lp.setMarginEnd(dp(8));
            card.setLayoutParams(lp);
            card.setClickable(true);
            card.setFocusable(true);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ImageLoader.loadInto(iv, galleryPhotos.get(i), fallback);
            card.addView(iv);

            card.setOnClickListener(v -> showPhotoAt(idx));
            thumbsContainer.addView(card);
        }
    }

    private void refreshReserveButton(View btn, TextView label) {
        if (listing == null || btn == null || label == null) return;
        String status = authManager.housing().getCandidateBookingStatus(listing.id);
        if ("CONFIRMED".equalsIgnoreCase(status)) {
            label.setText("Voir mon document");
            btn.setBackgroundResource(R.drawable.bg_badge_green_soft);
            label.setTextColor(Color.parseColor("#059669"));
        } else if ("PENDING".equalsIgnoreCase(status)) {
            label.setText("En attente admin");
            btn.setBackgroundResource(R.drawable.bg_pill_inactive);
            label.setTextColor(Color.parseColor("#B45309"));
        } else {
            label.setText("Faire une demande");
            btn.setBackgroundResource(R.drawable.bg_button_primary);
            label.setTextColor(Color.WHITE);
        }
    }

    private void updateFavIcon(boolean isFav) {
        icFav.setImageResource(isFav ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        icFav.setColorFilter(isFav ? Color.parseColor("#EF4444") : Color.parseColor("#0F172A"));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
