package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class OnboardingStep4Activity extends AppCompatActivity {

    private TextView chipNoVisa, chipApplied, chipGranted;
    private EditText etNationality;
    private MobilityProfile.VisaStatus selectedVisaStatus = MobilityProfile.VisaStatus.NO_VISA;
    private AuthManager authManager;

    private String selectedCountry = "France";
    private String selectedEducation = "Master's Degree";
    private String selectedCity = "Paris";
    private int selectedBudgetAmount = 1200;
    private String selectedArrivalDate = "September 1, 2026";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireAuthenticated(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step4);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step4_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String c = getIntent().getStringExtra("country");
        String e = getIntent().getStringExtra("education");
        String ct = getIntent().getStringExtra("city");
        int b = getIntent().getIntExtra("budgetAmount", 1200);
        String d = getIntent().getStringExtra("arrivalDate");
        if (c != null && !c.isEmpty()) selectedCountry = c;
        if (e != null && !e.isEmpty()) selectedEducation = e;
        if (ct != null && !ct.isEmpty()) selectedCity = ct;
        selectedBudgetAmount = b;
        if (d != null && !d.isEmpty()) selectedArrivalDate = d;

        etNationality = findViewById(R.id.et_nationality);
        View boxPicker = findViewById(R.id.box_nationality_picker);
        chipNoVisa = findViewById(R.id.chip_no_visa);
        chipApplied = findViewById(R.id.chip_applied);
        chipGranted = findViewById(R.id.chip_granted);

        View.OnClickListener openPicker = v -> showNationalityPickerDialog();
        boxPicker.setOnClickListener(openPicker);
        etNationality.setOnClickListener(openPicker);

        chipNoVisa.setOnClickListener(v -> selectVisaStatus(0, MobilityProfile.VisaStatus.NO_VISA));
        chipApplied.setOnClickListener(v -> selectVisaStatus(1, MobilityProfile.VisaStatus.APPLIED));
        chipGranted.setOnClickListener(v -> selectVisaStatus(2, MobilityProfile.VisaStatus.GRANTED));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Aide — Étape 4 sur 4")
                        .setMessage("Sélectionnez votre nationalité dans la liste et indiquez l'état actuel de votre demande de visa. Nous initialiserons immédiatement votre checklist personnalisée.")
                        .setPositiveButton("Compris", null)
                        .show());

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            String nationality = etNationality.getText().toString().trim();
            if (nationality.isEmpty()) {
                Toast.makeText(this, "Veuillez sélectionner votre nationalité dans la liste.", Toast.LENGTH_SHORT).show();
                showNationalityPickerDialog();
                return;
            }

            // Sauvegarde 1-to-1 MobilityProfile + onboardingCompleted = true + Checklist Visa dans SQLite
            AuthResult res = authManager.mobility().saveOnboardingProfile(
                    selectedCountry,
                    selectedEducation,
                    selectedCity,
                    selectedBudgetAmount,
                    selectedArrivalDate,
                    nationality,
                    selectedVisaStatus
            );

            if (!res.success) {
                Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                return;
            }

            Toast.makeText(this, "Profil de mobilité enregistré ! Checklist visa prête.", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(OnboardingStep4Activity.this, DashboardActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        findViewById(R.id.nav_home).setOnClickListener(v ->
                startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_housing).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void showNationalityPickerDialog() {
        List<String> allNationalities = Arrays.asList(MobilityRepository.getAllNationalities());
        List<String> filtered = new ArrayList<>(allNationalities);

        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * density);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, Math.round(8 * density), pad, 0);

        EditText searchInput = new EditText(this);
        searchInput.setHint("Rechercher un pays (ex: Tunisie, Maroc, Palestine...)");
        searchInput.setSingleLine(true);
        container.addView(searchInput);

        ListView listView = new ListView(this);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Math.round(320 * density));
        listLp.topMargin = Math.round(8 * density);
        listView.setLayoutParams(listLp);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, filtered);
        listView.setAdapter(adapter);
        container.addView(listView);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Sélectionnez votre nationalité")
                .setView(container)
                .setNegativeButton("Annuler", null)
                .create();

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().toLowerCase(Locale.ROOT).trim();
                filtered.clear();
                for (String nat : allNationalities) {
                    if (q.isEmpty() || nat.toLowerCase(Locale.ROOT).contains(q)) {
                        filtered.add(nat);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            String chosen = filtered.get(position);
            etNationality.setText(chosen);
            etNationality.setError(null);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void selectVisaStatus(int index, MobilityProfile.VisaStatus status) {
        selectedVisaStatus = status;
        TextView[] chips = {chipNoVisa, chipApplied, chipGranted};
        int primaryColor = ContextCompat.getColor(this, R.color.primary);
        int darkColor = ContextCompat.getColor(this, R.color.text_slate_900);

        for (int i = 0; i < chips.length; i++) {
            if (i == index) {
                chips[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_chip_selected_soft));
                chips[i].setTextColor(primaryColor);
            } else {
                chips[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_input_box));
                chips[i].setTextColor(darkColor);
            }
        }
    }
}
