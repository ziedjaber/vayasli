package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class OnboardingStep1Activity extends AppCompatActivity {

    private LinearLayout cardFrance, cardGermany, cardCanada, cardAustralia;
    private ImageView checkFrance, checkGermany, checkCanada, checkAustralia;
    private String selectedCountry = "France";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AuthManager.getInstance(this).requireAuthenticated(this) == null) {
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step1);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step1_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        cardFrance = findViewById(R.id.card_france);
        cardGermany = findViewById(R.id.card_germany);
        cardCanada = findViewById(R.id.card_canada);
        cardAustralia = findViewById(R.id.card_australia);

        checkFrance = findViewById(R.id.icon_check_france);
        checkGermany = findViewById(R.id.icon_check_germany);
        checkCanada = findViewById(R.id.icon_check_canada);
        checkAustralia = findViewById(R.id.icon_check_australia);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Aide — Étape 1 sur 4")
                        .setMessage("Sélectionnez le pays dans lequel vous souhaitez étudier ou travailler. Vayasli adaptera automatiquement les villes, la devise et la checklist de documents visa.")
                        .setPositiveButton("Compris", null)
                        .show());

        cardFrance.setOnClickListener(v -> selectCountry(0, "France"));
        cardGermany.setOnClickListener(v -> selectCountry(1, "Germany"));
        cardCanada.setOnClickListener(v -> selectCountry(2, "Canada"));
        cardAustralia.setOnClickListener(v -> selectCountry(3, "Australia"));

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            Intent intent = new Intent(OnboardingStep1Activity.this, OnboardingStep2Activity.class);
            intent.putExtra("country", selectedCountry);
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

    private void selectCountry(int index, String countryName) {
        selectedCountry = countryName;
        LinearLayout[] cards = {cardFrance, cardGermany, cardCanada, cardAustralia};
        ImageView[] checks = {checkFrance, checkGermany, checkCanada, checkAustralia};

        for (int i = 0; i < cards.length; i++) {
            if (i == index) {
                cards[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_country_selected));
                checks[i].setImageResource(R.drawable.ic_check_circle);
            } else {
                cards[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_country_unselected));
                checks[i].setImageResource(R.drawable.ic_radio_unchecked);
            }
        }
    }
}
