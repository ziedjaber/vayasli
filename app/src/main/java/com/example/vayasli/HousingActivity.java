package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

public class HousingActivity extends AppCompatActivity {

    private AuthManager authManager;
    private LinearLayout containerListings, pillVisaFriendly, boxMapPreview;
    private TextView tvHeaderTitle, tvUnitsCount, tvFilterPrice, tvFilterCity;

    private boolean visaReadyOnly = true;
    private int maxRentFilter = 0; // 0 = no limit
    private String cityFilter = "ALL";
    private String typeFilter = "ALL";
    private boolean mapMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireAuthenticated(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_housing);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.housing_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvHeaderTitle = findViewById(R.id.tv_housing_header_title);
        tvUnitsCount = findViewById(R.id.tv_housing_units_count);
        tvFilterPrice = findViewById(R.id.tv_filter_price_label);
        tvFilterCity = findViewById(R.id.tv_filter_city_label);
        pillVisaFriendly = findViewById(R.id.pill_visa_friendly);
        boxMapPreview = findViewById(R.id.box_housing_map_preview);
        containerListings = findViewById(R.id.container_housing_listings);

        AuthManager.MobilityProfile profile = authManager.getCurrentMobilityProfile();
        String targetCity = (profile != null && profile.targetCity != null && !profile.targetCity.isEmpty())
                ? profile.targetCity : "Paris";
        tvHeaderTitle.setText("Housing in " + targetCity);

        findViewById(R.id.btn_top_map).setOnClickListener(v -> {
            mapMode = !mapMode;
            boxMapPreview.setVisibility(mapMode ? View.VISIBLE : View.GONE);
            Toast.makeText(this, mapMode ? "Vue Carte activée" : "Vue Liste activée", Toast.LENGTH_SHORT).show();
        });

        pillVisaFriendly.setOnClickListener(v -> {
            visaReadyOnly = !visaReadyOnly;
            pillVisaFriendly.setBackgroundResource(visaReadyOnly ? R.drawable.bg_pill_active : R.drawable.bg_card_white);
            Toast.makeText(this, visaReadyOnly ? "Filtre Visa-friendly activé" : "Tous les logements affichés", Toast.LENGTH_SHORT).show();
            refreshListings();
        });

        findViewById(R.id.pill_price).setOnClickListener(v -> showPriceFilterDialog());
        findViewById(R.id.pill_city).setOnClickListener(v -> showCityFilterDialog());
        findViewById(R.id.btn_tune).setOnClickListener(v -> showTypeFilterDialog());

        // Bottom Nav
        findViewById(R.id.housing_tab_home).setOnClickListener(v ->
                startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.housing_tab_jobs_center).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.housing_tab_visas).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.housing_tab_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        refreshListings();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (authManager != null && containerListings != null) {
            refreshListings();
        }
    }

    private void showPriceFilterDialog() {
        String[] labels = {"Tous les loyers", "Max 700 /mois", "Max 900 /mois", "Max 1,200 /mois"};
        int[] values = {0, 700, 900, 1200};
        new AlertDialog.Builder(this)
                .setTitle("Filtrer par loyer mensuel")
                .setItems(labels, (d, which) -> {
                    maxRentFilter = values[which];
                    tvFilterPrice.setText(which == 0 ? "Price" : "≤ " + values[which]);
                    refreshListings();
                })
                .show();
    }

    private void showCityFilterDialog() {
        String[] cities = {"Toutes les villes", "Paris", "Lyon", "Bordeaux", "Berlin", "Montréal", "Sydney"};
        new AlertDialog.Builder(this)
                .setTitle("Filtrer par ville")
                .setItems(cities, (d, which) -> {
                    if (which == 0) {
                        cityFilter = "ALL";
                        tvFilterCity.setText("City");
                    } else {
                        cityFilter = cities[which];
                        tvFilterCity.setText(cityFilter);
                        tvHeaderTitle.setText("Housing in " + cityFilter);
                    }
                    refreshListings();
                })
                .show();
    }

    private void showTypeFilterDialog() {
        String[] types = {"Tous les types", "Studio uniquement", "Colocation uniquement"};
        String[] keys = {"ALL", "STUDIO", "COLOCATION"};
        new AlertDialog.Builder(this)
                .setTitle("Filtres avancés — Type de logement")
                .setItems(types, (d, which) -> {
                    typeFilter = keys[which];
                    refreshListings();
                })
                .show();
    }

    private void refreshListings() {
        List<AuthManager.HousingListing> items = authManager.queryHousingListings(
                visaReadyOnly, maxRentFilter, cityFilter, typeFilter);
        tvUnitsCount.setText(items.size() + " available units found");
        containerListings.removeAllViews();

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Aucun logement disponible pour ces critères.\nEssayez d'élargir vos filtres.");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(48), dp(16), dp(48));
            containerListings.addView(empty);
            return;
        }

        for (AuthManager.HousingListing listing : items) {
            containerListings.addView(buildHousingCard(listing));
        }
    }

    private LinearLayout buildHousingCard(AuthManager.HousingListing listing) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_white);
        card.setElevation(dp(1));
        card.setClickable(true);
        card.setFocusable(true);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(18);
        card.setLayoutParams(cardLp);

        // Top Photo Frame
        FrameLayout photoFrame = new FrameLayout(this);
        photoFrame.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(175)));

        ImageView img = new ImageView(this);
        img.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setImageResource(AuthManager.resolveHousingDrawable(listing.photoKey));
        photoFrame.addView(img);

        if (listing.isVisaReady) {
            TextView badge = new TextView(this);
            badge.setText("✓ VISA-READY");
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(11f);
            badge.setTypeface(null, Typeface.BOLD);
            badge.setBackgroundResource(R.drawable.bg_pill_active);
            badge.getBackground().setTint(ContextCompat.getColor(this, R.color.visa_green));
            badge.setPadding(dp(10), dp(5), dp(10), dp(5));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
            blp.setMargins(dp(12), dp(12), dp(12), dp(12));
            badge.setLayoutParams(blp);
            photoFrame.addView(badge);
        }

        // Favorite Heart Button
        boolean isFav = authManager.isHousingFavorited(listing.id);
        FrameLayout favBtn = new FrameLayout(this);
        favBtn.setBackgroundResource(R.drawable.bg_card_white);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP | Gravity.END);
        flp.setMargins(dp(12), dp(12), dp(12), dp(12));
        favBtn.setLayoutParams(flp);

        ImageView favIcon = new ImageView(this);
        FrameLayout.LayoutParams filp = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER);
        favIcon.setLayoutParams(filp);
        favIcon.setImageResource(isFav ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        favIcon.setColorFilter(isFav ? Color.parseColor("#EF4444") : Color.parseColor("#64748B"));
        favBtn.addView(favIcon);
        favBtn.setOnClickListener(v -> {
            boolean nowFav = authManager.toggleHousingFavorite(listing.id);
            favIcon.setImageResource(nowFav ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
            favIcon.setColorFilter(nowFav ? Color.parseColor("#EF4444") : Color.parseColor("#64748B"));
            Toast.makeText(this, nowFav ? "Ajouté aux favoris" : "Retiré des favoris", Toast.LENGTH_SHORT).show();
        });
        photoFrame.addView(favBtn);

        // Price Pill
        TextView pricePill = new TextView(this);
        pricePill.setText(listing.monthlyRent + listing.currencySymbol + "/mo");
        pricePill.setTextColor(ContextCompat.getColor(this, R.color.primary));
        pricePill.setTextSize(15f);
        pricePill.setTypeface(null, Typeface.BOLD);
        pricePill.setBackgroundResource(R.drawable.bg_card_white);
        pricePill.setPadding(dp(12), dp(6), dp(12), dp(6));
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
        plp.setMargins(dp(12), dp(12), dp(12), dp(12));
        pricePill.setLayoutParams(plp);
        photoFrame.addView(pricePill);

        card.addView(photoFrame);

        // Details Body
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(listing.title);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        tvTitle.setTextSize(17f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        body.addView(tvTitle);

        TextView tvLoc = new TextView(this);
        tvLoc.setText("📍 " + listing.address);
        tvLoc.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        tvLoc.setTextSize(13f);
        tvLoc.setPadding(0, dp(4), 0, 0);
        body.addView(tvLoc);

        String typeText = "COLOCATION".equalsIgnoreCase(listing.housingType)
                ? "Coliving (" + listing.occupiedSpots + "/" + listing.totalSpots + " places)"
                : "Studio";
        TextView tvSpecs = new TextView(this);
        tvSpecs.setText(listing.surfaceSqm + "m²  •  " + typeText + "  •  " + listing.amenities.replace(",", " • "));
        tvSpecs.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        tvSpecs.setTextSize(12f);
        tvSpecs.setPadding(0, dp(6), 0, 0);
        body.addView(tvSpecs);

        // Full-width Blue Button: Générer preuve logement
        TextView btnProof = new TextView(this);
        btnProof.setText("📄  Générer preuve logement");
        btnProof.setTextColor(Color.WHITE);
        btnProof.setTextSize(14f);
        btnProof.setTypeface(null, Typeface.BOLD);
        btnProof.setGravity(Gravity.CENTER);
        btnProof.setBackgroundResource(R.drawable.bg_button_primary);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        btnLp.topMargin = dp(14);
        btnProof.setLayoutParams(btnLp);
        btnProof.setOnClickListener(v -> {
            AuthManager.VisaDocument doc = authManager.generateOfficialDocument(AuthManager.DocumentType.ATTESTATION_LOGEMENT);
            Intent intent = new Intent(this, DocumentPreviewActivity.class);
            if (doc != null) {
                intent.putExtra("docId", doc.id);
                intent.putExtra("docType", doc.type.name());
                intent.putExtra("docCode", doc.documentCode);
            }
            intent.putExtra("housingTitle", listing.title);
            intent.putExtra("housingAddress", listing.address);
            startActivity(intent);
        });
        body.addView(btnProof);

        card.addView(body);

        // Tap card -> open detailed view (/housing/[id])
        card.setOnClickListener(v -> {
            Intent intent = new Intent(this, ColivingDetailActivity.class);
            intent.putExtra("housingId", listing.id);
            startActivity(intent);
        });

        return card;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
