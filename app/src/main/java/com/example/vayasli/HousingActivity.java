package com.example.vayasli;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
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
    private WebView wvHousingMap;
    private List<HousingListing> currentItems = new java.util.ArrayList<>();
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
        if (authManager.requireCandidate(this) == null) {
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
        wvHousingMap = findViewById(R.id.wv_housing_map);
        containerListings = findViewById(R.id.container_housing_listings);
        setupInteractiveMap();

        MobilityProfile profile = authManager.mobility().getCurrentMobilityProfile();
        String targetCity = (profile != null && profile.targetCity != null && !profile.targetCity.isEmpty())
                ? profile.targetCity : "Paris";
        tvHeaderTitle.setText("Logements à " + targetCity);

        findViewById(R.id.btn_top_map).setOnClickListener(v -> {
            mapMode = !mapMode;
            boxMapPreview.setVisibility(mapMode ? View.VISIBLE : View.GONE);
            if (mapMode) {
                renderInteractiveMap(currentItems);
            }
            Toast.makeText(this, mapMode ? "Carte interactive activée" : "Vue Liste activée", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btn_close_map).setOnClickListener(v -> {
            mapMode = false;
            boxMapPreview.setVisibility(View.GONE);
        });

        pillVisaFriendly.setOnClickListener(v -> {
            visaReadyOnly = !visaReadyOnly;
            pillVisaFriendly.setBackgroundResource(visaReadyOnly ? R.drawable.bg_pill_active : R.drawable.bg_card_white);
            Toast.makeText(this, visaReadyOnly ? "Filtre Compatible Visa activé" : "Tous les logements affichés", Toast.LENGTH_SHORT).show();
            refreshListings();
        });

        findViewById(R.id.pill_price).setOnClickListener(v -> showPriceFilterDialog());
        findViewById(R.id.pill_city).setOnClickListener(v -> showCityFilterDialog());
        findViewById(R.id.btn_tune).setOnClickListener(v -> showTypeFilterDialog());

        // Barre de navigation unifiée Candidat
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_HOUSING);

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
                    tvFilterPrice.setText(which == 0 ? "Prix" : "≤ " + values[which]);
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
                        tvHeaderTitle.setText("Logements à " + cityFilter);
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
        List<HousingListing> items = authManager.housing().queryListings(
                visaReadyOnly, maxRentFilter, cityFilter, typeFilter);
        currentItems = items;
        tvUnitsCount.setText(items.size() + " logement(s) disponible(s)");
        if (mapMode) {
            renderInteractiveMap(items);
        }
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

        for (HousingListing listing : items) {
            containerListings.addView(buildHousingCard(listing));
        }
    }

    private LinearLayout buildHousingCard(HousingListing listing) {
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
        ImageLoader.loadInto(img, listing.imageUrl, HousingRepository.resolveDrawable(listing.photoKey));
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
        boolean isFav = authManager.housing().isFavorited(listing.id);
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
            boolean nowFav = authManager.housing().toggleFavorite(listing.id);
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
        tvLoc.setText(listing.address);
        tvLoc.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        tvLoc.setTextSize(13f);
        tvLoc.setGravity(Gravity.CENTER_VERTICAL);
        tvLoc.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_location, 0, 0, 0);
        tvLoc.setCompoundDrawablePadding(dp(4));
        tvLoc.setPadding(0, dp(4), 0, 0);
        body.addView(tvLoc);

        TextView btnMapsLink = new TextView(this);
        btnMapsLink.setText("Voir l'emplacement sur Google Maps");
        btnMapsLink.setTextColor(ContextCompat.getColor(this, R.color.primary));
        btnMapsLink.setTextSize(12.5f);
        btnMapsLink.setTypeface(null, Typeface.BOLD);
        btnMapsLink.setGravity(Gravity.CENTER_VERTICAL);
        btnMapsLink.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_map, 0, 0, 0);
        btnMapsLink.setCompoundDrawablePadding(dp(6));
        btnMapsLink.setBackgroundResource(R.drawable.bg_chip_selected_soft);
        btnMapsLink.setPadding(dp(12), dp(6), dp(12), dp(6));
        LinearLayout.LayoutParams mapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mapLp.topMargin = dp(8);
        btnMapsLink.setLayoutParams(mapLp);
        btnMapsLink.setOnClickListener(v ->
                MapsHelper.openInGoogleMaps(this, listing.latitude, listing.longitude, listing.title + " - " + listing.address));
        body.addView(btnMapsLink);

        String typeText = "COLOCATION".equalsIgnoreCase(listing.housingType)
                ? "Coliving (" + listing.occupiedSpots + "/" + listing.totalSpots + " places)"
                : "Studio";
        TextView tvSpecs = new TextView(this);
        tvSpecs.setText(listing.surfaceSqm + "m²  •  " + typeText + "  •  " + listing.amenities.replace(",", " • "));
        tvSpecs.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        tvSpecs.setTextSize(12f);
        tvSpecs.setPadding(0, dp(6), 0, 0);
        body.addView(tvSpecs);

        // Action Button gated behind Admin approval
        String bookingStatus = authManager.housing().getCandidateBookingStatus(listing.id);
        TextView btnProof = new TextView(this);
        btnProof.setTextSize(14f);
        btnProof.setTypeface(null, Typeface.BOLD);
        btnProof.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        btnLp.topMargin = dp(14);
        btnProof.setLayoutParams(btnLp);

        if ("CONFIRMED".equalsIgnoreCase(bookingStatus)) {
            btnProof.setText("Accepté — Voir mon document de logement");
            btnProof.setTextColor(Color.parseColor("#059669"));
            btnProof.setBackgroundResource(R.drawable.bg_badge_green_soft);
            btnProof.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check_circle, 0, 0, 0);
            btnProof.setCompoundDrawablePadding(dp(6));
            btnProof.setPadding(dp(14), 0, dp(14), 0);
            btnProof.setOnClickListener(v -> {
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
            });
        } else if ("PENDING".equalsIgnoreCase(bookingStatus)) {
            btnProof.setText("Demande en attente de validation admin");
            btnProof.setTextColor(Color.parseColor("#B45309"));
            btnProof.setBackgroundResource(R.drawable.bg_pill_inactive);
            btnProof.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_info, 0, 0, 0);
            btnProof.setCompoundDrawablePadding(dp(6));
            btnProof.setPadding(dp(14), 0, dp(14), 0);
            btnProof.setOnClickListener(v ->
                    Toast.makeText(this, "L'administrateur examine votre dossier. Vous recevrez votre document dès validation.", Toast.LENGTH_LONG).show());
        } else {
            btnProof.setText("Faire une demande de logement");
            btnProof.setTextColor(Color.WHITE);
            btnProof.setBackgroundResource(R.drawable.bg_button_primary);
            btnProof.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_mail, 0, 0, 0);
            btnProof.setCompoundDrawablePadding(dp(6));
            btnProof.setPadding(dp(14), 0, dp(14), 0);
            btnProof.setOnClickListener(v -> {
                AuthResult res = authManager.housing().requestHousing(listing.id);
                if (res.success) {
                    Toast.makeText(this, "Demande envoyée ! L'administrateur va vérifier votre dossier.", Toast.LENGTH_LONG).show();
                    refreshListings();
                } else {
                    Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                }
            });
        }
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

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    private void setupInteractiveMap() {
        if (wvHousingMap == null) return;
        WebSettings ws = wvHousingMap.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        wvHousingMap.setWebViewClient(new WebViewClient());
        wvHousingMap.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void openListing(String id) {
                runOnUiThread(() -> {
                    Intent intent = new Intent(HousingActivity.this, ColivingDetailActivity.class);
                    intent.putExtra("housingId", id);
                    startActivity(intent);
                });
            }

            @JavascriptInterface
            public void openMaps(double lat, double lng, String label) {
                runOnUiThread(() -> MapsHelper.openInGoogleMaps(HousingActivity.this, lat, lng, label));
            }
        }, "AndroidMap");
    }

    private void renderInteractiveMap(List<HousingListing> items) {
        if (wvHousingMap == null) return;
        TextView tvSummary = findViewById(R.id.tv_map_summary);
        if (tvSummary != null) {
            tvSummary.setText("Carte interactive • " + items.size() + " logement(s)");
        }
        StringBuilder markersJs = new StringBuilder();
        double centerLat = 48.8566;
        double centerLng = 2.3522;
        if (!items.isEmpty()) {
            centerLat = items.get(0).latitude;
            centerLng = items.get(0).longitude;
        }
        for (HousingListing h : items) {
            String safeTitle = h.title.replace("'", "\\'").replace("\"", "&quot;");
            String safeAddr = h.address.replace("'", "\\'").replace("\"", "&quot;");
            String price = h.monthlyRent + h.currencySymbol.trim();
            markersJs.append("var icon = L.divIcon({className:'v-pin-wrap', html:'<div class=\"v-pin\"><span class=\"v-dot\"></span>")
                    .append(price).append("</div>', iconSize:[76,30], iconAnchor:[38,15]});")
                    .append("var m = L.marker([").append(h.latitude).append(",").append(h.longitude).append("], {icon:icon}).addTo(map);")
                    .append("m.bindPopup('<div class=\"v-pop\">")
                    .append("<div class=\"v-pop-title\">").append(safeTitle).append("</div>")
                    .append("<div class=\"v-pop-addr\">").append(safeAddr).append("</div>")
                    .append("<div class=\"v-pop-price\">").append(price).append(" / mois</div>")
                    .append("<div class=\"v-pop-actions\">")
                    .append("<a href=\"#\" class=\"v-btn v-btn-blue\" onclick=\"AndroidMap.openListing(\\'").append(h.id).append("\\');return false;\">Détails</a>")
                    .append("<a href=\"#\" class=\"v-btn v-btn-green\" onclick=\"AndroidMap.openMaps(").append(h.latitude).append(",").append(h.longitude).append(",\\'").append(safeTitle).append("\\');return false;\">Google Maps ↗</a>")
                    .append("</div></div>');")
                    .append("bounds.push([").append(h.latitude).append(",").append(h.longitude).append("]);\n");
        }

        String html = "<!DOCTYPE html><html><head>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
                + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>"
                + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
                + "<style>"
                + "html,body,#map{margin:0;padding:0;width:100%;height:100%;font-family:-apple-system,Roboto,sans-serif;background:#F1F5F9;}"
                + ".v-pin{background:#1D4ED8;color:#fff;font-weight:700;font-size:12px;padding:5px 10px;border-radius:999px;border:2px solid #fff;box-shadow:0 3px 10px rgba(15,23,42,0.28);display:inline-flex;align-items:center;gap:5px;white-space:nowrap;}"
                + ".v-dot{width:7px;height:7px;border-radius:50%;background:#10B981;display:inline-block;}"
                + ".leaflet-popup-content-wrapper{border-radius:14px;box-shadow:0 8px 24px rgba(15,23,42,0.18);}"
                + ".v-pop{min-width:190px;padding:2px;}"
                + ".v-pop-title{font-weight:700;font-size:13px;color:#0F172A;margin-bottom:3px;}"
                + ".v-pop-addr{font-size:11px;color:#64748B;margin-bottom:6px;}"
                + ".v-pop-price{font-weight:800;font-size:14px;color:#1D4ED8;margin-bottom:10px;}"
                + ".v-pop-actions{display:flex;gap:6px;}"
                + ".v-btn{flex:1;text-align:center;text-decoration:none;font-size:11px;font-weight:700;padding:7px 8px;border-radius:8px;color:#fff !important;}"
                + ".v-btn-blue{background:#1D4ED8;}"
                + ".v-btn-green{background:#10B981;}"
                + "</style>"
                + "</head><body><div id='map'></div><script>"
                + "var map = L.map('map', {zoomControl:true}).setView([" + centerLat + "," + centerLng + "], 12);"
                + "L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png', {maxZoom:19, attribution:'© OpenStreetMap © CARTO'}).addTo(map);"
                + "var bounds = [];"
                + markersJs
                + "if(bounds.length > 1){ map.fitBounds(bounds, {padding:[36,36]}); }"
                + "</script></body></html>";
        wvHousingMap.loadDataWithBaseURL("https://unpkg.com/", html, "text/html", "UTF-8", null);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
