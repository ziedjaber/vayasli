package com.example.vayasli;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

public class VisaDocumentsActivity extends AppCompatActivity {

    private AuthManager authManager;
    private TextView tvReadinessSub, tvReadinessRing, tvStepFinancial, tvDoc1Date, tvDoc2Date;
    private ProgressBar pbReadiness;
    private ImageView icStepFinancial;
    private VisaDocument docAttestation, docMotivation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireCandidate(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_visa_documents);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.visa_docs_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvReadinessSub = findViewById(R.id.tv_docs_readiness_sub);
        tvReadinessRing = findViewById(R.id.tv_docs_readiness_ring);
        pbReadiness = findViewById(R.id.pb_docs_readiness);
        icStepFinancial = findViewById(R.id.ic_docs_step_financial);
        tvStepFinancial = findViewById(R.id.tv_docs_step_financial);
        tvDoc1Date = findViewById(R.id.tv_doc1_date);
        tvDoc2Date = findViewById(R.id.tv_doc2_date);

        refreshDocuments();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ImageView btnAv = findViewById(R.id.btn_avatar);
        ProfileAvatarHelper.loadAvatar(btnAv, authManager.getCurrentUser());
        btnAv.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.btn_regenerate_all_docs).setOnClickListener(v -> {
            docAttestation = authManager.documents().generateOfficialDocument(VisaDocument.Type.ATTESTATION_LOGEMENT);
            docMotivation = authManager.documents().generateOfficialDocument(VisaDocument.Type.LETTRE_MOTIVATION);
            refreshDocuments();
            Toast.makeText(this, "Documents officiels régénérés avec votre profil !", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btn_open_doc_1).setOnClickListener(v -> {
            if (docAttestation == null) {
                docAttestation = authManager.documents().generateOfficialDocument(VisaDocument.Type.ATTESTATION_LOGEMENT);
            }
            openPreview(docAttestation);
        });

        findViewById(R.id.btn_open_doc_2).setOnClickListener(v -> {
            if (docMotivation == null) {
                docMotivation = authManager.documents().generateOfficialDocument(VisaDocument.Type.LETTRE_MOTIVATION);
            }
            openPreview(docMotivation);
        });

        // Barre de navigation unifiée Candidat
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_HOME);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (authManager != null && tvReadinessSub != null) {
            refreshDocuments();
        }
    }

    private void refreshDocuments() {
        List<VisaDocument> docs = authManager.documents().getCandidateDocuments();
        MobilityProfile profile = authManager.mobility().getCurrentMobilityProfile();
        int score = profile != null ? profile.visaReadinessScore : 20;

        pbReadiness.setProgress(score);
        tvReadinessSub.setText(score + "% complété");
        tvReadinessRing.setText(score + "%");

        boolean bankApproved = false;
        for (VisaDocument d : docs) {
            if (d.type == VisaDocument.Type.ATTESTATION_LOGEMENT) {
                docAttestation = d;
            } else if (d.type == VisaDocument.Type.LETTRE_MOTIVATION) {
                docMotivation = d;
            } else if (d.type == VisaDocument.Type.BANK_STATEMENT && d.status == VisaDocument.Status.APPROVED) {
                bankApproved = true;
            }
        }

        if (bankApproved) {
            icStepFinancial.setImageResource(R.drawable.ic_check_circle);
            icStepFinancial.setColorFilter(ContextCompat.getColor(this, R.color.primary));
            tvStepFinancial.setText("Financial resources proof verified");
            tvStepFinancial.setTextColor(Color.parseColor("#334155"));
        } else {
            icStepFinancial.setImageResource(R.drawable.ic_radio_unchecked);
            icStepFinancial.clearColorFilter();
            tvStepFinancial.setText("Financial resources proof needed");
            tvStepFinancial.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        }

        if (docAttestation != null) {
            tvDoc1Date.setText("Updated " + docAttestation.updatedAt + " • " + docAttestation.documentCode);
        }
        if (docMotivation != null) {
            tvDoc2Date.setText("Updated " + docMotivation.updatedAt + " • " + docMotivation.documentCode);
        }
    }

    private void openPreview(VisaDocument doc) {
        Intent intent = new Intent(this, DocumentPreviewActivity.class);
        if (doc != null) {
            intent.putExtra("docId", doc.id);
            intent.putExtra("docType", doc.type.name());
            intent.putExtra("docCode", doc.documentCode);
        }
        startActivity(intent);
    }
}
