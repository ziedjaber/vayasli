package com.example.vayasli.view.admin;

import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.User;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.AdminNavHelper;
import com.example.vayasli.util.ProfileAvatarHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Interface dédiée exclusivement à la gestion du compte Administrateur
 * (sans options candidat : ni Mes Documents, ni Premium, ni Projet de mobilité).
 */
public class AdminProfileActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private User adminActuel;
    private ImageView imgAvatar;
    private TextView txtNom, txtEmail;

    private final ActivityResultLauncher<String[]> selecteurAvatarLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && adminActuel != null) {
                    String chemin = enregistrerAvatar(uri, adminActuel.id);
                    if (chemin != null && gestionAuth.mettreAJourAvatar(chemin)) {
                        adminActuel = gestionAuth.getUtilisateurConnecte();
                        ProfileAvatarHelper.chargerAvatar(imgAvatar, adminActuel);
                        Toast.makeText(this, "Photo de profil mise à jour !", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        adminActuel = gestionAuth.exigerAdmin(this);
        if (adminActuel == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_profile);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_profile_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        imgAvatar = findViewById(R.id.iv_admin_avatar);
        txtNom = findViewById(R.id.tv_admin_profile_name);
        txtEmail = findViewById(R.id.tv_admin_profile_email);

        afficherInfosAdmin();

        View.OnClickListener choisirAvatar = v ->
                selecteurAvatarLauncher.launch(new String[]{"image/jpeg", "image/png", "image/webp", "image/*"});
        findViewById(R.id.btn_admin_change_avatar).setOnClickListener(choisirAvatar);
        findViewById(R.id.tv_admin_change_avatar).setOnClickListener(choisirAvatar);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.row_admin_edit_profile).setOnClickListener(v -> afficherDialogModification());
        findViewById(R.id.row_admin_privacy).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Sécurité & Confidentialité Admin")
                        .setMessage("Portail Administrateur Vayasli protégé par contrôle de rôle RBAC et hachage SHA-256 des mots de passe dans SQLite.")
                        .setPositiveButton("Fermer", null)
                        .show());
        findViewById(R.id.btn_admin_logout).setOnClickListener(v -> gestionAuth.deconnecter(this));

        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_VUE_GLOBALE);
    }

    private void afficherInfosAdmin() {
        if (adminActuel == null) return;
        ProfileAvatarHelper.chargerAvatar(imgAvatar, adminActuel);
        txtNom.setText(adminActuel.nomComplet);
        txtEmail.setText(adminActuel.email);
    }

    private void afficherDialogModification() {
        int marge = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout formulaire = new LinearLayout(this);
        formulaire.setOrientation(LinearLayout.VERTICAL);
        formulaire.setPadding(marge, marge / 2, marge, 0);

        EditText champNom = new EditText(this);
        champNom.setHint("Nom complet");
        champNom.setText(adminActuel.nomComplet);
        formulaire.addView(champNom);

        EditText champEmail = new EditText(this);
        champEmail.setHint("Adresse e-mail");
        champEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        champEmail.setText(adminActuel.email);
        formulaire.addView(champEmail);

        EditText champMdp = new EditText(this);
        champMdp.setHint("Nouveau mot de passe (optionnel)");
        champMdp.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        formulaire.addView(champMdp);

        new AlertDialog.Builder(this)
                .setTitle("Modifier mon compte Admin")
                .setView(formulaire)
                .setPositiveButton("Enregistrer", (d, w) -> {
                    String erreur = gestionAuth.modifierMonProfil(
                            champNom.getText().toString(),
                            champEmail.getText().toString(),
                            champMdp.getText().toString());
                    if (erreur == null) {
                        adminActuel = gestionAuth.getUtilisateurConnecte();
                        afficherInfosAdmin();
                        Toast.makeText(this, "Compte administrateur mis à jour.", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private String enregistrerAvatar(Uri uri, String idUtilisateur) {
        try {
            File dossier = new File(getFilesDir(), "avatars");
            if (!dossier.exists()) dossier.mkdirs();
            File destination = new File(dossier, "avatar_" + idUtilisateur + "_" + System.currentTimeMillis() + ".jpg");
            try (InputStream entree = getContentResolver().openInputStream(uri);
                 FileOutputStream sortie = new FileOutputStream(destination)) {
                if (entree == null) return null;
                byte[] tampon = new byte[8192];
                int lus;
                while ((lus = entree.read(tampon)) > 0) sortie.write(tampon, 0, lus);
            }
            return destination.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }
}
