package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;
import java.util.Locale;

public class JobsActivity extends AppCompatActivity {

    private AuthManager authManager;
    private TextView filterMax20h, filterTutorat, filterService, filterVente, filterTech, filterMyApps, tvJobsCount;
    private EditText etSearch;
    private LinearLayout containerJobs;

    private String activeCategory = "ALL";
    private boolean myApplicationsOnly = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireCandidate(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_jobs);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.jobs_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvJobsCount = findViewById(R.id.tv_jobs_count);
        etSearch = findViewById(R.id.et_search_jobs);
        containerJobs = findViewById(R.id.container_job_offers);

        filterMax20h = findViewById(R.id.filter_max_20h);
        filterTutorat = findViewById(R.id.filter_tutorat);
        filterService = findViewById(R.id.filter_service);
        filterVente = findViewById(R.id.filter_vente);
        filterTech = findViewById(R.id.filter_tech);
        filterMyApps = findViewById(R.id.filter_my_apps);

        filterMax20h.setOnClickListener(v -> selectFilter(0, "ALL", false));
        filterTutorat.setOnClickListener(v -> selectFilter(1, "TUTORAT", false));
        filterService.setOnClickListener(v -> selectFilter(2, "SERVICE", false));
        filterVente.setOnClickListener(v -> selectFilter(3, "VENTE", false));
        filterTech.setOnClickListener(v -> selectFilter(4, "TECH", false));
        filterMyApps.setOnClickListener(v -> selectFilter(5, "ALL", true));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshJobs();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        ImageView btnAv = findViewById(R.id.btn_avatar);
        ProfileAvatarHelper.loadAvatar(btnAv, authManager.getCurrentUser());
        btnAv.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        // Barre de navigation unifiée Candidat
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_JOBS);

        refreshJobs();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (authManager != null && containerJobs != null) {
            refreshJobs();
        }
    }

    private void selectFilter(int selectedIdx, String category, boolean myApps) {
        activeCategory = category;
        myApplicationsOnly = myApps;
        TextView[] filters = {filterMax20h, filterTutorat, filterService, filterVente, filterTech, filterMyApps};
        int white = ContextCompat.getColor(this, R.color.white);
        int slate = ContextCompat.getColor(this, R.color.text_slate_700);
        int primary = ContextCompat.getColor(this, R.color.primary);

        for (int i = 0; i < filters.length; i++) {
            if (i == selectedIdx) {
                filters[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_pill_active));
                filters[i].setTextColor(white);
            } else {
                filters[i].setBackground(ContextCompat.getDrawable(this, R.drawable.bg_card_white));
                filters[i].setTextColor(i == 5 ? primary : slate);
            }
        }
        refreshJobs();
    }

    private void refreshJobs() {
        String query = etSearch.getText().toString();
        List<JobOffer> offers = authManager.jobs().queryOffers(query, activeCategory, myApplicationsOnly);
        tvJobsCount.setText(myApplicationsOnly
                ? offers.size() + " candidature(s) suivie(s)"
                : offers.size() + " jobs compatibles visa trouvés");
        containerJobs.removeAllViews();

        if (offers.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(myApplicationsOnly
                    ? "Vous n'avez pas encore postulé à une offre."
                    : "Aucune offre d'emploi trouvée pour ce filtre.");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(48), dp(16), dp(48));
            containerJobs.addView(empty);
            return;
        }

        for (JobOffer offer : offers) {
            containerJobs.addView(buildJobCard(offer));
        }
    }

    private LinearLayout buildJobCard(JobOffer job) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_white);
        card.setElevation(dp(1));
        card.setClickable(true);
        card.setFocusable(true);
        int p18 = dp(18);
        card.setPadding(p18, p18, p18, p18);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(16);
        card.setLayoutParams(cardLp);

        // Header Row: Company Logo + Title/Company + Bookmark
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout logoBox = new FrameLayout(this);
        logoBox.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        logoBox.setBackgroundResource(R.drawable.bg_card_dark);
        logoBox.setClipToOutline(true);

        ImageView logoImg = new ImageView(this);
        logoImg.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        logoImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int fallbackPhoto = JobRepository.resolveJobDrawable(job);
        ImageLoader.loadInto(logoImg, job.companyLogoUrl, fallbackPhoto);
        logoBox.addView(logoImg);
        top.addView(logoBox);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(dp(12));
        titleCol.setLayoutParams(tlp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(job.title);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        titleCol.addView(tvTitle);

        TextView tvComp = new TextView(this);
        tvComp.setText(job.companyName + " • " + job.contractType);
        tvComp.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        tvComp.setTextSize(13f);
        titleCol.addView(tvComp);
        top.addView(titleCol);

        boolean fav = authManager.jobs().isFavorited(job.id);
        ImageView ivBookmark = new ImageView(this);
        ivBookmark.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        ivBookmark.setImageResource(R.drawable.ic_bookmark_border);
        ivBookmark.setColorFilter(fav ? ContextCompat.getColor(this, R.color.primary) : Color.parseColor("#94A3B8"));
        ivBookmark.setOnClickListener(v -> {
            boolean nowFav = authManager.jobs().toggleFavorite(job.id);
            ivBookmark.setColorFilter(nowFav ? ContextCompat.getColor(this, R.color.primary) : Color.parseColor("#94A3B8"));
            Toast.makeText(this, nowFav ? "Offre ajoutée aux favoris" : "Retirée des favoris", Toast.LENGTH_SHORT).show();
        });
        top.addView(ivBookmark);
        card.addView(top);

        // Badges Row
        LinearLayout badges = new LinearLayout(this);
        badges.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(14);
        badges.setLayoutParams(blp);

        TextView bVisa = new TextView(this);
        bVisa.setText("✓ Visa-compatible");
        bVisa.setTextColor(Color.parseColor("#059669"));
        bVisa.setBackgroundResource(R.drawable.bg_badge_green_soft);
        bVisa.setTextSize(11f);
        bVisa.setTypeface(null, Typeface.BOLD);
        bVisa.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams bvlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bvlp.setMarginEnd(dp(8));
        bVisa.setLayoutParams(bvlp);
        badges.addView(bVisa);

        TextView bHours = new TextView(this);
        bHours.setText(job.weeklyHours);
        bHours.setTextColor(ContextCompat.getColor(this, R.color.text_slate_700));
        bHours.setBackgroundResource(R.drawable.bg_pill_inactive);
        bHours.setTextSize(11f);
        bHours.setTypeface(null, Typeface.BOLD);
        bHours.setPadding(dp(10), dp(4), dp(10), dp(4));
        badges.addView(bHours);
        card.addView(badges);

        // Salary & Location Row
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(14);
        info.setLayoutParams(ilp);

        LinearLayout salCol = new LinearLayout(this);
        salCol.setOrientation(LinearLayout.VERTICAL);
        salCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView lblSal = new TextView(this);
        lblSal.setText("SALAIRE");
        lblSal.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        lblSal.setTextSize(10f);
        lblSal.setTypeface(null, Typeface.BOLD);
        salCol.addView(lblSal);

        TextView valSal = new TextView(this);
        valSal.setText(String.format(Locale.FRANCE, "%.2f%s/h", job.hourlyRate, job.currencySymbol.trim()));
        valSal.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        valSal.setTextSize(16f);
        valSal.setTypeface(null, Typeface.BOLD);
        salCol.addView(valSal);
        info.addView(salCol);

        LinearLayout locCol = new LinearLayout(this);
        locCol.setOrientation(LinearLayout.VERTICAL);
        locCol.setGravity(Gravity.END);

        TextView lblLoc = new TextView(this);
        lblLoc.setText("LIEU");
        lblLoc.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        lblLoc.setTextSize(10f);
        lblLoc.setTypeface(null, Typeface.BOLD);
        locCol.addView(lblLoc);

        TextView valLoc = new TextView(this);
        valLoc.setText(job.location);
        valLoc.setTextColor(ContextCompat.getColor(this, R.color.primary));
        valLoc.setTextSize(13f);
        valLoc.setTypeface(null, Typeface.BOLD);
        valLoc.setGravity(Gravity.CENTER_VERTICAL);
        valLoc.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_location, 0, 0, 0);
        valLoc.setCompoundDrawablePadding(dp(4));
        valLoc.setOnClickListener(v ->
                MapsHelper.openInGoogleMaps(this, job.latitude, job.longitude, job.companyName + " - " + job.location));
        locCol.addView(valLoc);
        info.addView(locCol);
        card.addView(info);

        // 1-Click Apply Button gated behind 100% Visa Readiness
        MobilityProfile profile = authManager.mobility().getCurrentMobilityProfile();
        int readiness = profile != null ? profile.visaReadinessScore : 0;
        String appStatus = authManager.jobs().getApplicationStatus(job.id);
        TextView btnApply = new TextView(this);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        alp.topMargin = dp(14);
        btnApply.setLayoutParams(alp);
        btnApply.setGravity(Gravity.CENTER);
        btnApply.setTextSize(14f);
        btnApply.setTypeface(null, Typeface.BOLD);

        if (appStatus != null) {
            btnApply.setText("Candidature envoyée (" + appStatus + ")");
            btnApply.setBackgroundResource(R.drawable.bg_badge_green_soft);
            btnApply.setTextColor(Color.parseColor("#059669"));
            btnApply.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check_circle, 0, 0, 0);
            btnApply.setCompoundDrawablePadding(dp(6));
            btnApply.setPadding(dp(14), 0, dp(14), 0);
        } else if (readiness < 100) {
            btnApply.setText("Dossier 100% requis (" + readiness + "%)");
            btnApply.setBackgroundResource(R.drawable.bg_pill_inactive);
            btnApply.setTextColor(Color.parseColor("#64748B"));
            btnApply.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_lock, 0, 0, 0);
            btnApply.setCompoundDrawablePadding(dp(6));
            btnApply.setPadding(dp(14), 0, dp(14), 0);
            btnApply.setOnClickListener(v ->
                    new androidx.appcompat.app.AlertDialog.Builder(this)
                            .setTitle("Dossier Visa 100% requis")
                            .setMessage("Vous ne pouvez postuler qu'une fois votre dossier visa prêt à 100%.\n\nProgression actuelle : " + readiness + "%.")
                            .setPositiveButton("Compléter mon dossier", (d, w) ->
                                    startActivity(new Intent(this, DashboardActivity.class)))
                            .setNegativeButton("Fermer", null)
                            .show());
        } else {
            btnApply.setText("Postuler maintenant");
            btnApply.setBackgroundResource(R.drawable.bg_button_primary);
            btnApply.setTextColor(Color.WHITE);
            btnApply.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_bolt, 0, 0, 0);
            btnApply.setCompoundDrawablePadding(dp(6));
            btnApply.setPadding(dp(14), 0, dp(14), 0);
            btnApply.setOnClickListener(v -> {
                AuthResult res = authManager.jobs().apply(job.id);
                if (res.success) {
                    Toast.makeText(this, "✓ Candidature envoyée à " + job.companyName + " !", Toast.LENGTH_SHORT).show();
                    refreshJobs();
                } else {
                    Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                }
            });
        }
        card.addView(btnApply);

        card.setOnClickListener(v -> {
            Intent intent = new Intent(this, JobDetailActivity.class);
            intent.putExtra("jobId", job.id);
            startActivity(intent);
        });

        return card;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
