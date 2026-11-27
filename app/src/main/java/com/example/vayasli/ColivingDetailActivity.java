package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class ColivingDetailActivity extends AppCompatActivity {

    private AuthManager authManager;
    private AuthManager.HousingListing listing;
    private ImageView imgHero, icFav;
    private TextView tvCounter, tvDesc, btnReadMore;
    private boolean descExpanded = false;
    private int photoIdx = 0;

    private final int[] galleryPhotos = {
            R.drawable.img_apartment_marais,
            R.drawable.img_apartment_paris,
            R.drawable.img_apartment_lyon,
            R.drawable.img_apartment_bordeaux
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireAuthenticated(this) == null) {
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
        listing = authManager.getHousingById(housingId);
        if (listing == null) {
            java.util.List<AuthManager.HousingListing> all = authManager.queryHousingListings(false, 0, "ALL", "ALL");
            if (!all.isEmpty()) listing = all.get(0);
        }

        imgHero = findViewById(R.id.img_detail_hero);
        icFav = findViewById(R.id.ic_detail_favorite);
        tvCounter = findViewById(R.id.tv_gallery_counter);
        tvDesc = findViewById(R.id.tv_detail_description);
        btnReadMore = findViewById(R.id.btn_read_more);

        if (listing != null) {
            galleryPhotos[0] = AuthManager.resolveHousingDrawable(listing.photoKey);
            imgHero.setImageResource(galleryPhotos[0]);
            ((TextView) findViewById(R.id.tv_detail_title)).setText(listing.title);
            ((TextView) findViewById(R.id.tv_detail_address)).setText(listing.address);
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
            updateFavIcon(authManager.isHousingFavorited(listing.id));
        }

        findViewById(R.id.btn_gallery_prev).setOnClickListener(v -> {
            photoIdx = (photoIdx - 1 + galleryPhotos.length) % galleryPhotos.length;
            imgHero.setImageResource(galleryPhotos[photoIdx]);
            tvCounter.setText((photoIdx + 1) + "/" + galleryPhotos.length);
        });

        findViewById(R.id.btn_gallery_next).setOnClickListener(v -> {
            photoIdx = (photoIdx + 1) % galleryPhotos.length;
            imgHero.setImageResource(galleryPhotos[photoIdx]);
            tvCounter.setText((photoIdx + 1) + "/" + galleryPhotos.length);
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
                boolean nowFav = authManager.toggleHousingFavorite(listing.id);
                updateFavIcon(nowFav);
                Toast.makeText(this, nowFav ? "Ajouté à vos favoris" : "Retiré des favoris", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_chat_host).setOnClickListener(v ->
                startActivity(new Intent(this, MessagesActivity.class)));

        findViewById(R.id.btn_reserve_visa).setOnClickListener(v -> {
            if (listing == null) return;
            new AlertDialog.Builder(this)
                    .setTitle("Confirmer la réservation Visa ?")
                    .setMessage("Logement : " + listing.title + "\nAdresse : " + listing.address + "\nLoyer : " + listing.monthlyRent + listing.currencySymbol + "/mois\n\nVotre Attestation d'Hébergement PDF officielle sera générée immédiatement.")
                    .setPositiveButton("Réserver & Générer PDF", (d, w) -> {
                        AuthManager.VisaDocument doc = authManager.bookHousingForVisa(listing.id);
                        Toast.makeText(this, "Réservation confirmée ! Attestation générée.", Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(this, DocumentPreviewActivity.class);
                        if (doc != null) {
                            intent.putExtra("docId", doc.id);
                            intent.putExtra("docType", doc.type.name());
                            intent.putExtra("docCode", doc.documentCode);
                        }
                        intent.putExtra("housingTitle", listing.title);
                        intent.putExtra("housingAddress", listing.address);
                        startActivity(intent);
                    })
                    .setNegativeButton("Annuler", null)
                    .show();
        });

        findViewById(R.id.nav_home).setOnClickListener(v ->
                startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_housing).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs_center).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_visas).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void updateFavIcon(boolean isFav) {
        icFav.setImageResource(isFav ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        icFav.setColorFilter(isFav ? Color.parseColor("#EF4444") : Color.parseColor("#0F172A"));
    }
}
