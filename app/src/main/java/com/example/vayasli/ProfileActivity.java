package com.example.vayasli;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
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
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class ProfileActivity extends AppCompatActivity {

    private ImageView ivAvatar;
    private TextView tvName, tvEmail, tvStatus, tvRoleBadge, tvMobilitySummary;
    private AuthManager authManager;
    private User currentUser;

    private final ActivityResultLauncher<String[]> avatarPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && currentUser != null) {
                    String savedPath = saveAvatarFromUri(uri, currentUser.id);
                    if (savedPath != null && authManager.updateOwnAvatar(savedPath)) {
                        currentUser = authManager.getCurrentUser();
                        ProfileAvatarHelper.loadAvatar(ivAvatar, currentUser);
                        Toast.makeText(this, "Photo de profil mise à jour !", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Impossible de modifier l'image de profil.", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        currentUser = authManager.requireAuthenticated(this);
        if (currentUser == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profile_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        ivAvatar = findViewById(R.id.iv_profile_avatar);
        tvName = findViewById(R.id.tv_profile_name);
        tvEmail = findViewById(R.id.tv_profile_email);
        tvStatus = findViewById(R.id.tv_profile_status);
        tvRoleBadge = findViewById(R.id.tv_profile_role_badge);
        tvMobilitySummary = findViewById(R.id.tv_mobility_summary);

        View.OnClickListener pickAvatar = v ->
                avatarPickerLauncher.launch(new String[]{"image/jpeg", "image/png", "image/webp", "image/*"});
        findViewById(R.id.btn_change_avatar).setOnClickListener(pickAvatar);
        findViewById(R.id.tv_change_avatar_label).setOnClickListener(pickAvatar);

        bindUserHeader();

        // Role-specific visibility
        View rowAdminPanel = findViewById(R.id.row_open_admin_panel);
        View rowEditMobility = findViewById(R.id.row_edit_mobility_profile);
        View dividerEditMobility = findViewById(R.id.divider_edit_mobility);
        View btnDeleteOwn = findViewById(R.id.btn_delete_own_account);

        if (currentUser.role == User.Role.ADMIN) {
            rowAdminPanel.setVisibility(View.VISIBLE);
            rowAdminPanel.setOnClickListener(v ->
                    startActivity(new Intent(this, AdminDashboardActivity.class)));
            rowEditMobility.setVisibility(View.GONE);
            dividerEditMobility.setVisibility(View.GONE);
            btnDeleteOwn.setVisibility(View.GONE);
        } else {
            rowAdminPanel.setVisibility(View.GONE);
            rowEditMobility.setVisibility(View.VISIBLE);
            dividerEditMobility.setVisibility(View.VISIBLE);
            rowEditMobility.setOnClickListener(v -> showEditMobilityProfileDialog());
            btnDeleteOwn.setVisibility(View.VISIBLE);
            btnDeleteOwn.setOnClickListener(v -> confirmSelfDelete());
        }

        findViewById(R.id.row_edit_profile).setOnClickListener(v -> showEditOwnProfileDialog());

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.row_my_favorites).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.row_my_documents).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.row_help_center).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Centre d'aide Vayasli")
                        .setMessage("Besoin d'accompagnement pour votre visa, logement Visa-Ready ou job étudiant ?\n\nSupport : support@vayasli.com\nDisponible 7j/7.")
                        .setPositiveButton("Fermer", null)
                        .show());
        findViewById(R.id.row_privacy).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Confidentialité & Données")
                        .setMessage("Vos données personnelles et votre projet de mobilité sont stockés localement dans SQLite et protégés par hachage SHA-256. Vous pouvez modifier ou supprimer votre compte à tout moment.")
                        .setPositiveButton("Compris", null)
                        .show());
        findViewById(R.id.row_go_premium).setOnClickListener(v ->
                startActivity(new Intent(this, PremiumActivity.class)));

        findViewById(R.id.btn_logout).setOnClickListener(v -> authManager.logout(this));

        // Barres de navigation unifiées (chacune s'affiche uniquement pour son rôle)
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_PROFILE);
        AdminNavHelper.setup(this, AdminNavHelper.TAB_OVERVIEW);
    }

    @Override
    protected void onResume() {
        super.onResume();
        User fresh = authManager.getCurrentUser();
        if (fresh != null) {
            currentUser = fresh;
            bindUserHeader();
        }
    }

    private void bindUserHeader() {
        ProfileAvatarHelper.loadAvatar(ivAvatar, currentUser);
        tvName.setText(currentUser.fullName);
        tvRoleBadge.setText("RÔLE : " + currentUser.role.name());

        if (currentUser.role == User.Role.ADMIN) {
            tvEmail.setText(currentUser.email + "  •  Administration");
            tvStatus.setText("Statut : Administrateur Vayasli");
            return;
        }

        MobilityProfile profile = authManager.mobility().getCurrentMobilityProfile();
        if (profile != null) {
            tvEmail.setText(profile.nationality + "  →  " + profile.targetCity + " (" + profile.destinationCountry + ")");
            boolean ready = profile.visaStatus == MobilityProfile.VisaStatus.GRANTED || profile.visaReadinessScore >= 60;
            String baseStatus = ready ? "Statut : Prêt pour le visa" : "Statut : En préparation";
            tvStatus.setText(currentUser.isPremium
                    ? baseStatus + " • Premium ★ (" + profile.visaReadinessScore + "%)"
                    : baseStatus + " (" + profile.visaReadinessScore + "%)");
            if (tvMobilitySummary != null) {
                tvMobilitySummary.setText("Projet : " + profile.targetCity + " • " + profile.currencySymbol + profile.monthlyBudget + "/mois");
            }
        } else {
            tvEmail.setText(currentUser.email + "  •  Onboarding requis");
            tvStatus.setText("Statut : En préparation");
        }
    }

    private void showEditMobilityProfileDialog() {
        MobilityProfile existing = authManager.mobility().getCurrentMobilityProfile();
        String initCountry = existing != null ? existing.destinationCountry : "France";
        String initEdu = existing != null ? existing.educationLevel : "Master's Degree";
        String initCity = existing != null ? existing.targetCity : "Paris";
        int initBudget = existing != null ? existing.monthlyBudget : 1200;
        String initDate = existing != null ? existing.arrivalDate : "September 1, 2026";
        String initNat = existing != null ? existing.nationality : "Maroc";
        MobilityProfile.VisaStatus initVisa = existing != null ? existing.visaStatus : MobilityProfile.VisaStatus.NO_VISA;

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, pad / 2);
        scroll.addView(form);

        String[] countries = {"France", "Germany", "Canada", "Australia"};
        String[] educations = {"Bachelor's Degree", "Master's Degree", "PhD / Doctorate", "Language Course", "Young Professional / Work"};
        String[] visaLabels = {"NO_VISA", "APPLIED", "GRANTED"};

        Spinner spCountry = new Spinner(this);
        spCountry.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, countries));
        for (int i = 0; i < countries.length; i++) {
            if (countries[i].equalsIgnoreCase(initCountry)) spCountry.setSelection(i);
        }
        form.addView(makeLabel("Pays de destination"));
        form.addView(spCountry);

        Spinner spCity = new Spinner(this);
        form.addView(makeLabel("Ville cible"));
        form.addView(spCity);

        Runnable refreshCities = () -> {
            String c = countries[spCountry.getSelectedItemPosition()];
            String[] cities = MobilityRepository.getCitiesForCountry(c);
            spCity.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, cities));
            for (int i = 0; i < cities.length; i++) {
                if (cities[i].equalsIgnoreCase(initCity)) spCity.setSelection(i);
            }
        };
        refreshCities.run();
        spCountry.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                String c = countries[pos];
                String[] cities = MobilityRepository.getCitiesForCountry(c);
                spCity.setAdapter(new ArrayAdapter<>(ProfileActivity.this, android.R.layout.simple_spinner_dropdown_item, cities));
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        Spinner spEdu = new Spinner(this);
        spEdu.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, educations));
        for (int i = 0; i < educations.length; i++) {
            if (educations[i].equalsIgnoreCase(initEdu)) spEdu.setSelection(i);
        }
        form.addView(makeLabel("Niveau d'études"));
        form.addView(spEdu);

        EditText etBudget = new EditText(this);
        etBudget.setInputType(InputType.TYPE_CLASS_NUMBER);
        etBudget.setText(String.valueOf(initBudget));
        form.addView(makeLabel("Budget mensuel"));
        form.addView(etBudget);

        EditText etArrival = new EditText(this);
        etArrival.setText(initDate);
        form.addView(makeLabel("Date d'arrivée"));
        form.addView(etArrival);

        String[] nationalities = MobilityRepository.getAllNationalities();
        Spinner spNat = new Spinner(this);
        spNat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nationalities));
        for (int i = 0; i < nationalities.length; i++) {
            if (nationalities[i].equalsIgnoreCase(initNat)) {
                spNat.setSelection(i);
                break;
            }
        }
        form.addView(makeLabel("Nationalité"));
        form.addView(spNat);

        Spinner spVisa = new Spinner(this);
        spVisa.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, visaLabels));
        spVisa.setSelection(initVisa.ordinal());
        form.addView(makeLabel("Statut Visa"));
        form.addView(spVisa);

        new AlertDialog.Builder(this)
                .setTitle("Modifier mon projet de mobilité")
                .setView(scroll)
                .setPositiveButton("Enregistrer", (d, w) -> {
                    int budget = initBudget;
                    try {
                        budget = Integer.parseInt(etBudget.getText().toString().trim());
                    } catch (Exception ignored) {
                    }
                    String selectedCountry = countries[spCountry.getSelectedItemPosition()];
                    String selectedCity = spCity.getSelectedItem() != null ? spCity.getSelectedItem().toString() : "Paris";
                    String selectedEdu = educations[spEdu.getSelectedItemPosition()];
                    String selectedNat = nationalities[spNat.getSelectedItemPosition()];
                    MobilityProfile.VisaStatus vs = MobilityProfile.VisaStatus.valueOf(visaLabels[spVisa.getSelectedItemPosition()]);

                    AuthResult res = authManager.mobility().updateCurrentMobilityProfile(
                            selectedCountry, selectedEdu, selectedCity, budget,
                            etArrival.getText().toString().trim(),
                            selectedNat,
                            vs
                    );
                    if (res.success) {
                        bindUserHeader();
                        Toast.makeText(this, "Projet de mobilité mis à jour !", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private TextView makeLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        int top = Math.round(10 * getResources().getDisplayMetrics().density);
        tv.setPadding(0, top, 0, 2);
        return tv;
    }

    private void showEditOwnProfileDialog() {
        currentUser = authManager.getCurrentUser();
        if (currentUser == null) return;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, 0);

        EditText etName = new EditText(this);
        etName.setHint("Nom complet");
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        etName.setText(currentUser.fullName);
        form.addView(etName);

        EditText etEmail = new EditText(this);
        etEmail.setHint("Adresse e-mail");
        etEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etEmail.setText(currentUser.email);
        form.addView(etEmail);

        EditText etNewPassword = new EditText(this);
        etNewPassword.setHint("Nouveau mot de passe (optionnel)");
        etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(etNewPassword);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Modifier mon compte")
                .setView(form)
                .setPositiveButton("Enregistrer", null)
                .setNegativeButton("Annuler", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            AuthResult res = authManager.updateOwnProfile(
                    etName.getText().toString(),
                    etEmail.getText().toString(),
                    etNewPassword.getText().toString()
            );
            if (!res.success) {
                Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                return;
            }
            currentUser = res.user;
            bindUserHeader();
            Toast.makeText(this, "Profil mis à jour dans SQLite !", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }));

        dialog.show();
    }

    private void confirmSelfDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Supprimer mon compte ?")
                .setMessage("Votre compte candidat (" + currentUser.email + ") et votre profil de mobilité seront définitivement supprimés de SQLite. Continuer ?")
                .setPositiveButton("Supprimer", (d, w) -> {
                    AuthResult res = authManager.deleteOwnAccount();
                    if (!res.success) {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                        return;
                    }
                    Toast.makeText(this, "Votre compte a été supprimé.", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private String saveAvatarFromUri(Uri uri, String userId) {
        try {
            File dir = new File(getFilesDir(), "avatars");
            if (!dir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }
            File dest = new File(dir, "avatar_" + userId + "_" + System.currentTimeMillis() + ".jpg");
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
}
