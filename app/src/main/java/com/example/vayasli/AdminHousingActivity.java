package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Admin Housing CRUD Module (/admin/housing):
 * Full Admin control over Visa-Ready housing listings in SQLite:
 * Create, Edit, Multi-photo picker, Toggle Visa-Ready, Delete, View Reservations, and host attestation info.
 */
public class AdminHousingActivity extends AppCompatActivity {

    private AuthManager authManager;
    private LinearLayout containerHousing;
    private TextView tvCount, tvReservationsLabel;

    private final List<String> pendingSelectedPhotos = new ArrayList<>();
    private TextView activeDialogPhotosLabel;
    private LinearLayout activeDialogPhotosPreview;

    private final ActivityResultLauncher<String[]> multiPhotoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    for (Uri uri : uris) {
                        String path = copyHousingPhotoLocally(uri);
                        if (path != null) {
                            pendingSelectedPhotos.add(path);
                        }
                    }
                    refreshDialogPhotosPreview();
                    Toast.makeText(this, uris.size() + " photo(s) ajoutée(s) !", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireAdmin(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_housing);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_housing_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        containerHousing = findViewById(R.id.container_admin_housing);
        tvCount = findViewById(R.id.tv_admin_housing_count);
        tvReservationsLabel = findViewById(R.id.tv_admin_reservations_label);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_admin_open_reservations).setOnClickListener(v ->
                startActivity(new Intent(this, AdminReservationsActivity.class)));
        findViewById(R.id.btn_admin_add_housing).setOnClickListener(v ->
                startActivity(new Intent(this, AdminHousingFormActivity.class)));

        AdminNavHelper.setup(this, AdminNavHelper.TAB_HOUSING);
        refreshList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (authManager != null && containerHousing != null) {
            AdminNavHelper.setup(this, AdminNavHelper.TAB_HOUSING);
        refreshList();
        }
    }

    private void refreshList() {
        List<HousingListing> list = authManager.housing().adminGetAll();
        tvCount.setText("LOGEMENTS ENREGISTRÉS (" + list.size() + ")");
        int pendingRes = authManager.housing().adminQueryReservations("PENDING", null).size();
        tvReservationsLabel.setText("Suivi des Réservations Visa (" + pendingRes + " en attente)");

        containerHousing.removeAllViews();
        for (HousingListing item : list) {
            containerHousing.addView(buildAdminCard(item));
        }
    }

    private LinearLayout buildAdminCard(HousingListing h) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_auth_card);
        int pad = dp(16);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(h.title);
        tvTitle.setTextColor(Color.parseColor("#0F172A"));
        tvTitle.setTextSize(15.5f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(tvTitle);

        TextView tvBadge = new TextView(this);
        tvBadge.setText(h.isVisaReady ? "✓ VISA-READY" : "NON CERTIFIÉ");
        tvBadge.setTextSize(10f);
        tvBadge.setTypeface(null, Typeface.BOLD);
        tvBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        tvBadge.setBackgroundResource(h.isVisaReady ? R.drawable.bg_badge_green_soft : R.drawable.bg_pill_inactive);
        tvBadge.setTextColor(h.isVisaReady ? Color.parseColor("#059669") : Color.parseColor("#475569"));
        top.addView(tvBadge);
        card.addView(top);

        TextView tvMeta = new TextView(this);
        String spots = "COLOCATION".equalsIgnoreCase(h.housingType)
                ? " • " + h.occupiedSpots + "/" + h.totalSpots + " places" : "";
        tvMeta.setText(h.city + " (" + h.country + ") • " + h.monthlyRent + h.currencySymbol + "/mois • " + h.surfaceSqm + "m² • " + h.housingType + spots
                + "\n" + h.address + " • Hébergeur : " + h.hostFullName);
        tvMeta.setTextColor(Color.parseColor("#64748B"));
        tvMeta.setTextSize(12.5f);
        tvMeta.setPadding(0, dp(6), 0, dp(12));
        card.addView(tvMeta);

        // Row 1 of actions: Modifier | Activer/Désactiver Visa-Ready
        LinearLayout actions1 = new LinearLayout(this);
        actions1.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnEdit = makeBtn("Modifier", "#1D4ED8", R.drawable.bg_input_box);
        btnEdit.setOnClickListener(v -> {
            Intent intent = new Intent(this, AdminHousingFormActivity.class);
            intent.putExtra("housingId", h.id);
            startActivity(intent);
        });
        actions1.addView(btnEdit);

        TextView btnToggleVisa = makeBtn(
                h.isVisaReady ? "Désactiver Visa" : "Activer Visa-Ready",
                h.isVisaReady ? "#D97706" : "#059669",
                h.isVisaReady ? R.drawable.bg_icon_amber : R.drawable.bg_badge_green_soft);
        ((LinearLayout.LayoutParams) btnToggleVisa.getLayoutParams()).leftMargin = dp(8);
        btnToggleVisa.setOnClickListener(v -> {
            authManager.housing().adminToggleVisaReady(h.id, !h.isVisaReady);
            Toast.makeText(this, !h.isVisaReady ? "Logement certifié Visa-Ready" : "Badge Visa-Ready désactivé", Toast.LENGTH_SHORT).show();
            AdminNavHelper.setup(this, AdminNavHelper.TAB_HOUSING);
        refreshList();
        });
        actions1.addView(btnToggleVisa);
        card.addView(actions1);

        // Row 2 of actions: Voir réservations | Supprimer
        LinearLayout actions2 = new LinearLayout(this);
        actions2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams a2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        a2lp.topMargin = dp(8);
        actions2.setLayoutParams(a2lp);

        TextView btnRes = makeBtn("Voir réservations", "#1D4ED8", R.drawable.bg_chip_selected_soft);
        btnRes.setOnClickListener(v -> {
            Intent intent = new Intent(this, AdminReservationsActivity.class);
            intent.putExtra("housingId", h.id);
            startActivity(intent);
        });
        actions2.addView(btnRes);

        TextView btnDel = makeBtn("Supprimer", "#DC2626", R.drawable.bg_error_banner);
        ((LinearLayout.LayoutParams) btnDel.getLayoutParams()).leftMargin = dp(8);
        btnDel.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Supprimer ce logement ?")
                .setMessage("Supprimer « " + h.title + " » de la base SQLite ?")
                .setPositiveButton("Supprimer", (d, w) -> {
                    authManager.housing().adminDelete(h.id);
                    Toast.makeText(this, "Logement supprimé.", Toast.LENGTH_SHORT).show();
                    AdminNavHelper.setup(this, AdminNavHelper.TAB_HOUSING);
        refreshList();
                })
                .setNegativeButton("Annuler", null)
                .show());
        actions2.addView(btnDel);
        card.addView(actions2);

        return card;
    }

    private void showHousingFormDialog(HousingListing existing) {
        boolean isEdit = existing != null;

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        form.setPadding(pad, dp(10), pad, dp(4));
        scroll.addView(form);

        EditText etTitle = addField(form, "Titre du logement", isEdit ? existing.title : "", InputType.TYPE_CLASS_TEXT);
        EditText etDesc = addField(form, "Description", isEdit ? existing.description : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        String[] countries = {"France", "Germany", "Canada", "Australia"};
        Spinner spCountry = new Spinner(this);
        spCountry.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, countries));
        if (isEdit) {
            for (int i = 0; i < countries.length; i++) {
                if (countries[i].equalsIgnoreCase(existing.country)) spCountry.setSelection(i);
            }
        }
        form.addView(spCountry);

        EditText etCity = addField(form, "Ville (ex: Paris, Lyon, Berlin...)", isEdit ? existing.city : "Paris", InputType.TYPE_CLASS_TEXT);
        EditText etAddress = addField(form, "Adresse complète", isEdit ? existing.address : "", InputType.TYPE_CLASS_TEXT);
        EditText etRent = addField(form, "Loyer mensuel (nombre)", isEdit ? String.valueOf(existing.monthlyRent) : "850", InputType.TYPE_CLASS_NUMBER);
        EditText etSqm = addField(form, "Surface (m²)", isEdit ? String.valueOf(existing.surfaceSqm) : "22", InputType.TYPE_CLASS_NUMBER);

        String[] types = {"STUDIO", "COLOCATION", "APARTMENT"};
        Spinner spType = new Spinner(this);
        spType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types));
        if (isEdit) {
            if ("COLOCATION".equalsIgnoreCase(existing.housingType)) spType.setSelection(1);
            else if ("APARTMENT".equalsIgnoreCase(existing.housingType)) spType.setSelection(2);
        }
        form.addView(spType);

        EditText etTotalSpots = addField(form, "Places totales (colocation)", isEdit ? String.valueOf(existing.totalSpots) : "1", InputType.TYPE_CLASS_NUMBER);
        EditText etOccSpots = addField(form, "Places occupées", isEdit ? String.valueOf(existing.occupiedSpots) : "0", InputType.TYPE_CLASS_NUMBER);
        EditText etAmenities = addField(form, "Équipements (séparés par virgule)", isEdit ? existing.amenities : "Meublé,Charges incl.,Fibre Optique", InputType.TYPE_CLASS_TEXT);
        EditText etHostName = addField(form, "Nom complet du bailleur / hébergeur", isEdit ? existing.hostFullName : "M. Jean-Pierre Laurent", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText etHostBirth = addField(form, "Date & lieu de naissance bailleur (attestation)", isEdit ? existing.hostBirthInfo : "né le 14/05/1975 à Paris", InputType.TYPE_CLASS_TEXT);

        CheckBox cbFurnished = new CheckBox(this);
        cbFurnished.setText("Logement Meublé");
        cbFurnished.setChecked(!isEdit || existing.isFurnished);
        form.addView(cbFurnished);

        CheckBox cbVisa = new CheckBox(this);
        cbVisa.setText("Certifié VISA-READY");
        cbVisa.setChecked(!isEdit || existing.isVisaReady);
        form.addView(cbVisa);

        CheckBox cbAvail = new CheckBox(this);
        cbAvail.setText("Visible / Disponible dans le catalogue");
        cbAvail.setChecked(!isEdit || existing.isAvailable);
        form.addView(cbAvail);

        // Multi-Photo Picker Section
        pendingSelectedPhotos.clear();
        if (isEdit && existing.galleryImages != null && !existing.galleryImages.trim().isEmpty()) {
            pendingSelectedPhotos.addAll(existing.getGalleryList());
        }

        TextView btnPickPhotos = new TextView(this);
        btnPickPhotos.setText("Sélectionner plusieurs photos");
        btnPickPhotos.setTextColor(Color.WHITE);
        btnPickPhotos.setTextSize(13f);
        btnPickPhotos.setTypeface(null, Typeface.BOLD);
        btnPickPhotos.setGravity(Gravity.CENTER);
        btnPickPhotos.setBackgroundResource(R.drawable.bg_button_primary);
        LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        ppLp.topMargin = dp(12);
        btnPickPhotos.setLayoutParams(ppLp);
        btnPickPhotos.setOnClickListener(v ->
                multiPhotoPickerLauncher.launch(new String[]{"image/jpeg", "image/png", "image/webp", "image/*"}));
        form.addView(btnPickPhotos);

        activeDialogPhotosLabel = new TextView(this);
        activeDialogPhotosLabel.setTextColor(Color.parseColor("#64748B"));
        activeDialogPhotosLabel.setTextSize(12f);
        activeDialogPhotosLabel.setPadding(0, dp(6), 0, dp(6));
        form.addView(activeDialogPhotosLabel);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        activeDialogPhotosPreview = new LinearLayout(this);
        activeDialogPhotosPreview.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(activeDialogPhotosPreview);
        form.addView(hsv);
        refreshDialogPhotosPreview();

        new AlertDialog.Builder(this)
                .setTitle(isEdit ? "Modifier le logement" : "Ajouter un logement Visa-Ready")
                .setView(scroll)
                .setPositiveButton(isEdit ? "Enregistrer" : "Créer", (d, w) -> {
                    int rent = parseIntSafe(etRent.getText().toString(), 800);
                    int sqm = parseIntSafe(etSqm.getText().toString(), 20);
                    int total = parseIntSafe(etTotalSpots.getText().toString(), 1);
                    int occ = parseIntSafe(etOccSpots.getText().toString(), 0);
                    String country = countries[spCountry.getSelectedItemPosition()];
                    String type = types[spType.getSelectedItemPosition()];
                    String galleryJoined = pendingSelectedPhotos.isEmpty() ? null : TextUtils.join("|", pendingSelectedPhotos);

                    AuthResult res;
                    if (isEdit) {
                        res = authManager.housing().adminUpdate(
                                existing.id, etTitle.getText().toString(), etDesc.getText().toString(),
                                country, etCity.getText().toString(), etAddress.getText().toString(),
                                rent, sqm, type, total, occ, etAmenities.getText().toString(),
                                cbFurnished.isChecked(), cbVisa.isChecked(), cbAvail.isChecked(),
                                etHostName.getText().toString(), etHostBirth.getText().toString(),
                                galleryJoined);
                    } else {
                        res = authManager.housing().adminCreate(
                                etTitle.getText().toString(), etDesc.getText().toString(),
                                country, etCity.getText().toString(), etAddress.getText().toString(),
                                rent, sqm, type, total, occ, etAmenities.getText().toString(),
                                "COLOCATION".equals(type) ? "marais" : "paris",
                                cbFurnished.isChecked(), cbVisa.isChecked(),
                                etHostName.getText().toString(), etHostBirth.getText().toString(),
                                galleryJoined);
                    }
                    if (!res.success) {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, isEdit ? "Logement mis à jour !" : "Logement ajouté avec ses photos !", Toast.LENGTH_SHORT).show();
                        AdminNavHelper.setup(this, AdminNavHelper.TAB_HOUSING);
        refreshList();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void refreshDialogPhotosPreview() {
        if (activeDialogPhotosLabel == null || activeDialogPhotosPreview == null) return;
        activeDialogPhotosLabel.setText(pendingSelectedPhotos.isEmpty()
                ? "Aucune photo sélectionnée (photos par défaut utilisées)"
                : pendingSelectedPhotos.size() + " photo(s) sélectionnée(s) pour ce logement :");
        activeDialogPhotosPreview.removeAllViews();
        for (String path : pendingSelectedPhotos) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(48));
            lp.setMarginEnd(dp(6));
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ImageLoader.loadInto(iv, path, R.drawable.photo_housing_bastille);
            activeDialogPhotosPreview.addView(iv);
        }
    }

    private String copyHousingPhotoLocally(Uri uri) {
        try {
            File dir = new File(getFilesDir(), "housing_photos");
            if (!dir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }
            File dest = new File(dir, "housing_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 10000) + ".jpg");
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(dest)) {
                if (in == null) return null;
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
            return dest.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    private EditText addField(LinearLayout parent, String hint, String value, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(inputType);
        et.setText(value);
        parent.addView(et);
        return et;
    }

    private int parseIntSafe(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private TextView makeBtn(String text, String colorHex, int bgRes) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(bgRes);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
        return tv;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
