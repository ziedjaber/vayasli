package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class OnboardingStep2Activity extends AppCompatActivity {

    private TextView tvEducation, tvCity;
    private String selectedCountry = "France";
    private String[] targetCities;

    private final String[] educationLevels = {
            "Bachelor's Degree",
            "Master's Degree",
            "PhD / Doctorate",
            "Language Course",
            "Young Professional / Work"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AuthManager.getInstance(this).requireAuthenticated(this) == null) {
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step2);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step2_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String extraCountry = getIntent().getStringExtra("country");
        if (extraCountry != null && !extraCountry.trim().isEmpty()) {
            selectedCountry = extraCountry.trim();
        }
        targetCities = MobilityRepository.getCitiesForCountry(selectedCountry);

        tvEducation = findViewById(R.id.tv_education_value);
        tvCity = findViewById(R.id.tv_city_value);

        tvEducation.setText("Master's Degree");
        tvCity.setText(targetCities[0]);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Aide — Étape 2 sur 4")
                        .setMessage("Indiquez votre niveau d'études ou projet professionnel ainsi que votre ville cible en " + selectedCountry + ".")
                        .setPositiveButton("Compris", null)
                        .show());

        findViewById(R.id.selector_education).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Education Level")
                        .setItems(educationLevels, (dialog, which) -> tvEducation.setText(educationLevels[which]))
                        .show());

        findViewById(R.id.selector_city).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Target City (" + selectedCountry + ")")
                        .setItems(targetCities, (dialog, which) -> tvCity.setText(targetCities[which]))
                        .show());

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            Intent intent = new Intent(OnboardingStep2Activity.this, OnboardingStep3Activity.class);
            intent.putExtra("country", selectedCountry);
            intent.putExtra("education", tvEducation.getText().toString());
            intent.putExtra("city", tvCity.getText().toString());
            startActivity(intent);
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
}
