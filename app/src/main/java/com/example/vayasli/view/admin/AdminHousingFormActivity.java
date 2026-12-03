package com.example.vayasli.view.admin;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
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
import com.example.vayasli.model.Logement;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.AdminNavHelper;
import com.example.vayasli.util.ImageLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Formulaire dédié Admin pour créer ou modifier un logement Visa-Ready,
 * avec sélection multi-photos et aperçu immédiat.
 */
public class AdminHousingFormActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private Logement existant;

    private EditText champTitre, champDesc, champVille, champAdresse, champLoyer, champSurface;
    private EditText champPlacesTotales, champPlacesOccupees, champEquipements, champNomHebergeur, champNaissanceHebergeur;
    private Spinner spPays, spType;
    private CheckBox caseMeuble, caseVisa, caseDisponible;
    private TextView txtCompteurPhotos;
    private LinearLayout conteneurPhotos;

    private final List<String> photosSelectionnees = new ArrayList<>();
    private final String[] paysDisponibles = {"France", "Allemagne", "Canada", "Australie"};
    private final String[] typesDisponibles = {"STUDIO", "COLOCATION", "APARTMENT"};

    private final ActivityResultLauncher<String[]> selecteurMultiPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    for (Uri uri : uris) {
                        String chemin = copierPhotoLocalement(uri);
                        if (chemin != null) photosSelectionnees.add(chemin);
                    }
                    rafraichirApercuPhotos();
                    Toast.makeText(this, uris.size() + " photo(s) ajoutée(s) !", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerAdmin(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_housing_form);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_housing_form_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        champTitre = findViewById(R.id.et_h_title);
        champDesc = findViewById(R.id.et_h_desc);
        champVille = findViewById(R.id.et_h_city);
        champAdresse = findViewById(R.id.et_h_address);
        champLoyer = findViewById(R.id.et_h_rent);
        champSurface = findViewById(R.id.et_h_sqm);
        champPlacesTotales = findViewById(R.id.et_h_total_spots);
        champPlacesOccupees = findViewById(R.id.et_h_occ_spots);
        champEquipements = findViewById(R.id.et_h_amenities);
        champNomHebergeur = findViewById(R.id.et_h_host_name);
        champNaissanceHebergeur = findViewById(R.id.et_h_host_birth);
        spPays = findViewById(R.id.sp_h_country);
        spType = findViewById(R.id.sp_h_type);
        caseMeuble = findViewById(R.id.cb_h_furnished);
        caseVisa = findViewById(R.id.cb_h_visa_ready);
        caseDisponible = findViewById(R.id.cb_h_available);
        txtCompteurPhotos = findViewById(R.id.tv_selected_photos_count);
        conteneurPhotos = findViewById(R.id.container_selected_photos);

        spPays.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, paysDisponibles));
        spType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, typesDisponibles));

        String idLogement = getIntent().getStringExtra("housingId");
        if (idLogement != null) {
            existant = gestionAuth.logements().getParId(idLogement);
        }

        if (existant != null) {
            ((TextView) findViewById(R.id.tv_form_title)).setText("Modifier le logement");
            champTitre.setText(existant.titre);
            champDesc.setText(existant.description);
            champVille.setText(existant.ville);
            champAdresse.setText(existant.adresse);
            champLoyer.setText(String.valueOf(existant.loyerMensuel));
            champSurface.setText(String.valueOf(existant.surfaceM2));
            champPlacesTotales.setText(String.valueOf(existant.placesTotales));
            champPlacesOccupees.setText(String.valueOf(existant.placesOccupees));
            champEquipements.setText(existant.equipements);
            champNomHebergeur.setText(existant.nomHebergeur);
            champNaissanceHebergeur.setText(existant.infoNaissanceHebergeur);
            caseMeuble.setChecked(existant.estMeuble);
            caseVisa.setChecked(existant.estEligibleVisa);
            caseDisponible.setChecked(existant.estDisponible);
            for (int i = 0; i < paysDisponibles.length; i++) {
                if (paysDisponibles[i].equalsIgnoreCase(existant.pays)) spPays.setSelection(i);
            }
            for (int i = 0; i < typesDisponibles.length; i++) {
                if (typesDisponibles[i].equalsIgnoreCase(existant.typeLogement)) spType.setSelection(i);
            }
            photosSelectionnees.addAll(existant.getListeGalerie());
        } else {
            champVille.setText("Paris");
            champLoyer.setText("850");
            champSurface.setText("22");
            champPlacesTotales.setText("1");
            champPlacesOccupees.setText("0");
            champEquipements.setText("Meublé,Charges incl.,Fibre Optique");
            champNomHebergeur.setText("M. Jean-Pierre Laurent");
            champNaissanceHebergeur.setText("né le 14/05/1975 à Paris");
        }

        rafraichirApercuPhotos();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_pick_housing_photos).setOnClickListener(v ->
                selecteurMultiPhotoLauncher.launch(new String[]{"image/jpeg", "image/png", "image/webp", "image/*"}));
        findViewById(R.id.btn_save_housing).setOnClickListener(v -> enregistrerLogement());
        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_LOGEMENTS);
    }

    private void enregistrerLogement() {
        int loyer = parserEntier(champLoyer.getText().toString(), 800);
        int surface = parserEntier(champSurface.getText().toString(), 20);
        int placesTotales = parserEntier(champPlacesTotales.getText().toString(), 1);
        int placesOccupees = parserEntier(champPlacesOccupees.getText().toString(), 0);
        String pays = paysDisponibles[spPays.getSelectedItemPosition()];
        String type = typesDisponibles[spType.getSelectedItemPosition()];
        String galerieJointe = photosSelectionnees.isEmpty() ? null : TextUtils.join("|", photosSelectionnees);

        String erreur;
        if (existant != null) {
            erreur = gestionAuth.logements().adminModifier(
                    existant.id, champTitre.getText().toString(), champDesc.getText().toString(),
                    pays, champVille.getText().toString(), champAdresse.getText().toString(),
                    loyer, surface, type, placesTotales, placesOccupees, champEquipements.getText().toString(),
                    caseMeuble.isChecked(), caseVisa.isChecked(), caseDisponible.isChecked(),
                    champNomHebergeur.getText().toString(), champNaissanceHebergeur.getText().toString(),
                    galerieJointe);
        } else {
            erreur = gestionAuth.logements().adminCreer(
                    champTitre.getText().toString(), champDesc.getText().toString(),
                    pays, champVille.getText().toString(), champAdresse.getText().toString(),
                    loyer, surface, type, placesTotales, placesOccupees, champEquipements.getText().toString(),
                    "COLIVING".equals(type) ? "latin" : "bastille",
                    caseMeuble.isChecked(), caseVisa.isChecked(),
                    champNomHebergeur.getText().toString(), champNaissanceHebergeur.getText().toString(),
                    galerieJointe);
        }

        if (erreur != null) {
            Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, existant != null ? "Logement mis à jour !" : "Logement créé avec succès !", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void rafraichirApercuPhotos() {
        txtCompteurPhotos.setText(photosSelectionnees.isEmpty()
                ? "Aucune photo sélectionnée (photos par défaut utilisées)"
                : photosSelectionnees.size() + " photo(s) sélectionnée(s) :");
        conteneurPhotos.removeAllViews();
        for (String chemin : photosSelectionnees) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(76), dp(56));
            lp.setMarginEnd(dp(8));
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ImageLoader.chargerDans(iv, chemin, R.drawable.photo_housing_bastille);
            conteneurPhotos.addView(iv);
        }
    }

    private String copierPhotoLocalement(Uri uri) {
        try {
            File dossier = new File(getFilesDir(), "housing_photos");
            if (!dossier.exists()) dossier.mkdirs();
            File destination = new File(dossier, "housing_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 10000) + ".jpg");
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

    private int parserEntier(String brut, int defaut) {
        try {
            return Integer.parseInt(brut.trim());
        } catch (Exception e) {
            return defaut;
        }
    }

    private int dp(int valeur) {
        return Math.round(valeur * getResources().getDisplayMetrics().density);
    }
}
