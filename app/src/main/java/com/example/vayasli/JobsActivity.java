package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class JobsActivity extends AppCompatActivity {

    private TextView filterMax20h, filterTutorat, filterService, filterVente;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_jobs);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.jobs_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        filterMax20h = findViewById(R.id.filter_max_20h);
        filterTutorat = findViewById(R.id.filter_tutorat);
        filterService = findViewById(R.id.filter_service);
        filterVente = findViewById(R.id.filter_vente);

        filterMax20h.setOnClickListener(v -> selectFilter(0));
        filterTutorat.setOnClickListener(v -> selectFilter(1));
        filterService.setOnClickListener(v -> selectFilter(2));
        filterVente.setOnClickListener(v -> selectFilter(3));

        findViewById(R.id.btn_avatar).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.card_job_1).setOnClickListener(v -> openJobDetail("Professeur de Français", "Acadomia", "€22.50", "12h-18h", "Paris 75008"));
        findViewById(R.id.btn_apply_job_1).setOnClickListener(v -> openJobDetail("Professeur de Français", "Acadomia", "€22.50", "12h-18h", "Paris 75008"));

        findViewById(R.id.card_job_2).setOnClickListener(v -> openJobDetail("Hôte de Caisse", "Monoprix", "€13.80", "Sam-Dim • 14h", "Boulogne-Billancourt"));
        findViewById(R.id.btn_apply_job_2).setOnClickListener(v -> openJobDetail("Hôte de Caisse", "Monoprix", "€13.80", "Sam-Dim • 14h", "Boulogne-Billancourt"));

        // Bottom Nav
        findViewById(R.id.nav_home).setOnClickListener(v ->
                startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_add).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_docs).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void openJobDetail(String title, String company, String salary, String hours, String location) {
        Intent intent = new Intent(this, JobDetailActivity.class);
        intent.putExtra("title", title);
        intent.putExtra("company", company);
        intent.putExtra("salary", salary);
        intent.putExtra("hours", hours);
        intent.putExtra("location", location);
        startActivity(intent);
    }

    private void selectFilter(int selected) {
        TextView[] filters = {filterMax20h, filterTutorat, filterService, filterVente};
        int white = ContextCompat.getColor(this, R.color.white);
        int slate = ContextCompat.getColor(this, R.color.text_slate_700);

        for (int i = 0; i < filters.length; i++) {
            if (i == selected) {
                filters[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_pill_active));
                filters[i].setTextColor(white);
            } else {
                filters[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_card_white));
                filters[i].setTextColor(slate);
            }
        }
    }
}
