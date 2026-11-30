package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

/**
 * Admin Dashboard:
 * Full SQLite CRUD on User accounts (Create, Read/Search/Filter, Update Role/Info/Password, Delete)
 * + Ban / Unban management. Strictly protected by requireAdmin().
 */
public class AdminDashboardActivity extends AppCompatActivity {

    private AuthManager authManager;
    private User currentAdmin;
    private LinearLayout containerUsers;
    private EditText etSearch;
    private TextView tvKpiTotal, tvKpiCandidats, tvKpiAdmins, tvKpiBanned, tvListHeader;
    private TextView chipAll, chipCandidat, chipAdmin, chipBanned;
    private String activeFilter = "ALL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);

        currentAdmin = authManager.requireAdmin(this);
        if (currentAdmin == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_dashboard);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        TextView tvWelcome = findViewById(R.id.tv_admin_welcome);
        tvWelcome.setText("Admin • " + currentAdmin.fullName);

        tvKpiTotal = findViewById(R.id.tv_kpi_total_users);
        tvKpiCandidats = findViewById(R.id.tv_kpi_candidats);
        tvKpiAdmins = findViewById(R.id.tv_kpi_admins);
        tvKpiBanned = findViewById(R.id.tv_kpi_banned);
        tvListHeader = findViewById(R.id.tv_users_list_header);
        containerUsers = findViewById(R.id.container_admin_users);
        etSearch = findViewById(R.id.et_admin_search_user);

        chipAll = findViewById(R.id.chip_filter_all);
        chipCandidat = findViewById(R.id.chip_filter_candidat);
        chipAdmin = findViewById(R.id.chip_filter_admin);
        chipBanned = findViewById(R.id.chip_filter_banned);

        findViewById(R.id.btn_admin_profile).setOnClickListener(v ->
                startActivity(new Intent(this, AdminProfileActivity.class)));

        findViewById(R.id.btn_admin_logout).setOnClickListener(v -> authManager.logout(this));

        findViewById(R.id.btn_admin_verify_documents).setOnClickListener(v ->
                startActivity(new Intent(this, AdminDocumentsActivity.class)));

        findViewById(R.id.btn_admin_manage_housing).setOnClickListener(v ->
                startActivity(new Intent(this, AdminHousingActivity.class)));

        findViewById(R.id.btn_admin_manage_jobs).setOnClickListener(v ->
                startActivity(new Intent(this, AdminJobsActivity.class)));

        AdminNavHelper.setup(this, AdminNavHelper.TAB_OVERVIEW);

        findViewById(R.id.btn_admin_create_user).setOnClickListener(v -> showCreateOrEditUserDialog(null));

        chipAll.setOnClickListener(v -> setFilter("ALL", 0));
        chipCandidat.setOnClickListener(v -> setFilter("CANDIDAT", 1));
        chipAdmin.setOnClickListener(v -> setFilter("ADMIN", 2));
        chipBanned.setOnClickListener(v -> setFilter("BANNED", 3));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshUsersList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        refreshUsersList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (authManager != null) {
            currentAdmin = authManager.requireAdmin(this);
            if (currentAdmin != null) {
                refreshUsersList();
            }
        }
    }

    private void setFilter(String mode, int selectedIdx) {
        activeFilter = mode;
        TextView[] chips = {chipAll, chipCandidat, chipAdmin, chipBanned};
        for (int i = 0; i < chips.length; i++) {
            if (i == selectedIdx) {
                chips[i].setBackgroundResource(R.drawable.bg_pill_active);
                chips[i].setTextColor(Color.WHITE);
            } else {
                chips[i].setBackgroundResource(R.drawable.bg_auth_card);
                chips[i].setTextColor(i == 3 ? Color.parseColor("#DC2626") : Color.parseColor("#334155"));
            }
        }
        refreshUsersList();
    }

    private void refreshUsersList() {
        // 1. Update global KPIs from full SQLite table
        List<User> allUsers = authManager.getAllUsers();
        int candidats = 0, admins = 0, banned = 0;
        for (User u : allUsers) {
            if (u.role == User.Role.ADMIN) admins++;
            else candidats++;
            if (u.isBanned) banned++;
        }
        tvKpiTotal.setText(String.valueOf(allUsers.size()));
        tvKpiCandidats.setText(String.valueOf(candidats));
        tvKpiAdmins.setText(String.valueOf(admins));
        tvKpiBanned.setText(String.valueOf(banned));

        int[] stats = authManager.getAdminOverviewStats();
        TextView tvVerifyLabel = findViewById(R.id.tv_admin_verify_docs_label);
        if (tvVerifyLabel != null) {
            tvVerifyLabel.setText("Vérification des Documents Visa (" + stats[1] + " en attente)");
        }
        TextView tvJobsLabel = findViewById(R.id.tv_admin_manage_jobs_label);
        if (tvJobsLabel != null) {
            tvJobsLabel.setText("Gestion Offres de Travail (" + stats[3] + " offres • " + stats[4] + " candidatures)");
        }

        // 2. Query filtered SQLite rows
        String query = etSearch.getText().toString();
        List<User> filtered = authManager.adminQueryUsers(query, activeFilter);
        tvListHeader.setText("UTILISATEURS AFFICHÉS (" + filtered.size() + ")");

        containerUsers.removeAllViews();

        if (filtered.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Aucun compte trouvé pour ce filtre.");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(14f);
            empty.setPadding(16, 32, 16, 32);
            empty.setGravity(Gravity.CENTER);
            containerUsers.addView(empty);
            return;
        }

        for (User user : filtered) {
            containerUsers.addView(buildUserCard(user));
        }
    }

    private LinearLayout buildUserCard(User user) {
        boolean isSelf = currentAdmin != null && currentAdmin.id.equals(user.id);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(user.isBanned ? R.drawable.bg_error_banner : R.drawable.bg_auth_card);
        int pad = dp(16);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(12);
        card.setLayoutParams(cardLp);

        // Row 1: Name + Badges
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvName = new TextView(this);
        tvName.setText(user.fullName + (isSelf ? " (Vous)" : ""));
        tvName.setTextColor(Color.parseColor("#0F172A"));
        tvName.setTextSize(16f);
        tvName.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tvName.setLayoutParams(nameLp);
        topRow.addView(tvName);

        // Role Badge
        TextView tvRole = new TextView(this);
        tvRole.setText(user.role.name());
        tvRole.setTextSize(10f);
        tvRole.setTypeface(null, Typeface.BOLD);
        tvRole.setPadding(dp(10), dp(4), dp(10), dp(4));
        if (user.role == User.Role.ADMIN) {
            tvRole.setBackgroundResource(R.drawable.bg_pill_badge);
            tvRole.setTextColor(Color.parseColor("#1D4ED8"));
        } else {
            tvRole.setBackgroundResource(R.drawable.bg_pill_inactive);
            tvRole.setTextColor(Color.parseColor("#334155"));
        }
        topRow.addView(tvRole);

        // Banned Badge if applicable
        if (user.isBanned) {
            TextView tvBanBadge = new TextView(this);
            tvBanBadge.setText("BANNI");
            tvBanBadge.setTextSize(10f);
            tvBanBadge.setTypeface(null, Typeface.BOLD);
            tvBanBadge.setTextColor(Color.WHITE);
            tvBanBadge.setBackgroundResource(R.drawable.bg_pill_active);
            tvBanBadge.getBackground().setTint(Color.parseColor("#DC2626"));
            tvBanBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
            LinearLayout.LayoutParams banBadgeLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            banBadgeLp.leftMargin = dp(6);
            tvBanBadge.setLayoutParams(banBadgeLp);
            topRow.addView(tvBanBadge);
        }

        card.addView(topRow);

        // Row 2: Email + Metadata
        TextView tvMeta = new TextView(this);
        String statusInfo = user.role == User.Role.ADMIN
                ? "Accès Administration complet"
                : (user.onboardingCompleted ? "Onboarding terminé" : "Onboarding en attente")
                  + (user.isPremium ? " • Premium ★" : "");
        tvMeta.setText(user.email + "\n" + statusInfo);
        tvMeta.setTextColor(Color.parseColor("#64748B"));
        tvMeta.setTextSize(12.5f);
        tvMeta.setPadding(0, dp(6), 0, dp(12));
        card.addView(tvMeta);

        // Row 3: CRUD + Ban Action Buttons (Modifier | Bannir/Débannir | Supprimer)
        LinearLayout actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);

        // 1. Edit Button (UPDATE)
        TextView btnEdit = createActionButton("Modifier", "#1D4ED8", R.drawable.bg_input_box);
        btnEdit.setOnClickListener(v -> showCreateOrEditUserDialog(user));
        actionsRow.addView(btnEdit);

        if (!isSelf) {
            // 2. Ban / Unban Button (SQLITE BAN)
            TextView btnBan = createActionButton(
                    user.isBanned ? "Débannir" : "Bannir",
                    user.isBanned ? "#059669" : "#D97706",
                    user.isBanned ? R.drawable.bg_badge_green_soft : R.drawable.bg_icon_amber);
            LinearLayout.LayoutParams banLp = (LinearLayout.LayoutParams) btnBan.getLayoutParams();
            banLp.leftMargin = dp(8);
            btnBan.setOnClickListener(v -> confirmToggleBan(user));
            actionsRow.addView(btnBan);

            // 3. Delete Button (DELETE)
            TextView btnDelete = createActionButton("Supprimer", "#DC2626", R.drawable.bg_error_banner);
            LinearLayout.LayoutParams delLp = (LinearLayout.LayoutParams) btnDelete.getLayoutParams();
            delLp.leftMargin = dp(8);
            btnDelete.setOnClickListener(v -> confirmDeleteUser(user));
            actionsRow.addView(btnDelete);
        }

        card.addView(actionsRow);
        return card;
    }

    private TextView createActionButton(String text, String hexColor, int bgRes) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(hexColor));
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(bgRes);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, dp(38), 1f);
        tv.setLayoutParams(lp);
        return tv;
    }

    /**
     * Dialog for Admin CREATE (existing == null) and Admin UPDATE (existing != null) in SQLite.
     */
    private void showCreateOrEditUserDialog(User existing) {
        boolean isEdit = existing != null;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        form.setPadding(pad, dp(12), pad, dp(4));

        EditText etName = new EditText(this);
        etName.setHint("Nom complete");
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (isEdit) etName.setText(existing.fullName);
        form.addView(etName);

        EditText etEmail = new EditText(this);
        etEmail.setHint("Adresse e-mail");
        etEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if (isEdit) etEmail.setText(existing.email);
        form.addView(etEmail);

        EditText etPassword = new EditText(this);
        etPassword.setHint(isEdit ? "Nouveau mot de passe (laisser vide pour garder)" : "Mot de passe (min. 6 caractères)");
        etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(etPassword);

        TextView tvRoleLabel = new TextView(this);
        tvRoleLabel.setText("Rôle du compte :");
        tvRoleLabel.setTextColor(Color.parseColor("#0F172A"));
        tvRoleLabel.setTypeface(null, Typeface.BOLD);
        tvRoleLabel.setPadding(0, dp(12), 0, dp(4));
        form.addView(tvRoleLabel);

        RadioGroup rgRole = new RadioGroup(this);
        rgRole.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbCandidat = new RadioButton(this);
        rbCandidat.setText("CANDIDAT");
        rbCandidat.setId(1001);
        RadioButton rbAdmin = new RadioButton(this);
        rbAdmin.setText("ADMIN");
        rbAdmin.setId(1002);
        rgRole.addView(rbCandidat);
        rgRole.addView(rbAdmin);
        rgRole.check(isEdit && existing.role == User.Role.ADMIN ? 1002 : 1001);
        form.addView(rgRole);

        CheckBox cbOnboarding = new CheckBox(this);
        cbOnboarding.setText("Onboarding complété");
        cbOnboarding.setChecked(isEdit && existing.onboardingCompleted);
        form.addView(cbOnboarding);

        CheckBox cbPremium = new CheckBox(this);
        cbPremium.setText("Statut Membre Premium");
        cbPremium.setChecked(isEdit && existing.isPremium);
        form.addView(cbPremium);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEdit ? "Modifier le compte" : "Créer un compte (SQLite)")
                .setView(form)
                .setPositiveButton(isEdit ? "Enregistrer" : "Créer", null)
                .setNegativeButton("Annuler", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            User.Role chosenRole = rgRole.getCheckedRadioButtonId() == 1002
                    ? User.Role.ADMIN
                    : User.Role.CANDIDAT;

            AuthResult res;
            if (isEdit) {
                res = authManager.adminUpdateUser(
                        existing.id,
                        etName.getText().toString(),
                        etEmail.getText().toString(),
                        etPassword.getText().toString(),
                        chosenRole,
                        cbOnboarding.isChecked(),
                        cbPremium.isChecked()
                );
            } else {
                res = authManager.adminCreateUser(
                        etName.getText().toString(),
                        etEmail.getText().toString(),
                        etPassword.getText().toString(),
                        chosenRole,
                        cbOnboarding.isChecked(),
                        cbPremium.isChecked()
                );
            }

            if (!res.success) {
                Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                return;
            }

            Toast.makeText(this, isEdit ? "Compte mis à jour !" : "Nouveau compte créé !", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            refreshUsersList();
        }));

        dialog.show();
    }

    private void confirmToggleBan(User target) {
        boolean willBan = !target.isBanned;
        new AlertDialog.Builder(this)
                .setTitle(willBan ? "Bannir ce compte ?" : "Réactiver ce compte ?")
                .setMessage(willBan
                        ? "L'utilisateur " + target.fullName + " (" + target.email + ") ne pourra plus se connecter à l'application."
                        : "L'utilisateur " + target.fullName + " pourra de nouveau se connecter.")
                .setPositiveButton(willBan ? "Bannir" : "Débannir", (d, w) -> {
                    AuthResult res = authManager.adminSetUserBanned(target.id, willBan);
                    if (!res.success) {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, willBan ? "Compte banni." : "Compte réactivé.", Toast.LENGTH_SHORT).show();
                        refreshUsersList();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void confirmDeleteUser(User target) {
        new AlertDialog.Builder(this)
                .setTitle("Supprimer définitivement ?")
                .setMessage("Voulez-vous supprimer le compte de " + target.fullName + " (" + target.email + ") de la base SQLite ? Cette action est irréversible.")
                .setPositiveButton("Supprimer", (d, w) -> {
                    AuthResult res = authManager.adminDeleteUser(target.id);
                    if (!res.success) {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Compte supprimé de SQLite.", Toast.LENGTH_SHORT).show();
                        refreshUsersList();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
