package com.example.vayasli.view.admin;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.AdminDocumentItem;
import com.example.vayasli.model.VisaDocument;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.AdminNavHelper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

/**
 * Écran de validation des justificatifs visa côté Administrateur :
 * filtrage par statut, aperçu visuel (Image / PdfRenderer), export PDF
 * et approbation/refus avec recalcul automatique du score visa.
 */
public class AdminDocumentsActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private LinearLayout conteneurDocs;
    private TextView txtCompteur;
    private TextView pastilleAttente, pastilleValides, pastilleRejetes, pastilleTous;
    private String filtreActif = "PENDING_REVIEW";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerAdmin(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_documents);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_docs_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        conteneurDocs = findViewById(R.id.container_admin_documents);
        txtCompteur = findViewById(R.id.tv_admin_docs_count);
        pastilleAttente = findViewById(R.id.chip_doc_pending);
        pastilleValides = findViewById(R.id.chip_doc_approved);
        pastilleRejetes = findViewById(R.id.chip_doc_rejected);
        pastilleTous = findViewById(R.id.chip_doc_all);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        pastilleAttente.setOnClickListener(v -> appliquerFiltre("PENDING_REVIEW", 0));
        pastilleValides.setOnClickListener(v -> appliquerFiltre("APPROVED", 1));
        pastilleRejetes.setOnClickListener(v -> appliquerFiltre("REJECTED", 2));
        pastilleTous.setOnClickListener(v -> appliquerFiltre("ALL", 3));

        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_DOCUMENTS);
        rafraichirDocuments();
    }

    private void appliquerFiltre(String filtre, int indexSelectionne) {
        filtreActif = filtre;
        TextView[] pastilles = {pastilleAttente, pastilleValides, pastilleRejetes, pastilleTous};
        int[] couleursInactives = {
                Color.parseColor("#D97706"),
                Color.parseColor("#2A7B5B"),
                Color.parseColor("#DC2626"),
                Color.parseColor("#334155")
        };
        for (int i = 0; i < pastilles.length; i++) {
            if (i == indexSelectionne) {
                pastilles[i].setBackgroundResource(R.drawable.bg_pill_active);
                pastilles[i].setTextColor(Color.WHITE);
            } else {
                pastilles[i].setBackgroundResource(R.drawable.bg_auth_card);
                pastilles[i].setTextColor(couleursInactives[i]);
            }
        }
        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_DOCUMENTS);
        rafraichirDocuments();
    }

    private void rafraichirDocuments() {
        List<AdminDocumentItem> elements = gestionAuth.documents().adminListerDocuments(filtreActif);
        txtCompteur.setText("DOCUMENTS TROUVÉS (" + elements.size() + ")");
        conteneurDocs.removeAllViews();

        if (elements.isEmpty()) {
            TextView vide = new TextView(this);
            vide.setText("Aucun justificatif dans cette catégorie.");
            vide.setTextColor(Color.parseColor("#6E7571"));
            vide.setTextSize(14f);
            vide.setPadding(16, 48, 16, 48);
            vide.setGravity(Gravity.CENTER);
            conteneurDocs.addView(vide);
            return;
        }

        for (AdminDocumentItem element : elements) {
            conteneurDocs.addView(construireCarteDocument(element));
        }
    }

    private LinearLayout construireCarteDocument(AdminDocumentItem element) {
        VisaDocument doc = element.document;

        LinearLayout carte = new LinearLayout(this);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setBackgroundResource(R.drawable.bg_auth_card);
        int marge = dp(16);
        carte.setPadding(marge, marge, marge, marge);
        LinearLayout.LayoutParams paramsCarte = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsCarte.bottomMargin = dp(12);
        carte.setLayoutParams(paramsCarte);

        // En-tête : Nom du candidat + Pastille de statut
        LinearLayout ligneHaut = new LinearLayout(this);
        ligneHaut.setOrientation(LinearLayout.HORIZONTAL);
        ligneHaut.setGravity(Gravity.CENTER_VERTICAL);

        TextView txtCandidat = new TextView(this);
        txtCandidat.setText(element.nomCandidat);
        txtCandidat.setTextColor(Color.parseColor("#1D211F"));
        txtCandidat.setTextSize(16f);
        txtCandidat.setTypeface(null, Typeface.BOLD);
        txtCandidat.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ligneHaut.addView(txtCandidat);

        TextView txtStatut = new TextView(this);
        txtStatut.setTextSize(10f);
        txtStatut.setTypeface(null, Typeface.BOLD);
        txtStatut.setPadding(dp(10), dp(4), dp(10), dp(4));
        if (doc.statut == VisaDocument.Status.APPROVED) {
            txtStatut.setText("VALIDÉ");
            txtStatut.setBackgroundResource(R.drawable.bg_badge_green_soft);
            txtStatut.setTextColor(Color.parseColor("#1F6047"));
        } else if (doc.statut == VisaDocument.Status.REJECTED) {
            txtStatut.setText("REJETÉ");
            txtStatut.setBackgroundResource(R.drawable.bg_error_banner);
            txtStatut.setTextColor(Color.parseColor("#DC2626"));
        } else {
            txtStatut.setText("EN ATTENTE");
            txtStatut.setBackgroundResource(R.drawable.bg_icon_amber);
            txtStatut.setTextColor(Color.parseColor("#D97706"));
        }
        ligneHaut.addView(txtStatut);
        carte.addView(ligneHaut);

        // Métadonnées du justificatif
        TextView txtMeta = new TextView(this);
        String meta = "Destination : " + element.paysDestination + " (" + element.villeCible + ")\n"
                + "Type : " + doc.titre + " • Réf. " + doc.codeDocument + "\n"
                + "Fichier : " + (doc.urlFichier != null ? doc.urlFichier : "justificatif.pdf") + " • " + doc.dateMiseAJour;
        if (doc.statut == VisaDocument.Status.REJECTED && doc.motifRejet != null) {
            meta += "\nMotif du refus : " + doc.motifRejet;
        }
        txtMeta.setText(meta);
        txtMeta.setTextColor(Color.parseColor("#6E7571"));
        txtMeta.setTextSize(12.5f);
        txtMeta.setPadding(0, dp(8), 0, dp(12));
        carte.addView(txtMeta);

        // Ligne 1 : Prévisualiser | Télécharger
        LinearLayout actions1 = new LinearLayout(this);
        actions1.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnApercu = creerBouton("Prévisualiser", "#1D4ED8", R.drawable.bg_input_box);
        btnApercu.setOnClickListener(v -> afficherApercuDocument(element));
        actions1.addView(btnApercu);

        TextView btnTelecharger = creerBouton("Télécharger", "#1D4ED8", R.drawable.bg_chip_selected_soft);
        ((LinearLayout.LayoutParams) btnTelecharger.getLayoutParams()).leftMargin = dp(8);
        btnTelecharger.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_download, 0, 0, 0);
        btnTelecharger.setCompoundDrawablePadding(dp(4));
        btnTelecharger.setPadding(dp(10), 0, dp(10), 0);
        btnTelecharger.setOnClickListener(v -> telechargerDocumentAdmin(element));
        actions1.addView(btnTelecharger);
        carte.addView(actions1);

        // Ligne 2 : Approuver | Rejeter
        LinearLayout actions2 = new LinearLayout(this);
        actions2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams paramsA2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsA2.topMargin = dp(8);
        actions2.setLayoutParams(paramsA2);

        TextView btnApprouver = creerBouton("Approuver", "#1F6047", R.drawable.bg_badge_green_soft);
        btnApprouver.setOnClickListener(v -> {
            String erreur = gestionAuth.documents().adminValiderDocument(doc.id, true, null);
            if (erreur == null) {
                Toast.makeText(this, "Document approuvé ! Score Visa recalculé.", Toast.LENGTH_SHORT).show();
                AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_DOCUMENTS);
                rafraichirDocuments();
            } else {
                Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
            }
        });
        actions2.addView(btnApprouver);

        TextView btnRejeter = creerBouton("Rejeter", "#DC2626", R.drawable.bg_error_banner);
        ((LinearLayout.LayoutParams) btnRejeter.getLayoutParams()).leftMargin = dp(8);
        btnRejeter.setOnClickListener(v -> afficherDialogRefus(element));
        actions2.addView(btnRejeter);

        carte.addView(actions2);
        return carte;
    }

    private TextView creerBouton(String texte, String couleurHex, int fondRes) {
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

    private void afficherApercuDocument(AdminDocumentItem element) {
        VisaDocument doc = element.document;

        ScrollView defilement = new ScrollView(this);
        LinearLayout conteneur = new LinearLayout(this);
        conteneur.setOrientation(LinearLayout.VERTICAL);
        conteneur.setPadding(dp(18), dp(12), dp(18), dp(8));
        defilement.addView(conteneur);

        ImageView imageApercu = new ImageView(this);
        imageApercu.setAdjustViewBounds(true);
        imageApercu.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageApercu.setBackgroundResource(R.drawable.bg_auth_card);
        imageApercu.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams lpImage = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
        lpImage.bottomMargin = dp(12);
        imageApercu.setLayoutParams(lpImage);
        imageApercu.setImageBitmap(genererImageApercu(element));
        conteneur.addView(imageApercu);

        TextView btnTelechargerDialog = new TextView(this);
        btnTelechargerDialog.setText("Télécharger le document");
        btnTelechargerDialog.setTextColor(Color.WHITE);
        btnTelechargerDialog.setTextSize(13f);
        btnTelechargerDialog.setTypeface(null, Typeface.BOLD);
        btnTelechargerDialog.setGravity(Gravity.CENTER);
        btnTelechargerDialog.setBackgroundResource(R.drawable.bg_button_primary);
        btnTelechargerDialog.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_download, 0, 0, 0);
        btnTelechargerDialog.setCompoundDrawablePadding(dp(8));
        btnTelechargerDialog.setPadding(dp(16), 0, dp(16), 0);
        LinearLayout.LayoutParams lpDl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lpDl.bottomMargin = dp(12);
        btnTelechargerDialog.setLayoutParams(lpDl);
        btnTelechargerDialog.setOnClickListener(v -> telechargerDocumentAdmin(element));
        conteneur.addView(btnTelechargerDialog);

        TextView txtDetails = new TextView(this);
        txtDetails.setText("Candidat : " + element.nomCandidat + " (" + element.emailCandidat + ")\n"
                + "Destination : " + element.paysDestination + " • " + element.villeCible + "\n"
                + "Référence : " + doc.codeDocument + "\n"
                + "Fichier soumis : " + (doc.urlFichier != null ? new File(doc.urlFichier).getName() : "justificatif.pdf") + "\n"
                + "Date : " + doc.dateMiseAJour);
        txtDetails.setTextColor(Color.parseColor("#334155"));
        txtDetails.setTextSize(12.5f);
        conteneur.addView(txtDetails);

        new AlertDialog.Builder(this)
                .setTitle("Aperçu du document — " + doc.titre)
                .setView(defilement)
                .setPositiveButton("Approuver", (d, w) -> {
                    gestionAuth.documents().adminValiderDocument(doc.id, true, null);
                    Toast.makeText(this, "Document approuvé ! Score Visa recalculé.", Toast.LENGTH_SHORT).show();
                    AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_DOCUMENTS);
                    rafraichirDocuments();
                })
                .setNeutralButton("Rejeter", (d, w) -> afficherDialogRefus(element))
                .setNegativeButton("Fermer", null)
                .show();
    }

    private void telechargerDocumentAdmin(AdminDocumentItem element) {
        VisaDocument doc = element.document;
        File fichierSource = resoudreFichierEnvoye(doc.urlFichier);

        String codeBase = (doc.codeDocument != null ? doc.codeDocument : "DOC").replaceAll("[^a-zA-Z0-9_-]", "_");
        String nomFichier;
        String typeMime;

        if (fichierSource != null && fichierSource.exists()) {
            String minuscule = fichierSource.getName().toLowerCase(Locale.ROOT);
            if (minuscule.endsWith(".png")) {
                typeMime = "image/png";
                nomFichier = "Vayasli_" + codeBase + ".png";
            } else if (minuscule.endsWith(".jpg") || minuscule.endsWith(".jpeg")) {
                typeMime = "image/jpeg";
                nomFichier = "Vayasli_" + codeBase + ".jpg";
            } else {
                typeMime = "application/pdf";
                nomFichier = "Vayasli_" + codeBase + ".pdf";
            }
        } else {
            typeMime = "application/pdf";
            nomFichier = "Vayasli_" + codeBase + ".pdf";
        }

        try {
            Uri uriEnregistre = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues valeurs = new ContentValues();
                valeurs.put(MediaStore.Downloads.DISPLAY_NAME, nomFichier);
                valeurs.put(MediaStore.Downloads.MIME_TYPE, typeMime);
                valeurs.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Vayasli");
                uriEnregistre = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valeurs);
                if (uriEnregistre != null) {
                    try (OutputStream sortie = getContentResolver().openOutputStream(uriEnregistre)) {
                        ecrireOctetsDocument(sortie, fichierSource, element);
                    }
                }
            } else {
                File dossier = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Vayasli");
                if (!dossier.exists()) dossier.mkdirs();
                File fichierSortie = new File(dossier, nomFichier);
                try (FileOutputStream sortie = new FileOutputStream(fichierSortie)) {
                    ecrireOctetsDocument(sortie, fichierSource, element);
                }
            }

            Toast.makeText(this, "Téléchargé dans Téléchargements/Vayasli : " + nomFichier, Toast.LENGTH_LONG).show();

            if (uriEnregistre != null) {
                Intent intentionVoir = new Intent(Intent.ACTION_VIEW);
                intentionVoir.setDataAndType(uriEnregistre, typeMime);
                intentionVoir.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(Intent.createChooser(intentionVoir, "Ouvrir le document"));
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Erreur lors du téléchargement : " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void ecrireOctetsDocument(OutputStream sortie, File fichierSource, AdminDocumentItem element) throws Exception {
        if (sortie == null) return;
        if (fichierSource != null && fichierSource.exists()) {
            try (FileInputStream entree = new FileInputStream(fichierSource)) {
                byte[] tampon = new byte[8192];
                int lus;
                while ((lus = entree.read(tampon)) > 0) {
                    sortie.write(tampon, 0, lus);
                }
            }
            return;
        }
        // Génère un PDF A4 si c'est un document de démonstration
        PdfDocument pdf = new PdfDocument();
        PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
        PdfDocument.Page page = pdf.startPage(info);
        Bitmap image = genererImageApercu(element);
        page.getCanvas().drawBitmap(image, null, new Rect(0, 0, 595, 842), null);
        pdf.finishPage(page);
        pdf.writeTo(sortie);
        pdf.close();
    }

    private File resoudreFichierEnvoye(String urlFichier) {
        if (urlFichier == null || urlFichier.trim().isEmpty()) return null;
        File fichier = new File(urlFichier);
        if (fichier.exists()) return fichier;
        File dansUploads = new File(new File(getFilesDir(), "uploads"), urlFichier);
        return dansUploads.exists() ? dansUploads : null;
    }

    private Bitmap genererImageApercu(AdminDocumentItem element) {
        VisaDocument doc = element.document;
        File fichierLocal = resoudreFichierEnvoye(doc.urlFichier);
        if (fichierLocal != null) {
            String minuscule = fichierLocal.getName().toLowerCase(Locale.ROOT);
            if (minuscule.endsWith(".pdf")) {
                try (ParcelFileDescriptor pfd = ParcelFileDescriptor.open(fichierLocal, ParcelFileDescriptor.MODE_READ_ONLY);
                     PdfRenderer rendu = new PdfRenderer(pfd)) {
                    if (rendu.getPageCount() > 0) {
                        PdfRenderer.Page page = rendu.openPage(0);
                        Bitmap bmp = Bitmap.createBitmap(page.getWidth() * 2, page.getHeight() * 2, Bitmap.Config.ARGB_8888);
                        bmp.eraseColor(Color.WHITE);
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        page.close();
                        return bmp;
                    }
                } catch (Exception ignored) {
                }
            } else {
                Bitmap img = BitmapFactory.decodeFile(fichierLocal.getAbsolutePath());
                if (img != null) return img;
            }
        }

        // Fiche visuelle de secours pour les justificatifs simulés/pré-remplis
        Bitmap feuille = Bitmap.createBitmap(720, 960, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(feuille);
        c.drawColor(Color.WHITE);

        Paint bordure = new Paint(Paint.ANTI_ALIAS_FLAG);
        bordure.setStyle(Paint.Style.STROKE);
        bordure.setColor(Color.parseColor("#CBD5E1"));
        bordure.setStrokeWidth(4f);
        c.drawRect(18, 18, 702, 942, bordure);

        Paint enteteFond = new Paint(Paint.ANTI_ALIAS_FLAG);
        enteteFond.setColor(Color.parseColor("#0F2342"));
        c.drawRect(18, 18, 702, 160, enteteFond);

        Paint titreBlanc = new Paint(Paint.ANTI_ALIAS_FLAG);
        titreBlanc.setColor(Color.WHITE);
        titreBlanc.setTextSize(30f);
        titreBlanc.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        c.drawText("VAYASLI • PIÈCE JUSTIFICATIVE", 50, 82, titreBlanc);

        Paint sousTitreBlanc = new Paint(Paint.ANTI_ALIAS_FLAG);
        sousTitreBlanc.setColor(Color.parseColor("#BFD4FF"));
        sousTitreBlanc.setTextSize(22f);
        c.drawText("Référence : " + doc.codeDocument + "   |   " + doc.dateMiseAJour, 50, 128, sousTitreBlanc);

        Paint pTitre = new Paint(Paint.ANTI_ALIAS_FLAG);
        pTitre.setColor(Color.parseColor("#1D211F"));
        pTitre.setTextSize(34f);
        pTitre.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        c.drawText(doc.titre, 50, 240, pTitre);

        Paint pLigne = new Paint(Paint.ANTI_ALIAS_FLAG);
        pLigne.setColor(Color.parseColor("#1D4ED8"));
        pLigne.setStrokeWidth(5f);
        c.drawLine(50, 265, 670, 265, pLigne);

        Paint pCorps = new Paint(Paint.ANTI_ALIAS_FLAG);
        pCorps.setColor(Color.parseColor("#334155"));
        pCorps.setTextSize(25f);
        c.drawText("Titulaire : " + element.nomCandidat, 50, 340, pCorps);
        c.drawText("E-mail : " + element.emailCandidat, 50, 395, pCorps);
        c.drawText("Destination : " + element.paysDestination + " (" + element.villeCible + ")", 50, 450, pCorps);
        c.drawText("Fichier : " + (doc.urlFichier != null ? new File(doc.urlFichier).getName() : "justificatif.pdf"), 50, 505, pCorps);

        Paint filigrane = new Paint(Paint.ANTI_ALIAS_FLAG);
        filigrane.setColor(Color.argb(30, 29, 78, 216));
        filigrane.setTextSize(82f);
        filigrane.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        c.save();
        c.rotate(-25f, 360, 660);
        c.drawText("À VÉRIFIER", 135, 690, filigrane);
        c.restore();

        return feuille;
    }

    private void afficherDialogRefus(AdminDocumentItem element) {
        EditText champMotif = new EditText(this);
        champMotif.setHint("Ex : Document expiré, image floue, nom illisible...");
        LinearLayout boite = new LinearLayout(this);
        boite.setPadding(dp(20), dp(8), dp(20), 0);
        boite.addView(champMotif, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Rejeter : " + element.document.titre)
                .setMessage("Indiquez le motif du refus qui sera affiché au candidat " + element.nomCandidat + " :")
                .setView(boite)
                .setPositiveButton("Confirmer le refus", (d, w) -> {
                    String motif = champMotif.getText().toString().trim();
                    String erreur = gestionAuth.documents().adminValiderDocument(element.document.id, false, motif);
                    if (erreur != null) {
                        Toast.makeText(this, erreur, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Document rejeté et candidat notifié.", Toast.LENGTH_SHORT).show();
                        AdminNavHelper.configurer(this, AdminNavHelper.ONGLET_DOCUMENTS);
                        rafraichirDocuments();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private int dp(int valeur) {
        return Math.round(valeur * getResources().getDisplayMetrics().density);
    }
}
