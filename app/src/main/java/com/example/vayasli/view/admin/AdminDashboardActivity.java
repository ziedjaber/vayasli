package com.example.vayasli.view.admin;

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
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.User;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.AdminNavHelper;
import com.example.vayasli.util.VayasliDialogHelper;

import java.util.List;

/**
 * Tableau de bord Administrateur :
 * Gestion CRUD complète des comptes utilisateurs dans SQLite (création, recherche,
 * filtrage, modification, bannissement/réactivation et suppression).
 */
public class AdminDashboardActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private User adminActuel;
    private LinearLayout conteneurUtilisateurs;
    private EditText champRecherche;
    private TextView txtKpiTotal, txtKpiCandidats, txtKpiAdmins, txtKpiBannis, txtEnteteListe;
    private TextView pastilleTous, pastilleCandidat, pastilleAdmin, pastilleBanni;
    private String filtreActif = "ALL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);

        adminActuel = gestionAuth.exigerAdmin(this);
        if (adminActuel == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_dashboard);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        TextView txtBienvenue = findViewById(R.id.tv_admin_welcome);
        txtBienvenue.setText(adminActuel.nomComplet);

        txtKpiTotal = findViewById(R.id.tv_kpi_total_users);
        txtKpiCandidats = findViewById(R.id.tv_kpi_candidats);
        txtKpiAdmins = findViewById(R.id.tv_kpi_admins);
        txtKpiBannis = findViewById(R.id.tv_kpi_banned);
        txtEnteteListe = findViewById(R.id.tv_users_list_header);
        conteneurUtilisateurs = findViewById(R.id.container_admin_users);
        champRecherche = findViewById(R.id.et_admin_search_user);

        pastilleTous = findViewById(R.id.chip_filter_all);
        pastilleCandidat = findViewById(R.id.chip_filter_candidat);
        pastilleAdmin = findViewById(R.id.chip_filter_admin);
        pastilleBanni = findViewById(R.id.chip_filter_banned);

        findViewById(R.id.btn_admin_profile).setOnClickListener(v ->
                startActivity(new Intent(this, AdminProfileActivity.class)));

        findViewById(R.id.btn_admin_logout).setOnClickListener(v -> gestionAuth.deconnecter(this));

        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_VUE_GLOBALE);

        findViewById(R.id.btn_admin_create_user).setOnClickListener(v -> afficherDialogUtilisateur(null));

        pastilleTous.setOnClickListener(v -> appliquerFiltre("ALL", 0));
        pastilleCandidat.setOnClickListener(v -> appliquerFiltre("CANDIDAT", 1));
        pastilleAdmin.setOnClickListener(v -> appliquerFiltre("ADMIN", 2));
        pastilleBanni.setOnClickListener(v -> appliquerFiltre("BANNED", 3));

        champRecherche.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                rafraichirListeUtilisateurs();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        rafraichirListeUtilisateurs();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth != null) {
            adminActuel = gestionAuth.exigerAdmin(this);
            if (adminActuel != null) {
                rafraichirListeUtilisateurs();
            }
        }
    }

    private void appliquerFiltre(String mode, int indexSelectionne) {
        filtreActif = mode;
        TextView[] pastilles = {pastilleTous, pastilleCandidat, pastilleAdmin, pastilleBanni};
        for (int i = 0; i < pastilles.length; i++) {
            if (i == indexSelectionne) {
                pastilles[i].setBackgroundResource(R.drawable.bg_pill_active);
                pastilles[i].setTextColor(Color.WHITE);
            } else {
                pastilles[i].setBackgroundResource(R.drawable.bg_auth_card);
                pastilles[i].setTextColor(i == 3 ? Color.parseColor("#DC2626") : Color.parseColor("#334155"));
            }
        }
        rafraichirListeUtilisateurs();
    }

    private void rafraichirListeUtilisateurs() {
        // Indicateurs globaux sur toute la table SQLite users
        List<User> tousUtilisateurs = gestionAuth.adminRechercherUtilisateurs("", "ALL");
        int candidats = 0, admins = 0, bannis = 0;
        for (User u : tousUtilisateurs) {
            if (u.role == User.Role.ADMIN) admins++;
            else candidats++;
            if (u.estBanni) bannis++;
        }
        txtKpiTotal.setText(String.valueOf(tousUtilisateurs.size()));
        txtKpiCandidats.setText(String.valueOf(candidats));
        txtKpiAdmins.setText(String.valueOf(admins));
        txtKpiBannis.setText(String.valueOf(bannis));

        String recherche = champRecherche.getText().toString();
        List<User> filtres = gestionAuth.adminRechercherUtilisateurs(recherche, filtreActif);
        txtEnteteListe.setText("Comptes (" + filtres.size() + ")");

        conteneurUtilisateurs.removeAllViews();
        if (filtres.isEmpty()) {
            TextView vide = new TextView(this);
            vide.setText("Aucun compte trouvé pour ce filtre.");
            vide.setTextColor(Color.parseColor("#6E7571"));
            vide.setTextSize(14f);
            vide.setPadding(16, 32, 16, 32);
            vide.setGravity(Gravity.CENTER);
            conteneurUtilisateurs.addView(vide);
            return;
        }

        for (User utilisateur : filtres) {
            conteneurUtilisateurs.addView(construireCarteUtilisateur(utilisateur));
        }
    }

    private LinearLayout construireCarteUtilisateur(User utilisateur) {
        boolean estMoiMeme = adminActuel != null && adminActuel.id.equals(utilisateur.id);

        LinearLayout carte = new LinearLayout(this);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setBackgroundResource(utilisateur.estBanni ? R.drawable.bg_error_banner : R.drawable.bg_auth_card);
        int marge = dp(16);
        carte.setPadding(marge, marge, marge, marge);
        LinearLayout.LayoutParams paramsCarte = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsCarte.bottomMargin = dp(12);
        carte.setLayoutParams(paramsCarte);

        // Ligne 1 : Nom + badges rôle / banni
        LinearLayout ligneHaut = new LinearLayout(this);
        ligneHaut.setOrientation(LinearLayout.HORIZONTAL);
        ligneHaut.setGravity(Gravity.CENTER_VERTICAL);

        TextView txtNom = new TextView(this);
        txtNom.setText(utilisateur.nomComplet + (estMoiMeme ? " (Vous)" : ""));
        txtNom.setTextColor(Color.parseColor("#1D211F"));
        txtNom.setTextSize(16f);
        txtNom.setTypeface(null, Typeface.BOLD);
        txtNom.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ligneHaut.addView(txtNom);

        TextView txtRole = new TextView(this);
        txtRole.setText(utilisateur.role.name());
        txtRole.setTextSize(10f);
        txtRole.setTypeface(null, Typeface.BOLD);
        txtRole.setPadding(dp(10), dp(4), dp(10), dp(4));
        if (utilisateur.role == User.Role.ADMIN) {
            txtRole.setBackgroundResource(R.drawable.bg_pill_badge);
            txtRole.setTextColor(Color.parseColor("#1D4ED8"));
        } else {
            txtRole.setBackgroundResource(R.drawable.bg_pill_inactive);
            txtRole.setTextColor(Color.parseColor("#334155"));
        }
        ligneHaut.addView(txtRole);

        if (utilisateur.estBanni) {
            TextView txtBadgeBanni = new TextView(this);
            txtBadgeBanni.setText("BANNI");
            txtBadgeBanni.setTextSize(10f);
            txtBadgeBanni.setTypeface(null, Typeface.BOLD);
            txtBadgeBanni.setTextColor(Color.WHITE);
            txtBadgeBanni.setBackgroundResource(R.drawable.bg_pill_active);
            txtBadgeBanni.getBackground().setTint(Color.parseColor("#DC2626"));
            txtBadgeBanni.setPadding(dp(10), dp(4), dp(10), dp(4));
            LinearLayout.LayoutParams lpBan = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpBan.leftMargin = dp(6);
            txtBadgeBanni.setLayoutParams(lpBan);
            ligneHaut.addView(txtBadgeBanni);
        }
        carte.addView(ligneHaut);

        // Ligne 2 : E-mail et statut
        TextView txtMeta = new TextView(this);
        String statutInfo = utilisateur.role == User.Role.ADMIN
                ? "Accès Administration complet"
                : (utilisateur.onboardingTermine ? "Onboarding terminé" : "Onboarding en attente")
                + (utilisateur.estPremium ? " • Premium ★" : "");
        txtMeta.setText(utilisateur.email + "\n" + statutInfo);
        txtMeta.setTextColor(Color.parseColor("#6E7571"));
        txtMeta.setTextSize(12.5f);
        txtMeta.setPadding(0, dp(6), 0, dp(12));
        carte.addView(txtMeta);

        // Ligne 3 : Boutons Modifier / Bannir / Supprimer
        LinearLayout ligneActions = new LinearLayout(this);
        ligneActions.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnModifier = creerBoutonAction("Modifier", "#1D4ED8", R.drawable.bg_input_box);
        btnModifier.setOnClickListener(v -> afficherDialogUtilisateur(utilisateur));
        ligneActions.addView(btnModifier);

        if (!estMoiMeme) {
            TextView btnBannir = creerBoutonAction(
                    utilisateur.estBanni ? "Débannir" : "Bannir",
                    utilisateur.estBanni ? "#1F6047" : "#D97706",
                    utilisateur.estBanni ? R.drawable.bg_badge_green_soft : R.drawable.bg_icon_amber);
            ((LinearLayout.LayoutParams) btnBannir.getLayoutParams()).leftMargin = dp(8);
            btnBannir.setOnClickListener(v -> confirmerBannissement(utilisateur));
            ligneActions.addView(btnBannir);

            TextView btnSupprimer = creerBoutonAction("Supprimer", "#DC2626", R.drawable.bg_error_banner);
            ((LinearLayout.LayoutParams) btnSupprimer.getLayoutParams()).leftMargin = dp(8);
            btnSupprimer.setOnClickListener(v -> confirmerSuppressionUtilisateur(utilisateur));
            ligneActions.addView(btnSupprimer);
        }

        carte.addView(ligneActions);
        return carte;
    }

    private TextView creerBoutonAction(String texte, String couleurHex, int fondRes) {
        TextView tv = new TextView(this);
        tv.setText(texte);
        tv.setTextColor(Color.parseColor(couleurHex));
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(fondRes);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
        return tv;
    }

    /** Boîte de dialogue de création ou modification d'un utilisateur dans SQLite. */
    private void afficherDialogUtilisateur(User existant) {
        boolean estEdition = existant != null;

        LinearLayout formulaire = new LinearLayout(this);
        formulaire.setOrientation(LinearLayout.VERTICAL);
        int marge = dp(20);
        formulaire.setPadding(marge, dp(12), marge, dp(4));

        EditText champNom = new EditText(this);
        champNom.setHint("Nom complet");
        champNom.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        if (estEdition) champNom.setText(existant.nomComplet);
        formulaire.addView(champNom);

        EditText champEmail = new EditText(this);
        champEmail.setHint("Adresse e-mail");
        champEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if (estEdition) champEmail.setText(existant.email);
        formulaire.addView(champEmail);

        EditText champMdp = new EditText(this);
        champMdp.setHint(estEdition ? "Nouveau mot de passe (laisser vide pour garder)" : "Mot de passe (min. 6 caractères)");
        champMdp.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        formulaire.addView(champMdp);

        TextView lblRole = new TextView(this);
        lblRole.setText("Rôle du compte :");
        lblRole.setTextColor(Color.parseColor("#1D211F"));
        lblRole.setTypeface(null, Typeface.BOLD);
        lblRole.setPadding(0, dp(12), 0, dp(4));
        formulaire.addView(lblRole);

        RadioGroup groupeRole = new RadioGroup(this);
        groupeRole.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbCandidat = new RadioButton(this);
        rbCandidat.setText("CANDIDAT");
        rbCandidat.setId(1001);
        RadioButton rbAdmin = new RadioButton(this);
        rbAdmin.setText("ADMIN");
        rbAdmin.setId(1002);
        groupeRole.addView(rbCandidat);
        groupeRole.addView(rbAdmin);
        groupeRole.check(estEdition && existant.role == User.Role.ADMIN ? 1002 : 1001);
        formulaire.addView(groupeRole);

        CheckBox caseOnboarding = new CheckBox(this);
        caseOnboarding.setText("Onboarding complété");
        caseOnboarding.setChecked(estEdition && existant.onboardingTermine);
        formulaire.addView(caseOnboarding);

        CheckBox casePremium = new CheckBox(this);
        casePremium.setText("Statut Membre Premium");
        casePremium.setChecked(estEdition && existant.estPremium);
        formulaire.addView(casePremium);

        AlertDialog dialogue = new AlertDialog.Builder(this)
                .setTitle(estEdition ? "Modifier le compte" : "Créer un compte (SQLite)")
                .setView(formulaire)
                .setPositiveButton(estEdition ? "Enregistrer" : "Créer", null)
                .setNegativeButton("Annuler", null)
                .create();

        dialogue.setOnShowListener(d -> dialogue.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            User.Role roleChoisi = groupeRole.getCheckedRadioButtonId() == 1002
                    ? User.Role.ADMIN
                    : User.Role.CANDIDAT;

            String erreur;
            if (estEdition) {
                erreur = gestionAuth.adminModifierUtilisateur(
                        existant.id,
                        champNom.getText().toString(),
                        champEmail.getText().toString(),
                        champMdp.getText().toString(),
                        roleChoisi,
                        caseOnboarding.isChecked(),
                        casePremium.isChecked()
                );
            } else {
                erreur = gestionAuth.adminCreerUtilisateur(
                        champNom.getText().toString(),
                        champEmail.getText().toString(),
                        champMdp.getText().toString(),
                        roleChoisi,
                        caseOnboarding.isChecked(),
                        casePremium.isChecked()
                );
            }

            if (erreur != null) {
                Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                return;
            }

            Toast.makeText(this, estEdition ? "Compte mis à jour !" : "Nouveau compte créé !", Toast.LENGTH_SHORT).show();
            dialogue.dismiss();
            rafraichirListeUtilisateurs();
        }));

        dialogue.show();
    }

    private void confirmerBannissement(User cible) {
        boolean vaBannir = !cible.estBanni;
        VayasliDialogHelper.afficherConfirmation(
                this,
                vaBannir ? "MODÉRATION • ADMIN" : "RÉACTIVATION • ADMIN",
                vaBannir ? "Bannir ce compte ?" : "Réactiver ce compte ?",
                vaBannir
                        ? "L'utilisateur " + cible.nomComplet + " (" + cible.email + ") ne pourra plus se connecter à l'application."
                        : "L'utilisateur " + cible.nomComplet + " pourra de nouveau se connecter.",
                vaBannir ? "Bannir" : "Débannir",
                "Annuler",
                vaBannir,
                () -> {
                    String erreur = gestionAuth.adminChangerBannissement(cible.id, vaBannir);
                    if (erreur != null) {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, vaBannir ? "Compte banni." : "Compte réactivé.", Toast.LENGTH_SHORT).show();
                        rafraichirListeUtilisateurs();
                    }
                });
    }

    private void confirmerSuppressionUtilisateur(User cible) {
        VayasliDialogHelper.afficherConfirmation(
                this,
                "ACTION IRRÉVERSIBLE",
                "Supprimer définitivement ?",
                "Voulez-vous supprimer le compte de " + cible.nomComplet + " (" + cible.email + ") de la base SQLite ? Cette action est irréversible.",
                "Supprimer",
                "Annuler",
                true,
                () -> {
                    String erreur = gestionAuth.adminSupprimerUtilisateur(cible.id);
                    if (erreur != null) {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Compte supprimé de SQLite.", Toast.LENGTH_SHORT).show();
                        rafraichirListeUtilisateurs();
                    }
                });
    }

    private int dp(int valeur) {
        return Math.round(valeur * getResources().getDisplayMetrics().density);
    }
}
