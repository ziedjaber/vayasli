package com.example.vayasli;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

/**
 * Admin Housing CRUD Module (/admin/housing):
 * Full Admin control over Visa-Ready housing listings in SQLite (Create, Read, Update, Delete).
 */
public class AdminHousingActivity extends AppCompatActivity {

    private AuthManager authManager;
    private LinearLayout containerHousing;
    private TextView tvCount;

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

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_admin_add_housing).setOnClickListener(v -> showHousingFormDialog(null));

        refreshList();
    }

    private void refreshList() {
        List<AuthManager.HousingListing> list = authManager.adminGetAllHousing();
        tvCount.setText("LOGEMENTS ENREGISTRÉS (" + list.size() + ")");
        containerHousing.removeAllViews();

        for (AuthManager.HousingListing item : list) {
            containerHousing.addView(buildAdminCard(item));
        }
    }

    private LinearLayout buildAdminCard(AuthManager.HousingListing h) {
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
        tvBadge.setText(h.isVisaReady ? "VISA-READY" : "STANDARD");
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
                + "\n" + h.address + (h.isAvailable ? " • Disponible" : " • Masqué"));
        tvMeta.setTextColor(Color.parseColor("#64748B"));
        tvMeta.setTextSize(12.5f);
        tvMeta.setPadding(0, dp(6), 0, dp(12));
        card.addView(tvMeta);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnEdit = makeBtn("Modifier", "#1D4ED8", R.drawable.bg_input_box);
        btnEdit.setOnClickListener(v -> showHousingFormDialog(h));
        actions.addView(btnEdit);

        TextView btnDel = makeBtn("Supprimer", "#DC2626", R.drawable.bg_error_banner);
        ((LinearLayout.LayoutParams) btnDel.getLayoutParams()).leftMargin = dp(8);
        btnDel.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Supprimer ce logement ?")
                .setMessage("Supprimer « " + h.title + " » de la base SQLite ?")
                .setPositiveButton("Supprimer", (d, w) -> {
                    authManager.adminDeleteHousing(h.id);
                    Toast.makeText(this, "Logement supprimé.", Toast.LENGTH_SHORT).show();
                    refreshList();
                })
                .setNegativeButton("Annuler", null)
                .show());
        actions.addView(btnDel);

        card.addView(actions);
        return card;
    }

    private void showHousingFormDialog(AuthManager.HousingListing existing) {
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

        String[] types = {"STUDIO", "COLOCATION"};
        Spinner spType = new Spinner(this);
        spType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types));
        if (isEdit && "COLOCATION".equalsIgnoreCase(existing.housingType)) spType.setSelection(1);
        form.addView(spType);

        EditText etTotalSpots = addField(form, "Places totales (colocation)", isEdit ? String.valueOf(existing.totalSpots) : "1", InputType.TYPE_CLASS_NUMBER);
        EditText etOccSpots = addField(form, "Places occupées", isEdit ? String.valueOf(existing.occupiedSpots) : "0", InputType.TYPE_CLASS_NUMBER);
        EditText etAmenities = addField(form, "Équipements (séparés par virgule)", isEdit ? existing.amenities : "Meublé,Charges incl.,Fibre Optique", InputType.TYPE_CLASS_TEXT);

        CheckBox cbVisa = new CheckBox(this);
        cbVisa.setText("Certifié VISA-READY");
        cbVisa.setChecked(!isEdit || existing.isVisaReady);
        form.addView(cbVisa);

        CheckBox cbAvail = new CheckBox(this);
        cbAvail.setText("Visible / Disponible dans le catalogue");
        cbAvail.setChecked(!isEdit || existing.isAvailable);
        form.addView(cbAvail);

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

                    AuthManager.AuthResult res;
                    if (isEdit) {
                        res = authManager.adminUpdateHousing(
                                existing.id, etTitle.getText().toString(), etDesc.getText().toString(),
                                country, etCity.getText().toString(), etAddress.getText().toString(),
                                rent, sqm, type, total, occ, etAmenities.getText().toString(),
                                cbVisa.isChecked(), cbAvail.isChecked());
                    } else {
                        res = authManager.adminCreateHousing(
                                etTitle.getText().toString(), etDesc.getText().toString(),
                                country, etCity.getText().toString(), etAddress.getText().toString(),
                                rent, sqm, type, total, occ, etAmenities.getText().toString(),
                                "COLOCATION".equals(type) ? "marais" : "paris", cbVisa.isChecked());
                    }
                    if (!res.success) {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, isEdit ? "Logement mis à jour !" : "Logement ajouté !", Toast.LENGTH_SHORT).show();
                        refreshList();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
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
