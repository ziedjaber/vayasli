package com.example.vayasli;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.DateFormatSymbols;
import java.util.Locale;

public class OnboardingStep3Activity extends AppCompatActivity {

    private TextView tvBudgetValue, tvArrivalDate;
    private int selectedYear = 2026, selectedMonth = 8, selectedDay = 1;
    private int selectedBudgetAmount = 1200;
    private String selectedCountry = "France";
    private String selectedEducation = "Master's Degree";
    private String selectedCity = "Paris";
    private String currencySymbol = "€";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AuthManager.getInstance(this).requireAuthenticated(this) == null) {
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding_step3);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.step3_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String c = getIntent().getStringExtra("country");
        String e = getIntent().getStringExtra("education");
        String ct = getIntent().getStringExtra("city");
        if (c != null && !c.isEmpty()) selectedCountry = c;
        if (e != null && !e.isEmpty()) selectedEducation = e;
        if (ct != null && !ct.isEmpty()) selectedCity = ct;
        currencySymbol = MobilityRepository.getCurrencyForCountry(selectedCountry);

        tvBudgetValue = findViewById(R.id.tv_budget_value);
        tvArrivalDate = findViewById(R.id.tv_arrival_date);
        TextView tvBudgetMin = findViewById(R.id.tv_budget_min);
        TextView tvBudgetMax = findViewById(R.id.tv_budget_max);
        SeekBar seekBudget = findViewById(R.id.seek_budget);

        tvBudgetMin.setText(currencySymbol + "500");
        tvBudgetMax.setText(currencySymbol + "3,000+");
        tvBudgetValue.setText(formatBudget(selectedBudgetAmount, false));
        tvArrivalDate.setText("September 1, 2026");

        seekBudget.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                selectedBudgetAmount = 500 + (progress * 100);
                tvBudgetValue.setText(formatBudget(selectedBudgetAmount, progress == 25));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        findViewById(R.id.box_arrival_date).setOnClickListener(v -> {
            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (view, year, month, dayOfMonth) -> {
                        selectedYear = year;
                        selectedMonth = month;
                        selectedDay = dayOfMonth;
                        String monthName = new DateFormatSymbols(Locale.ENGLISH).getMonths()[month];
                        tvArrivalDate.setText(monthName + " " + dayOfMonth + ", " + year);
                    },
                    selectedYear, selectedMonth, selectedDay
            );
            dialog.show();
        });

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Aide — Étape 3 sur 4")
                        .setMessage("Définissez votre budget mensuel estimé (" + currencySymbol.trim() + ") pour le logement et la vie quotidienne, ainsi que votre date d'arrivée prévue à " + selectedCity + ".")
                        .setPositiveButton("Compris", null)
                        .show());

        findViewById(R.id.btn_continue).setOnClickListener(v -> {
            Intent intent = new Intent(OnboardingStep3Activity.this, OnboardingStep4Activity.class);
            intent.putExtra("country", selectedCountry);
            intent.putExtra("education", selectedEducation);
            intent.putExtra("city", selectedCity);
            intent.putExtra("budgetAmount", selectedBudgetAmount);
            intent.putExtra("arrivalDate", tvArrivalDate.getText().toString());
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

    private String formatBudget(int amount, boolean plus) {
        return String.format(Locale.US, "%s%,d%s", currencySymbol, amount, plus ? "+" : "");
    }
}
