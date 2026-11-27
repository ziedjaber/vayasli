package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class JobDetailActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_job_detail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.job_detail_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String title = getIntent().getStringExtra("title");
        String company = getIntent().getStringExtra("company");
        String salary = getIntent().getStringExtra("salary");
        String hours = getIntent().getStringExtra("hours");
        String location = getIntent().getStringExtra("location");

        if (title != null) ((TextView) findViewById(R.id.tv_job_title)).setText(title);
        if (company != null) ((TextView) findViewById(R.id.tv_job_company)).setText(company);
        if (salary != null) ((TextView) findViewById(R.id.tv_job_salary)).setText(salary);
        if (hours != null) ((TextView) findViewById(R.id.tv_job_hours)).setText(hours);
        if (location != null) ((TextView) findViewById(R.id.tv_job_location)).setText(location);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_notifications).setOnClickListener(v ->
                startActivity(new Intent(this, MessagesActivity.class)));
        findViewById(R.id.btn_avatar).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.btn_view_maps).setOnClickListener(v ->
                Toast.makeText(this, "Ouverture de la localisation Paris 75008...", Toast.LENGTH_SHORT).show());

        findViewById(R.id.btn_bookmark).setOnClickListener(v ->
                Toast.makeText(this, "Offre sauvegardée dans vos favoris !", Toast.LENGTH_SHORT).show());

        findViewById(R.id.btn_postuler).setOnClickListener(v ->
                Toast.makeText(this, "Candidature envoyée avec succès !", Toast.LENGTH_LONG).show());

        findViewById(R.id.nav_explore).setOnClickListener(v ->
                startActivity(new Intent(this, DashboardActivity.class)));
        findViewById(R.id.nav_applications).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_documents).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }
}
