package com.example.vayasli;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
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

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Official Visa Document Preview + Real PDF Generator (PdfDocument) + Native Android PrintManager.
 */
public class DocumentPreviewActivity extends AppCompatActivity {

    private String docCode = "FR-7728-H";
    private String docFilename = "Attestation_Hebergement.pdf";
    private String docHeading = "Attestation d'Hébergement";
    private String portalHeader = "DOCUMENT OFFICIEL — VAYASLI MOBILITY PORTAL";
    private String paragraph1 = "";
    private String paragraph2 = "";
    private String footerSignature = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AuthManager authManager = AuthManager.getInstance(this);
        AuthManager.User user = authManager.requireAuthenticated(this);
        if (user == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_document_preview);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.doc_preview_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        AuthManager.MobilityProfile profile = authManager.getCurrentMobilityProfile();
        String fullName = user.fullName;
        String nationality = profile != null ? profile.nationality : "Tunisie";
        String country = profile != null ? profile.destinationCountry : "France";
        String city = profile != null ? profile.targetCity : "Paris";
        String education = profile != null ? profile.educationLevel : "Master's Degree";
        String arrival = profile != null ? profile.arrivalDate : "September 1, 2026";
        String budget = profile != null ? (profile.currencySymbol + profile.monthlyBudget + "/mois") : "€1,200/mois";

        String docId = getIntent().getStringExtra("docId");
        String docTypeStr = getIntent().getStringExtra("docType");
        AuthManager.VisaDocument doc = docId != null ? authManager.getDocumentById(docId) : null;

        boolean isMotivation = "LETTRE_MOTIVATION".equals(docTypeStr)
                || (doc != null && doc.type == AuthManager.DocumentType.LETTRE_MOTIVATION);

        if (doc != null) {
            docCode = doc.documentCode;
            docFilename = doc.fileUrl != null ? doc.fileUrl : (isMotivation ? "Lettre_Motivation.pdf" : "Attestation_Hebergement.pdf");
        } else {
            String extraCode = getIntent().getStringExtra("docCode");
            if (extraCode != null && !extraCode.isEmpty()) docCode = extraCode;
            docFilename = isMotivation ? "Lettre_de_Motivation_" + docCode + ".pdf" : "Attestation_Hebergement_" + docCode + ".pdf";
        }

        portalHeader = "DOCUMENT OFFICIEL\nVAYASLI MOBILITY PORTAL " + country.toUpperCase(Locale.ROOT);

        String extraHousingTitle = getIntent().getStringExtra("housingTitle");
        String extraHousingAddr = getIntent().getStringExtra("housingAddress");

        if (isMotivation) {
            docHeading = "Lettre de\nMotivation Visa";
            paragraph1 = "Objet : Demande de visa de mobilité internationale (" + education + " à " + city + ", " + country + ").\n\n"
                    + "Madame, Monsieur le Consul,\n"
                    + "Je soussigné(e) " + fullName + ", de nationalité " + nationality + ", souhaite vous présenter ma candidature pour un séjour d'études/mobilité en " + country + " à compter du " + arrival + ".";
            paragraph2 = "Mon projet académique et professionnel (« " + education + " » à " + city + ") s'inscrit dans la continuité de mon parcours. "
                    + "Je dispose d'un budget mensuel planifié de " + budget + " ainsi que d'un hébergement certifié Visa-Ready via la plateforme Vayasli.\n\n"
                    + "Je vous prie d'agréer, Madame, Monsieur, l'expression de mes salutations distinguées.";
            footerSignature = "Généré automatiquement par Vayasli • Réf. " + docCode + " • Candidat : " + fullName;
        } else {
            docHeading = "Attestation\nd'Hébergement";
            String residenceDesc = (extraHousingTitle != null && !extraHousingTitle.isEmpty())
                    ? "« " + extraHousingTitle + " » situé au " + (extraHousingAddr != null ? extraHousingAddr : city)
                    : "un logement certifié Visa-Ready à " + city + ", " + country;
            paragraph1 = "Je soussigné(e), Administration Vayasli Housing Partner, certifie mettre à disposition " + residenceDesc + ", conforme aux exigences consulaires.";
            paragraph2 = "Certifie sur l'honneur héberger à compter du " + arrival + " M./Mme " + fullName
                    + ", de nationalité " + nationality + ", dans le cadre de son programme « " + education + " » à " + city + " (" + country + ").\n\n"
                    + "Cette attestation officielle est délivrée pour servir et valoir ce que de droit auprès des autorités consulaires.";
            footerSignature = "Document certifié Vayasli • Réf. " + docCode + " • Budget vérifié : " + budget;
        }

        ((TextView) findViewById(R.id.tv_doc_code)).setText("DOCUMENT ID: " + docCode);
        ((TextView) findViewById(R.id.tv_doc_filename)).setText(docFilename);
        ((TextView) findViewById(R.id.tv_doc_portal_header)).setText(portalHeader);
        ((TextView) findViewById(R.id.tv_doc_heading)).setText(docHeading);
        ((TextView) findViewById(R.id.tv_doc_body_1)).setText(paragraph1);
        ((TextView) findViewById(R.id.tv_doc_body_2)).setText(paragraph2);
        ((TextView) findViewById(R.id.tv_doc_footer_signature)).setText(footerSignature);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_more).setOnClickListener(v ->
                Toast.makeText(this, "ID Officiel : " + docCode, Toast.LENGTH_SHORT).show());

        findViewById(R.id.btn_print).setOnClickListener(v -> printOfficialPdf());
        findViewById(R.id.btn_download).setOnClickListener(v -> downloadOfficialPdf());

        findViewById(R.id.nav_docs).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));
        findViewById(R.id.nav_explore).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));
        findViewById(R.id.nav_chat).setOnClickListener(v ->
                startActivity(new Intent(this, MessagesActivity.class)));
        findViewById(R.id.nav_jobs).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));
        findViewById(R.id.nav_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    private PdfDocument buildPdfDocument() {
        PdfDocument pdf = new PdfDocument();
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create(); // A4 72dpi
        PdfDocument.Page page = pdf.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        // White background
        canvas.drawColor(Color.WHITE);

        // Subtle diagonal watermark "VALIDE"
        Paint wmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        wmPaint.setColor(Color.argb(18, 15, 35, 66));
        wmPaint.setTextSize(110f);
        wmPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.save();
        canvas.rotate(-32f, 297f, 421f);
        canvas.drawText("VALIDE", 110f, 460f, wmPaint);
        canvas.restore();

        // Dark Navy top crest box
        Paint navyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        navyPaint.setColor(Color.parseColor("#0F2342"));
        canvas.drawRoundRect(48f, 48f, 118f, 118f, 14f, 14f, navyPaint);

        Paint crestText = new Paint(Paint.ANTI_ALIAS_FLAG);
        crestText.setColor(Color.WHITE);
        crestText.setTextSize(26f);
        crestText.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("V", 74f, 92f, crestText);

        // Header right text
        Paint metaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        metaPaint.setColor(Color.parseColor("#64748B"));
        metaPaint.setTextSize(11f);
        metaPaint.setTextAlign(Paint.Align.RIGHT);
        metaPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText("DOCUMENT OFFICIEL VAYASLI", 547f, 70f, metaPaint);
        canvas.drawText("DOCUMENT ID : " + docCode, 547f, 88f, metaPaint);

        // Main Heading
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.parseColor("#0F172A"));
        titlePaint.setTextSize(26f);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        canvas.drawText(docHeading.replace("\n", " "), 48f, 175f, titlePaint);

        // Royal Blue divider line
        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setColor(Color.parseColor("#1D4ED8"));
        linePaint.setStrokeWidth(4f);
        canvas.drawLine(48f, 192f, 547f, 192f, linePaint);

        // Body text with word wrapping via StaticLayout
        TextPaint bodyPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(Color.parseColor("#334155"));
        bodyPaint.setTextSize(13.5f);

        String fullBody = paragraph1 + "\n\n" + paragraph2;
        StaticLayout layout = StaticLayout.Builder
                .obtain(fullBody, 0, fullBody.length(), bodyPaint, 499)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f, 1.0f)
                .build();
        canvas.save();
        canvas.translate(48f, 224f);
        layout.draw(canvas);
        canvas.restore();

        // Footer seal
        Paint footerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        footerPaint.setColor(Color.parseColor("#64748B"));
        footerPaint.setTextSize(10.5f);
        canvas.drawLine(48f, 760f, 547f, 760f, footerPaint);
        canvas.drawText(footerSignature, 48f, 784f, footerPaint);

        pdf.finishPage(page);
        return pdf;
    }

    private void downloadOfficialPdf() {
        PdfDocument pdf = buildPdfDocument();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, docFilename);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Vayasli");
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                        pdf.writeTo(out);
                    }
                    Toast.makeText(this, "PDF enregistré dans Téléchargements/Vayasli : " + docFilename, Toast.LENGTH_LONG).show();
                    return;
                }
            }
            File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir != null && !dir.exists()) dir.mkdirs();
            File outFile = new File(dir, docFilename);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                pdf.writeTo(fos);
            }
            Toast.makeText(this, "PDF généré : " + outFile.getName(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Erreur lors de la génération PDF : " + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            pdf.close();
        }
    }

    private void printOfficialPdf() {
        PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (printManager == null) {
            Toast.makeText(this, "Service d'impression indisponible.", Toast.LENGTH_SHORT).show();
            return;
        }
        printManager.print(docFilename, new PrintDocumentAdapter() {
            @Override
            public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                                 CancellationSignal cancellationSignal, LayoutResultCallback callback, Bundle extras) {
                if (cancellationSignal.isCanceled()) {
                    callback.onLayoutCancelled();
                    return;
                }
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(docFilename)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build();
                callback.onLayoutFinished(info, true);
            }

            @Override
            public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                                CancellationSignal cancellationSignal, WriteResultCallback callback) {
                PdfDocument pdf = buildPdfDocument();
                try (FileOutputStream out = new FileOutputStream(destination.getFileDescriptor())) {
                    pdf.writeTo(out);
                    callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                } catch (Exception e) {
                    callback.onWriteFailed(e.getMessage());
                } finally {
                    pdf.close();
                }
            }
        }, null);
    }
}
