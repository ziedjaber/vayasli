package com.example.vayasli.view.admin;

import android.net.Uri;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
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
import com.example.vayasli.model.OffreTravail;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.repository.JobRepository;
import com.example.vayasli.util.AdminNavHelper;
import com.example.vayasli.util.ImageLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Formulaire dédié Admin pour créer ou modifier une offre d'emploi étudiant compatible Visa,
 * avec sélection d'image depuis l'appareil et aperçu instantané.
 */
public class AdminJobFormActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private OffreTravail existante;

    private ImageView imgApercuOffre;
    private EditText champTitre, champEntreprise, champContrat, champLieu, champTaux, champHeures, champDesc, champNoteVisa;
    private Spinner spCategorie, spPays;
    private CheckBox caseVisaCompatible;

    private String cheminPhotoSelectionnee = "";
    private final String[] categoriesDisponibles = {"TUTORAT", "SERVICE", "VENTE", "TECH", "AUTRE"};
    private final String[] paysDisponibles = {"France", "Allemagne", "Canada", "Australie"};

    private final ActivityResultLauncher<String[]> selecteurPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    String chemin = copierPhotoLocalement(uri);
                    if (chemin != null) {
                        cheminPhotoSelectionnee = chemin;
                        ImageLoader.chargerDans(imgApercuOffre, cheminPhotoSelectionnee, R.drawable.photo_job_tutorat);
                        Toast.makeText(this, "Photo sélectionnée !", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerAdmin(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_job_form);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_job_form_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        imgApercuOffre = findViewById(R.id.iv_job_form_preview);
        champTitre = findViewById(R.id.et_j_title);
        champEntreprise = findViewById(R.id.et_j_company);
        champContrat = findViewById(R.id.et_j_contract);
        champLieu = findViewById(R.id.et_j_location);
        champTaux = findViewById(R.id.et_j_rate);
        champHeures = findViewById(R.id.et_j_hours);
        champDesc = findViewById(R.id.et_j_desc);
        champNoteVisa = findViewById(R.id.et_j_visa_note);
        spCategorie = findViewById(R.id.sp_j_category);
        spPays = findViewById(R.id.sp_j_country);
        caseVisaCompatible = findViewById(R.id.cb_j_visa_compat);

        spCategorie.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categoriesDisponibles));
        spPays.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, paysDisponibles));

        String idOffre = getIntent().getStringExtra("jobId");
        if (idOffre != null) {
            existante = gestionAuth.emplois().getParId(idOffre);
        }

        if (existante != null) {
            ((TextView) findViewById(R.id.tv_job_form_title)).setText("Modifier l'offre d'emploi");
            cheminPhotoSelectionnee = existante.urlLogoEntreprise != null ? existante.urlLogoEntreprise : "";
            ImageLoader.chargerDans(imgApercuOffre, cheminPhotoSelectionnee, JobRepository.resoudreImageOffre(existante));
            champTitre.setText(existante.titre);
            champEntreprise.setText(existante.nomEntreprise);
            champContrat.setText(existante.typeContrat);
            champLieu.setText(existante.lieu);
            champTaux.setText(String.valueOf(existante.tauxHoraire));
            champHeures.setText(existante.heuresSemaine);
            champDesc.setText(existante.description);
            champNoteVisa.setText(existante.noteLegaleVisa);
            caseVisaCompatible.setChecked(existante.estCompatibleVisa);
            for (int i = 0; i < categoriesDisponibles.length; i++) {
                if (categoriesDisponibles[i].equalsIgnoreCase(existante.categorie)) spCategorie.setSelection(i);
            }
            for (int i = 0; i < paysDisponibles.length; i++) {
                if (paysDisponibles[i].equalsIgnoreCase(existante.pays)) spPays.setSelection(i);
            }
        } else {
            champContrat.setText("Temps partiel");
            champLieu.setText("Paris");
            champTaux.setText("15.0");
            champHeures.setText("15h / sem");
            champNoteVisa.setText("Compatible visa étudiant (max 20h/semaine).");
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_pick_job_photo).setOnClickListener(v ->
                selecteurPhotoLauncher.launch(new String[]{"image/jpeg", "image/png", "image/webp", "image/*"}));
        findViewById(R.id.btn_save_job).setOnClickListener(v -> enregistrerOffre());
        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_EMPLOIS);
    }

    private void enregistrerOffre() {
        double taux;
        try {
            taux = Double.parseDouble(champTaux.getText().toString().trim().replace(",", "."));
        } catch (Exception e) {
            taux = 15.0;
        }
        String categorie = categoriesDisponibles[spCategorie.getSelectedItemPosition()];
        String pays = paysDisponibles[spPays.getSelectedItemPosition()];

        String erreur;
        if (existante != null) {
            erreur = gestionAuth.emplois().adminModifier(
                    existante.id, champTitre.getText().toString(), champEntreprise.getText().toString(),
                    cheminPhotoSelectionnee, categorie, champContrat.getText().toString(),
                    pays, champLieu.getText().toString(), taux,
                    champHeures.getText().toString(), champDesc.getText().toString(),
                    champNoteVisa.getText().toString(), caseVisaCompatible.isChecked());
        } else {
            erreur = gestionAuth.emplois().adminCreer(
                    champTitre.getText().toString(), champEntreprise.getText().toString(),
                    cheminPhotoSelectionnee, categorie, champContrat.getText().toString(),
                    pays, champLieu.getText().toString(), taux,
                    champHeures.getText().toString(), champDesc.getText().toString(),
                    champNoteVisa.getText().toString(), caseVisaCompatible.isChecked());
        }

        if (erreur != null) {
            Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, existante != null ? "Offre mise à jour !" : "Offre publiée avec succès !", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private String copierPhotoLocalement(Uri uri) {
        try {
            File dossier = new File(getFilesDir(), "job_photos");
            if (!dossier.exists()) dossier.mkdirs();
            File destination = new File(dossier, "job_" + System.currentTimeMillis() + ".jpg");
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
