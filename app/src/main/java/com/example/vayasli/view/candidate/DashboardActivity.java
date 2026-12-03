package com.example.vayasli.view.candidate;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.User;
import com.example.vayasli.model.VisaDocument;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.CandidateNavHelper;
import com.example.vayasli.util.ProfileAvatarHelper;
import com.example.vayasli.view.admin.AdminDashboardActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Tableau de bord principal du candidat : affiche la progression du dossier visa,
 * la checklist des justificatifs à envoyer et les accès rapides.
 */
public class DashboardActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private TextView txtNomUtilisateur;
    private TextView txtPourcentage;
    private TextView txtAnneau;
    private TextView txtProchaineEtape;
    private ProgressBar barreProgression;
    private LinearLayout conteneurChecklist;
    private ImageView btnAvatar;

    private VisaDocument.Type typeDocEnAttente;
    private VisaDocument prochainDocAction;

    private final ActivityResultLauncher<String[]> selecteurFichierLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null || typeDocEnAttente == null) return;
                String cheminLocal = copierUriDansStockagePrive(uri);
                if (cheminLocal == null) {
                    Toast.makeText(this, "Impossible de lire le fichier sélectionné.", Toast.LENGTH_SHORT).show();
                    return;
                }
                String erreur = gestionAuth.documents().televerserJustificatif(typeDocEnAttente, cheminLocal);
                if (erreur == null) {
                    Toast.makeText(this, "Justificatif envoyé pour vérification !", Toast.LENGTH_LONG).show();
                    rafraichirTableauDeBord();
                } else {
                    Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        gestionAuth = AuthManager.getInstance(this);
        User utilisateur = gestionAuth.exigerConnexion(this);
        if (utilisateur == null) return;
        if (utilisateur != null && utilisateur.role == User.Role.ADMIN) {
            startActivity(new Intent(this, AdminDashboardActivity.class));
            finish();
            return;
        }
        if (utilisateur == null || !utilisateur.onboardingTermine) {
            startActivity(new Intent(this, OnboardingStep1Activity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_dashboard);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.dashboard_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        txtNomUtilisateur = findViewById(R.id.tv_dashboard_username);
        txtPourcentage = findViewById(R.id.tv_dashboard_readiness_pct);
        txtAnneau = findViewById(R.id.tv_dashboard_readiness_ring);
        txtProchaineEtape = findViewById(R.id.tv_dashboard_next_step);
        barreProgression = findViewById(R.id.pb_dashboard_readiness);
        conteneurChecklist = findViewById(R.id.container_dashboard_checklist);
        btnAvatar = findViewById(R.id.btn_avatar);

        btnAvatar.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.btn_upload_now).setOnClickListener(v -> {
            if (prochainDocAction != null && (prochainDocAction.statut == VisaDocument.Status.MISSING
                    || prochainDocAction.statut == VisaDocument.Status.REJECTED)) {
                afficherModalEnvoi(prochainDocAction);
            } else {
                startActivity(new Intent(this, VisaDocumentsActivity.class));
            }
        });

        findViewById(R.id.btn_see_all_tasks).setOnClickListener(
                v -> startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.qa_item_docs).setOnClickListener(
                v -> startActivity(new Intent(this, VisaDocumentsActivity.class)));

        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_ACCUEIL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth.estConnecte()) {
            rafraichirTableauDeBord();
            ProfileAvatarHelper.chargerAvatar(btnAvatar, gestionAuth.getUtilisateurConnecte());
        }
    }

    private void rafraichirTableauDeBord() {
        User utilisateur = gestionAuth.getUtilisateurConnecte();
        if (utilisateur != null && txtNomUtilisateur != null) {
            txtNomUtilisateur.setText(utilisateur.nomComplet);
        }

        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
        int score = profil != null ? profil.scoreVisa : 0;

        List<VisaDocument> tousDocs = gestionAuth.documents().getDocumentsCandidat();
        List<VisaDocument> justificatifsRequis = new ArrayList<>();
        prochainDocAction = null;

        for (VisaDocument doc : tousDocs) {
            if (doc.categorie == VisaDocument.Category.UPLOADED_PROOF) {
                justificatifsRequis.add(doc);
                if (prochainDocAction == null && doc.statut == VisaDocument.Status.REJECTED) {
                    prochainDocAction = doc;
                }
            }
        }
        if (prochainDocAction == null) {
            for (VisaDocument doc : justificatifsRequis) {
                if (doc.statut == VisaDocument.Status.MISSING) {
                    prochainDocAction = doc;
                    break;
                }
            }
        }
        if (prochainDocAction == null) {
            for (VisaDocument doc : justificatifsRequis) {
                if (doc.statut == VisaDocument.Status.PENDING_REVIEW) {
                    prochainDocAction = doc;
                    break;
                }
            }
        }

        barreProgression.setProgress(score);
        txtPourcentage.setText(score + "% complété");
        txtAnneau.setText(score + "%");

        if (prochainDocAction != null) {
            if (prochainDocAction.statut == VisaDocument.Status.REJECTED) {
                txtProchaineEtape.setText("Renvoyer : " + prochainDocAction.titre);
            } else if (prochainDocAction.statut == VisaDocument.Status.PENDING_REVIEW) {
                txtProchaineEtape.setText(prochainDocAction.titre + " en attente de validation admin");
            } else {
                txtProchaineEtape.setText("Envoyer " + prochainDocAction.titre + " pour atteindre 100%");
            }
        } else {
            txtProchaineEtape.setText("Tous les justificatifs visa sont approuvés !");
        }

        construireChecklistDocuments(justificatifsRequis);
    }

    private void construireChecklistDocuments(List<VisaDocument> docs) {
        conteneurChecklist.removeAllViews();
        float d = getResources().getDisplayMetrics().density;

        for (VisaDocument doc : docs) {
            LinearLayout carte = new LinearLayout(this);
            carte.setOrientation(LinearLayout.HORIZONTAL);
            carte.setGravity(Gravity.CENTER_VERTICAL);
            carte.setPadding((int) (14 * d), (int) (14 * d), (int) (14 * d), (int) (14 * d));
            carte.setBackgroundResource(doc.statut == VisaDocument.Status.REJECTED
                    ? R.drawable.bg_error_banner
                    : R.drawable.bg_card_white);

            LinearLayout.LayoutParams paramsCarte = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            paramsCarte.bottomMargin = (int) (10 * d);
            carte.setLayoutParams(paramsCarte);

            ImageView icone = new ImageView(this);
            LinearLayout.LayoutParams paramsIcone = new LinearLayout.LayoutParams((int) (24 * d), (int) (24 * d));
            paramsIcone.setMarginEnd((int) (12 * d));
            icone.setLayoutParams(paramsIcone);

            if (doc.statut == VisaDocument.Status.APPROVED) {
                icone.setImageResource(R.drawable.ic_check_circle);
                icone.setColorFilter(ContextCompat.getColor(this, R.color.success));
            } else if (doc.statut == VisaDocument.Status.PENDING_REVIEW) {
                icone.setImageResource(R.drawable.ic_info);
                icone.setColorFilter(ContextCompat.getColor(this, R.color.amber));
            } else if (doc.statut == VisaDocument.Status.REJECTED) {
                icone.setImageResource(R.drawable.ic_info);
                icone.setColorFilter(ContextCompat.getColor(this, R.color.badge_red));
            } else {
                icone.setImageResource(R.drawable.ic_radio_unchecked);
                icone.setColorFilter(ContextCompat.getColor(this, R.color.text_slate_400));
            }
            carte.addView(icone);

            LinearLayout blocTexte = new LinearLayout(this);
            blocTexte.setOrientation(LinearLayout.VERTICAL);
            blocTexte.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView txtTitre = new TextView(this);
            txtTitre.setText(doc.titre);
            txtTitre.setTextSize(14f);
            txtTitre.setTypeface(null, android.graphics.Typeface.BOLD);
            txtTitre.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
            blocTexte.addView(txtTitre);

            TextView txtSousTitre = new TextView(this);
            txtSousTitre.setTextSize(12f);
            if (doc.statut == VisaDocument.Status.APPROVED) {
                txtSousTitre.setText("Vérifié • " + doc.dateMiseAJour);
                txtSousTitre.setTextColor(ContextCompat.getColor(this, R.color.success));
            } else if (doc.statut == VisaDocument.Status.PENDING_REVIEW) {
                txtSousTitre.setText("En cours de vérification par l'admin");
                txtSousTitre.setTextColor(ContextCompat.getColor(this, R.color.amber));
            } else if (doc.statut == VisaDocument.Status.REJECTED) {
                String motif = (doc.motifRejet != null && !doc.motifRejet.isEmpty())
                        ? doc.motifRejet : "Document illisible";
                txtSousTitre.setText("Rejeté : " + motif);
                txtSousTitre.setTextColor(ContextCompat.getColor(this, R.color.badge_red));
            } else {
                txtSousTitre.setText("En attente d'envoi");
                txtSousTitre.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
            }
            blocTexte.addView(txtSousTitre);
            carte.addView(blocTexte);

            if (doc.statut == VisaDocument.Status.MISSING || doc.statut == VisaDocument.Status.REJECTED) {
                TextView btnRenvoyer = new TextView(this);
                btnRenvoyer.setText(doc.statut == VisaDocument.Status.REJECTED ? "Renvoyer" : "Envoyer");
                btnRenvoyer.setTextSize(11f);
                btnRenvoyer.setTypeface(null, android.graphics.Typeface.BOLD);
                btnRenvoyer.setTextColor(ContextCompat.getColor(this, R.color.white));
                btnRenvoyer.setBackgroundResource(R.drawable.bg_pill_active);
                btnRenvoyer.setPadding((int) (10 * d), (int) (6 * d), (int) (10 * d), (int) (6 * d));
                carte.addView(btnRenvoyer);
            } else {
                ImageView chevron = new ImageView(this);
                chevron.setImageResource(R.drawable.ic_chevron_right);
                chevron.setColorFilter(ContextCompat.getColor(this, R.color.text_slate_400));
                carte.addView(chevron);
            }

            carte.setOnClickListener(v -> afficherModalEnvoi(doc));
            conteneurChecklist.addView(carte);
        }
    }

    private void afficherModalEnvoi(VisaDocument doc) {
        if (doc.statut == VisaDocument.Status.APPROVED) {
            Toast.makeText(this, doc.titre + " est déjà validé.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (doc.statut == VisaDocument.Status.PENDING_REVIEW) {
            Toast.makeText(this, doc.titre + " est en cours d'examen par l'administrateur.", Toast.LENGTH_SHORT).show();
            return;
        }

        typeDocEnAttente = doc.type;
        String message = "Sélectionnez un fichier PDF ou une photo claire (PNG/JPG) depuis votre appareil pour : "
                + doc.titre + ".";
        if (doc.statut == VisaDocument.Status.REJECTED && doc.motifRejet != null && !doc.motifRejet.isEmpty()) {
            message = "Motif du rejet précédent : " + doc.motifRejet + "\n\n" + message;
        }

        new AlertDialog.Builder(this)
                .setTitle("Envoyer : " + doc.titre)
                .setMessage(message)
                .setPositiveButton("Choisir un fichier", (dialog, which) ->
                        selecteurFichierLauncher.launch(new String[]{"application/pdf", "image/*"}))
                .setNegativeButton("Annuler", null)
                .show();
    }

    /** Copie le document sélectionné dans le stockage interne privé pour qu'il reste accessible hors-ligne. */
    private String copierUriDansStockagePrive(Uri uri) {
        try {
            String nomFichier = lireNomFichierDepuisUri(uri);
            File dossierUploads = new File(getFilesDir(), "uploads");
            if (!dossierUploads.exists()) {
                dossierUploads.mkdirs();
            }
            File destination = new File(dossierUploads, System.currentTimeMillis() + "_" + nomFichier);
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

    private String lireNomFichierDepuisUri(Uri uri) {
        String nom = "document.pdf";
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) nom = cursor.getString(idx);
            }
        } catch (Exception ignored) {
        }
        return nom.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
