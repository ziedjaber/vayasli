package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;
import java.util.Locale;

public class JobDetailActivity extends AppCompatActivity {

    private AuthManager authManager;
    private JobOffer job;
    private TextView btnPostuler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireCandidate(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_job_detail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.job_detail_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        String jobId = getIntent().getStringExtra("jobId");
        job = authManager.jobs().getById(jobId);
        if (job == null) {
            List<JobOffer> all = authManager.jobs().queryOffers("", "ALL", false);
            if (!all.isEmpty()) job = all.get(0);
        }

        btnPostuler = findViewById(R.id.btn_postuler);

        if (job != null) {
            ImageView ivHero = findViewById(R.id.iv_job_detail_hero);
            if (ivHero != null) {
                ImageLoader.loadInto(ivHero, job.companyLogoUrl, JobRepository.resolveJobDrawable(job));
            }
            ((TextView) findViewById(R.id.tv_job_title)).setText(job.title);
            ((TextView) findViewById(R.id.tv_job_company)).setText(job.companyName);
            ((TextView) findViewById(R.id.tv_job_contract)).setText(job.contractType.toUpperCase(Locale.ROOT));
            ((TextView) findViewById(R.id.tv_job_salary)).setText(String.format(Locale.US, "%s%.2f", job.currencySymbol.trim(), job.hourlyRate));
            ((TextView) findViewById(R.id.tv_job_hours)).setText(job.weeklyHours);
            ((TextView) findViewById(R.id.tv_job_location)).setText(job.location);
            ((TextView) findViewById(R.id.tv_job_map_location)).setText(job.location + ", " + job.country);
            ((TextView) findViewById(R.id.tv_job_description)).setText(job.description);
            ((TextView) findViewById(R.id.tv_job_visa_note)).setText(job.visaLegalNote);
            refreshApplyButton();
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ImageView btnAv = findViewById(R.id.btn_avatar);
        ProfileAvatarHelper.loadAvatar(btnAv, authManager.getCurrentUser());
        btnAv.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.btn_view_maps).setOnClickListener(v -> {
            if (job != null) {
                MapsHelper.openInGoogleMaps(this, job.latitude, job.longitude, job.companyName + " - " + job.location);
            } else {
                MapsHelper.openInGoogleMaps(this, 48.8744, 2.3106, "Paris 75008");
            }
        });

        findViewById(R.id.btn_bookmark).setOnClickListener(v -> {
            if (job != null) {
                boolean fav = authManager.jobs().toggleFavorite(job.id);
                Toast.makeText(this, fav ? "Offre sauvegardée dans vos favoris !" : "Retirée des favoris", Toast.LENGTH_SHORT).show();
            }
        });

        btnPostuler.setOnClickListener(v -> {
            if (job == null) return;
            MobilityProfile profile = authManager.mobility().getCurrentMobilityProfile();
            int readiness = profile != null ? profile.visaReadinessScore : 0;
            if (readiness < 100) {
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Dossier Visa 100% requis")
                        .setMessage("Pour postuler à cette offre, votre dossier visa doit être complété et validé à 100%.\n\nProgression actuelle : " + readiness + "%.\n\nComplétez vos pièces justificatives dans votre tableau de bord.")
                        .setPositiveButton("Compléter mon dossier", (d, w) ->
                                startActivity(new Intent(this, DashboardActivity.class)))
                        .setNegativeButton("Fermer", null)
                        .show();
                return;
            }
            if (authManager.jobs().getApplicationStatus(job.id) != null) {
                Toast.makeText(this, "Vous avez déjà postulé à cette offre.", Toast.LENGTH_SHORT).show();
                return;
            }
            AuthResult res = authManager.jobs().apply(job.id);
            if (res.success) {
                Toast.makeText(this, "✓ Candidature envoyée avec succès !", Toast.LENGTH_LONG).show();
                refreshApplyButton();
            } else {
                Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
            }
        });

        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_JOBS);
    }

    private void refreshApplyButton() {
        if (job == null) return;
        MobilityProfile profile = authManager.mobility().getCurrentMobilityProfile();
        int readiness = profile != null ? profile.visaReadinessScore : 0;
        String status = authManager.jobs().getApplicationStatus(job.id);
        if (status != null) {
            btnPostuler.setText("DÉJÀ POSTULÉ (" + status + ")");
            btnPostuler.setBackgroundResource(R.drawable.bg_badge_green_soft);
            btnPostuler.setTextColor(Color.parseColor("#059669"));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check_circle, 0, 0, 0);
        } else if (readiness < 100) {
            btnPostuler.setText("DOSSIER 100% REQUIS (" + readiness + "%)");
            btnPostuler.setBackgroundResource(R.drawable.bg_pill_inactive);
            btnPostuler.setTextColor(Color.parseColor("#64748B"));
            btnPostuler.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_lock, 0, 0, 0);
        } else {
            btnPostuler.setText("POSTULER");
            btnPostuler.setBackgroundResource(R.drawable.bg_button_primary);
            btnPostuler.setTextColor(Color.WHITE);
        }
    }
}
