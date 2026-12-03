package com.example.vayasli.view.candidate;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.print.pdf.PrintedPdfDocument;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.User;
import com.example.vayasli.model.VisaDocument;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.CandidateNavHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Aperçu officiel des documents visa générés, avec export PDF réel (A4)
 * dans Téléchargements/Vayasli et impression via PrintManager.
 */
public class DocumentPreviewActivity extends AppCompatActivity {

    private String titreDoc;
    private String entetePortail;
    private String nomFichierDoc;
    private String codeDoc;
    private String paragraphe1;
    private String paragraphe2;
    private String signaturePied;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        AuthManager gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerConnexion(this) == null) return;

        setContentView(R.layout.activity_document_preview);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.doc_preview_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        String idDoc = getIntent().getStringExtra("docId");
        VisaDocument doc = idDoc != null ? gestionAuth.documents().getDocumentParId(idDoc) : null;
        String typeBrut = getIntent().getStringExtra("docType");
        codeDoc = getIntent().getStringExtra("docCode");
        if (codeDoc == null && doc != null) codeDoc = doc.codeDocument;
        if (codeDoc == null) codeDoc = "VX-90218-FR";

        User utilisateur = gestionAuth.getUtilisateurConnecte();
        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();

        String nomEtudiant = utilisateur != null ? utilisateur.nomComplet : "Candidat";
        String niveauEtudes = (profil != null && profil.niveauEtudes != null) ? profil.niveauEtudes : "Master";
        String dateArrivee = (profil != null && profil.dateArrivee != null) ? profil.dateArrivee : "1 septembre 2026";
        String pays = (profil != null && profil.paysDestination != null) ? profil.paysDestination : "France";
        String ville = (profil != null && profil.villeCible != null) ? profil.villeCible : "Paris";
        String devise = (profil != null && profil.symboleDevise != null) ? profil.symboleDevise : "€";
        int budget = profil != null ? profil.budgetMensuel : 950;
        String dateDuJour = new SimpleDateFormat("dd MMMM yyyy", Locale.FRANCE).format(new Date());

        boolean estMotivation = VisaDocument.Type.LETTRE_MOTIVATION.name().equals(typeBrut)
                || (doc != null && doc.type == VisaDocument.Type.LETTRE_MOTIVATION);

        if (estMotivation) {
            titreDoc = "LETTRE DE MOTIVATION — MOBILITÉ ÉTUDIANTE";
            entetePortail = "VAYASLI • DOSSIER DE MOBILITÉ INTERNATIONALE";
            nomFichierDoc = "Lettre_Motivation_" + nomEtudiant.replace(" ", "_") + ".pdf";
            paragraphe1 = "Madame, Monsieur l'Agent Consulaire,\n\n"
                    + "Je soussigné(e) " + nomEtudiant + ", candidat(e) en programme " + niveauEtudes
                    + " à destination de " + ville + " (" + pays + "), vous soumets par la présente "
                    + "mon dossier complet pour mon projet d'études prévu à compter du " + dateArrivee + ".";
            paragraphe2 = "Mon plan de financement est établi sur un budget mensuel de " + devise + budget
                    + "/mois, couvrant mes frais de logement, d'assurance santé et de subsistance. "
                    + "Je m'engage à respecter l'ensemble des réglementations académiques et administratives "
                    + "du pays d'accueil.";
            signaturePied = "Fait à " + ville + ", le " + dateDuJour + "\n"
                    + nomEtudiant + " — Dossier Vayasli #" + codeDoc;
        } else {
            String titreLogement = getIntent().getStringExtra("housingTitle");
            String adresseLogement = getIntent().getStringExtra("housingAddress");
            String nomHebergeur = getIntent().getStringExtra("hostFullName");
            String naissanceHebergeur = getIntent().getStringExtra("hostBirthInfo");

            if (titreLogement == null) titreLogement = "Résidence Partenaire Vayasli — " + ville;
            if (adresseLogement == null) adresseLogement = "14 Rue des Écoles, " + ville + " (" + pays + ")";
            if (nomHebergeur == null) nomHebergeur = "Mme Claire Moreau";
            if (naissanceHebergeur == null) naissanceHebergeur = "Née le 12/04/1978 à Lyon";

            titreDoc = "ATTESTATION D'HÉBERGEMENT OFFICIELLE";
            entetePortail = "VAYASLI • RÉSEAU DE LOGEMENTS CERTIFIÉS VISA";
            nomFichierDoc = "Attestation_Logement_" + nomEtudiant.replace(" ", "_") + ".pdf";
            paragraphe1 = "Je soussigné(e), " + nomHebergeur + " (" + naissanceHebergeur + "), "
                    + "gestionnaire / propriétaire de l'établissement « " + titreLogement + " » "
                    + "situé au " + adresseLogement + ", certifie héberger à titre locatif étudiant :\n\n"
                    + "M./Mme " + nomEtudiant + ", admis(e) en " + niveauEtudes + " à " + ville + " (" + pays + ").";
            paragraphe2 = "Cette réservation prend effet à compter du " + dateArrivee
                    + " pour la durée réglementaire de la demande de visa long séjour étudiant. "
                    + "Le logement répond aux normes de surface, de salubrité et de sécurité exigées "
                    + "par les autorités consulaires.";
            signaturePied = "Document certifié numériquement le " + dateDuJour + "\n"
                    + "Signataire : " + nomHebergeur + " • Réf. " + codeDoc;
        }

        ((TextView) findViewById(R.id.tv_doc_code)).setText("DOCUMENT ID: " + codeDoc);
        ((TextView) findViewById(R.id.tv_doc_filename)).setText(nomFichierDoc);
        ((TextView) findViewById(R.id.tv_doc_portal_header)).setText(entetePortail);
        ((TextView) findViewById(R.id.tv_doc_heading)).setText(titreDoc);
        ((TextView) findViewById(R.id.tv_doc_body_1)).setText(paragraphe1);
        ((TextView) findViewById(R.id.tv_doc_body_2)).setText(paragraphe2);
        ((TextView) findViewById(R.id.tv_doc_footer_signature)).setText(signaturePied);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_print).setOnClickListener(v -> lancerImpression());
        findViewById(R.id.btn_download).setOnClickListener(v -> telechargerPdf());

        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_ACCUEIL);
    }

    /** Dessine la mise en page officielle A4 (595x842) avec filigrane VALIDE sur un Canvas PDF. */
    private void dessinerPagePdf(Canvas canvas) {
        int largeurPage = 595;
        int hauteurPage = 842;
        int marge = 52;
        int largeurContenu = largeurPage - 2 * marge;

        Paint fond = new Paint();
        fond.setColor(Color.WHITE);
        canvas.drawRect(0, 0, largeurPage, hauteurPage, fond);

        // Bandeau bleu en haut
        Paint bandeau = new Paint();
        bandeau.setColor(Color.parseColor("#1D4ED8"));
        canvas.drawRect(0, 0, largeurPage, 16, bandeau);

        // Filigrane diagonal discret
        Paint filigrane = new Paint(Paint.ANTI_ALIAS_FLAG);
        filigrane.setColor(Color.argb(22, 29, 78, 216));
        filigrane.setTextSize(68);
        filigrane.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.save();
        canvas.rotate(-28, largeurPage / 2f, hauteurPage / 2f);
        canvas.drawText("VALIDE", 175, hauteurPage / 2f, filigrane);
        canvas.restore();

        float y = 64f;

        TextPaint pEntete = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        pEntete.setColor(Color.parseColor("#1D4ED8"));
        pEntete.setTextSize(10f);
        pEntete.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText(entetePortail, marge, y, pEntete);

        pEntete.setColor(Color.parseColor("#64748B"));
        canvas.drawText("RÉF. " + codeDoc, largeurPage - marge - 110, y, pEntete);
        y += 28f;

        Paint separateur = new Paint();
        separateur.setColor(Color.parseColor("#E2E8F0"));
        separateur.setStrokeWidth(1.5f);
        canvas.drawLine(marge, y, largeurPage - marge, y, separateur);
        y += 32f;

        TextPaint pTitre = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        pTitre.setColor(Color.parseColor("#0F172A"));
        pTitre.setTextSize(17f);
        pTitre.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        y = dessinerTexteMultiLigne(canvas, titreDoc, pTitre, marge, y, largeurContenu) + 24f;

        TextPaint pCorps = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        pCorps.setColor(Color.parseColor("#1E293B"));
        pCorps.setTextSize(12.5f);
        y = dessinerTexteMultiLigne(canvas, paragraphe1, pCorps, marge, y, largeurContenu) + 18f;
        y = dessinerTexteMultiLigne(canvas, paragraphe2, pCorps, marge, y, largeurContenu) + 36f;

        canvas.drawLine(marge, y, largeurPage - marge, y, separateur);
        y += 24f;

        TextPaint pPied = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        pPied.setColor(Color.parseColor("#475569"));
        pPied.setTextSize(11f);
        dessinerTexteMultiLigne(canvas, signaturePied, pPied, marge, y, largeurContenu);
    }

    private float dessinerTexteMultiLigne(Canvas canvas, String texte, TextPaint paint,
                                        float x, float y, int largeur) {
        StaticLayout layout = StaticLayout.Builder.obtain(texte, 0, texte.length(), paint, largeur)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.15f)
                .build();
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
        return y + layout.getHeight();
    }

    private void telechargerPdf() {
        PdfDocument pdf = new PdfDocument();
        PdfDocument.PageInfo infoPage = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
        PdfDocument.Page page = pdf.startPage(infoPage);
        dessinerPagePdf(page.getCanvas());
        pdf.finishPage(page);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues valeurs = new ContentValues();
                valeurs.put(MediaStore.Downloads.DISPLAY_NAME, nomFichierDoc);
                valeurs.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
                valeurs.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Vayasli");
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valeurs);
                if (uri == null) throw new IOException("Impossible de créer le fichier.");
                try (OutputStream sortie = getContentResolver().openOutputStream(uri)) {
                    pdf.writeTo(sortie);
                }
            } else {
                File dossier = new File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "Vayasli");
                if (!dossier.exists()) dossier.mkdirs();
                File fichier = new File(dossier, nomFichierDoc);
                try (FileOutputStream sortie = new FileOutputStream(fichier)) {
                    pdf.writeTo(sortie);
                }
            }
            Toast.makeText(this, "PDF enregistré dans Téléchargements/Vayasli", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Erreur d'export PDF : " + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            pdf.close();
        }
    }

    private void lancerImpression() {
        PrintManager gestionImpression = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (gestionImpression == null) {
            Toast.makeText(this, "Service d'impression indisponible.", Toast.LENGTH_SHORT).show();
            return;
        }
        PrintDocumentAdapter adaptateur = new PrintDocumentAdapter() {
            private PrintedPdfDocument pdfImpression;

            @Override
            public void onLayout(PrintAttributes oldAttrs, PrintAttributes newAttrs,
                                 android.os.CancellationSignal signal,
                                 LayoutResultCallback callback, Bundle extras) {
                pdfImpression = new PrintedPdfDocument(DocumentPreviewActivity.this, newAttrs);
                if (signal.isCanceled()) {
                    callback.onLayoutCancelled();
                    return;
                }
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(nomFichierDoc)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build();
                callback.onLayoutFinished(info, true);
            }

            @Override
            public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                                android.os.CancellationSignal signal, WriteResultCallback callback) {
                PdfDocument.Page page = pdfImpression.startPage(0);
                dessinerPagePdf(page.getCanvas());
                pdfImpression.finishPage(page);
                try {
                    pdfImpression.writeTo(new FileOutputStream(destination.getFileDescriptor()));
                    callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                } catch (IOException e) {
                    callback.onWriteFailed(e.getMessage());
                } finally {
                    pdfImpression.close();
                    pdfImpression = null;
                }
            }
        };
        gestionImpression.print(nomFichierDoc, adaptateur, null);
    }
}
