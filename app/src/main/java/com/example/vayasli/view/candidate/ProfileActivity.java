package com.example.vayasli.view.candidate;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.User;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.CandidateNavHelper;
import com.example.vayasli.util.ProfileAvatarHelper;
import com.example.vayasli.util.VayasliDialogHelper;
import com.example.vayasli.view.admin.AdminProfileActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

/**
 * Profil du candidat : photo de profil, informations du compte,
 * modification du projet de mobilité, accès Premium et déconnexion.
 */
public class ProfileActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private User utilisateurActuel;

    private ImageView imgAvatar;
    private TextView txtNom;
    private TextView txtEmail;
    private TextView txtStatut;
    private TextView txtBadgeRole;
    private TextView txtResumeMobilite;

    private final ActivityResultLauncher<String> selecteurAvatarLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || utilisateurActuel == null) return;
                String cheminLocal = copierImageDansStockagePrive(uri);
                if (cheminLocal == null) {
                    Toast.makeText(this, "Impossible de charger la photo sélectionnée.", Toast.LENGTH_SHORT).show();
                    return;
                }
                gestionAuth.mettreAJourAvatar(cheminLocal);
                utilisateurActuel = gestionAuth.getUtilisateurConnecte();
                ProfileAvatarHelper.chargerAvatar(imgAvatar, utilisateurActuel);
                Toast.makeText(this, "Photo de profil mise à jour !", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        gestionAuth = AuthManager.getInstance(this);
        utilisateurActuel = gestionAuth.exigerConnexion(this);
        if (utilisateurActuel == null) return;
        if (utilisateurActuel != null && utilisateurActuel.role == User.Role.ADMIN) {
            startActivity(new Intent(this, AdminProfileActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profile_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        imgAvatar = findViewById(R.id.iv_profile_avatar);
        txtNom = findViewById(R.id.tv_profile_name);
        txtEmail = findViewById(R.id.tv_profile_email);
        txtStatut = findViewById(R.id.tv_profile_status);
        txtBadgeRole = findViewById(R.id.tv_profile_role_badge);
        txtResumeMobilite = findViewById(R.id.tv_mobility_summary);

        findViewById(R.id.btn_change_avatar).setOnClickListener(v -> selecteurAvatarLauncher.launch("image/*"));
        findViewById(R.id.tv_change_avatar_label).setOnClickListener(v -> selecteurAvatarLauncher.launch("image/*"));
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        findViewById(R.id.row_edit_profile).setOnClickListener(v -> afficherDialogModifierProfil());
        findViewById(R.id.row_edit_mobility_profile).setOnClickListener(v -> afficherDialogModifierProjet());
        findViewById(R.id.row_my_documents).setOnClickListener(
                v -> startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.row_go_premium).setOnClickListener(
                v -> startActivity(new Intent(this, PremiumActivity.class)));

        findViewById(R.id.btn_logout).setOnClickListener(v -> VayasliDialogHelper.afficherConfirmation(
                this,
                "SESSION",
                "Se déconnecter ?",
                "Vous serez redirigé vers l'écran de connexion.",
                "Se déconnecter",
                "Rester connecté",
                true,
                () -> gestionAuth.deconnecter(this)
        ));

        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_PROFIL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth.estConnecte()) {
            utilisateurActuel = gestionAuth.getUtilisateurConnecte();
            rafraichirDonneesProfil();
        }
    }

    private void rafraichirDonneesProfil() {
        if (utilisateurActuel == null) return;
        ProfileAvatarHelper.chargerAvatar(imgAvatar, utilisateurActuel);
        txtNom.setText(utilisateurActuel.nomComplet);
        txtBadgeRole.setText("RÔLE : " + utilisateurActuel.role.name());

        if (utilisateurActuel.role == User.Role.ADMIN) {
            txtEmail.setText(utilisateurActuel.email + "  •  Administration");
            txtStatut.setText("Statut : Administrateur Vayasli");
            return;
        }

        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
        if (profil != null) {
            txtEmail.setText(profil.nationalite + "  →  " + profil.villeCible + ", " + profil.paysDestination);
            int score = profil.scoreVisa;
            String statutVisa = profil.statutVisa != null ? profil.statutVisa.libelleFrancais() : "Sans visa";
            txtStatut.setText(utilisateurActuel.estPremium()
                    ? "Vayasli+ Actif  •  Score Visa : " + score + "%"
                    : "Visa : " + statutVisa + "  •  Score : " + score + "%");
            if (txtResumeMobilite != null) {
                txtResumeMobilite.setText("Projet : " + profil.villeCible + " • " + profil.niveauEtudes
                        + " • " + profil.symboleDevise + profil.budgetMensuel + "/mois");
            }
        } else {
            txtEmail.setText(utilisateurActuel.email + "  •  Onboarding requis");
            txtStatut.setText("Statut : En préparation");
        }
    }

    private void afficherDialogModifierProjet() {
        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
        float d = getResources().getDisplayMetrics().density;
        LinearLayout conteneur = new LinearLayout(this);
        conteneur.setOrientation(LinearLayout.VERTICAL);
        conteneur.setPadding((int) (20 * d), (int) (12 * d), (int) (20 * d), (int) (8 * d));

        String[] paysDisponibles = {"France", "Allemagne", "Canada", "Australie"};
        String[] niveauxDisponibles = {"Licence", "Master", "Doctorat", "Cours de langue", "Jeune actif / Emploi"};
        String[] libellesVisa = {"Sans visa", "En cours", "Accordé"};

        // Pays de destination
        conteneur.addView(creerLibelleChamp("Pays de destination", d));
        Spinner spPays = new Spinner(this);
        spPays.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, paysDisponibles));
        String paysInitial = profil != null ? profil.paysDestination : "France";
        for (int i = 0; i < paysDisponibles.length; i++) {
            if (paysDisponibles[i].equals(paysInitial)) spPays.setSelection(i);
        }
        conteneur.addView(spPays);

        // Ville cible dynamique selon le pays sélectionné
        conteneur.addView(creerLibelleChamp("Ville cible", d));
        Spinner spVille = new Spinner(this);
        String[] villesInitiales = gestionAuth.mobilite().getVillesPourPays(paysInitial);
        spVille.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, villesInitiales));
        String villeInitiale = profil != null ? profil.villeCible : villesInitiales[0];
        for (int i = 0; i < villesInitiales.length; i++) {
            if (villesInitiales[i].equals(villeInitiale)) spVille.setSelection(i);
        }
        conteneur.addView(spVille);

        spPays.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean premier = true;

            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (premier) {
                    premier = false;
                    return;
                }
                String[] nouvellesVilles = gestionAuth.mobilite().getVillesPourPays(paysDisponibles[position]);
                spVille.setAdapter(new ArrayAdapter<>(ProfileActivity.this,
                        android.R.layout.simple_spinner_dropdown_item, nouvellesVilles));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        // Niveau d'études
        conteneur.addView(creerLibelleChamp("Niveau d'études", d));
        Spinner spNiveau = new Spinner(this);
        spNiveau.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, niveauxDisponibles));
        if (profil != null) {
            for (int i = 0; i < niveauxDisponibles.length; i++) {
                if (niveauxDisponibles[i].equalsIgnoreCase(profil.niveauEtudes)) spNiveau.setSelection(i);
            }
        }
        conteneur.addView(spNiveau);

        // Budget mensuel
        conteneur.addView(creerLibelleChamp("Budget mensuel", d));
        EditText champBudget = new EditText(this);
        champBudget.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        champBudget.setText(String.valueOf(profil != null ? profil.budgetMensuel : 950));
        conteneur.addView(champBudget);

        // Date d'arrivée
        conteneur.addView(creerLibelleChamp("Date d'arrivée souhaitée", d));
        EditText champArrivee = new EditText(this);
        champArrivee.setText((profil != null && profil.dateArrivee != null) ? profil.dateArrivee : "1 septembre 2026");
        conteneur.addView(champArrivee);

        // Nationalité
        conteneur.addView(creerLibelleChamp("Nationalité", d));
        String[] nationalites = gestionAuth.mobilite().getToutesLesNationalites();
        Spinner spNationalite = new Spinner(this);
        spNationalite.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nationalites));
        if (profil != null) {
            for (int i = 0; i < nationalites.length; i++) {
                if (nationalites[i].equalsIgnoreCase(profil.nationalite)) spNationalite.setSelection(i);
            }
        }
        conteneur.addView(spNationalite);

        // Statut visa
        conteneur.addView(creerLibelleChamp("Statut du visa", d));
        Spinner spVisa = new Spinner(this);
        spVisa.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, libellesVisa));
        if (profil != null && profil.statutVisa != null) {
            spVisa.setSelection(profil.statutVisa.ordinal());
        }
        conteneur.addView(spVisa);

        android.widget.ScrollView defilement = new android.widget.ScrollView(this);
        defilement.addView(conteneur);

        new AlertDialog.Builder(this)
                .setTitle("Modifier mon projet de mobilité")
                .setView(defilement)
                .setPositiveButton("Enregistrer", (dialog, which) -> {
                    int budget = 950;
                    try {
                        budget = Integer.parseInt(champBudget.getText().toString().trim());
                    } catch (NumberFormatException ignored) {
                    }
                    String erreur = gestionAuth.mobilite().mettreAJourProfilMobilite(
                            spPays.getSelectedItem().toString(),
                            spNiveau.getSelectedItem().toString(),
                            spVille.getSelectedItem().toString(),
                            budget,
                            champArrivee.getText().toString().trim(),
                            spNationalite.getSelectedItem().toString(),
                            MobilityProfile.StatutVisa.values()[spVisa.getSelectedItemPosition()]
                    );
                    if (erreur == null) {
                        Toast.makeText(this, "Projet de mobilité mis à jour !", Toast.LENGTH_SHORT).show();
                        rafraichirDonneesProfil();
                    } else {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private TextView creerLibelleChamp(String texte, float d) {
        TextView label = new TextView(this);
        label.setText(texte);
        label.setTextSize(12f);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        label.setPadding(0, (int) (10 * d), 0, (int) (4 * d));
        return label;
    }

    private void afficherDialogModifierProfil() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout conteneur = new LinearLayout(this);
        conteneur.setOrientation(LinearLayout.VERTICAL);
        conteneur.setPadding((int) (20 * d), (int) (16 * d), (int) (20 * d), (int) (8 * d));

        EditText champNom = new EditText(this);
        champNom.setHint("Nom complet");
        if (utilisateurActuel != null) champNom.setText(utilisateurActuel.nomComplet);
        conteneur.addView(champNom);

        EditText champEmail = new EditText(this);
        champEmail.setHint("Adresse e-mail");
        champEmail.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if (utilisateurActuel != null) champEmail.setText(utilisateurActuel.email);
        conteneur.addView(champEmail);

        EditText champMdp = new EditText(this);
        champMdp.setHint("Nouveau mot de passe (optionnel)");
        champMdp.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        conteneur.addView(champMdp);

        new AlertDialog.Builder(this)
                .setTitle("Modifier mon compte")
                .setView(conteneur)
                .setPositiveButton("Enregistrer", (dialog, which) -> {
                    String erreur = gestionAuth.modifierMonProfil(
                            champNom.getText().toString().trim(),
                            champEmail.getText().toString().trim(),
                            champMdp.getText().toString()
                    );
                    if (erreur == null) {
                        utilisateurActuel = gestionAuth.getUtilisateurConnecte();
                        Toast.makeText(this, "Profil mis à jour.", Toast.LENGTH_SHORT).show();
                        rafraichirDonneesProfil();
                    } else {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private String copierImageDansStockagePrive(Uri uri) {
        try {
            File dossierAvatars = new File(getFilesDir(), "avatars");
            if (!dossierAvatars.exists()) dossierAvatars.mkdirs();
            File destination = new File(dossierAvatars, "avatar_" + utilisateurActuel.id + ".jpg");
            try (InputStream entree = getContentResolver().openInputStream(uri);
                 FileOutputStream sortie = new FileOutputStream(destination)) {
                if (entree == null) return null;
                byte[] tampon = new byte[4096];
                int lus;
                while ((lus = entree.read(tampon)) != -1) {
                    sortie.write(tampon, 0, lus);
                }
            }
            return destination.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }
}
