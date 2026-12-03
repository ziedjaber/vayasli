package com.example.vayasli.view.candidate;

import android.content.Intent;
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

import com.example.vayasli.R;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.VisaDocument;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.CandidateNavHelper;
import com.example.vayasli.util.ProfileAvatarHelper;

import java.util.List;

/**
 * Espace centralisant les documents officiels générés pour le visa
 * (Attestation de logement et Lettre de motivation).
 */
public class VisaDocumentsActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private TextView txtSousTitreScore;
    private TextView txtAnneauScore;
    private ProgressBar barreScore;
    private ImageView iconeEtapeFinanciere;
    private TextView txtEtapeFinanciere;
    private TextView txtDateDoc1;
    private TextView txtDateDoc2;
    private ImageView btnAvatar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerCandidat(this) == null) return;

        setContentView(R.layout.activity_visa_documents);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.visa_docs_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, 0);
            return insets;
        });

        txtSousTitreScore = findViewById(R.id.tv_docs_readiness_sub);
        txtAnneauScore = findViewById(R.id.tv_docs_readiness_ring);
        barreScore = findViewById(R.id.pb_docs_readiness);
        iconeEtapeFinanciere = findViewById(R.id.ic_docs_step_financial);
        txtEtapeFinanciere = findViewById(R.id.tv_docs_step_financial);
        txtDateDoc1 = findViewById(R.id.tv_doc1_date);
        txtDateDoc2 = findViewById(R.id.tv_doc2_date);
        btnAvatar = findViewById(R.id.btn_avatar);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnAvatar.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.btn_regenerate_all_docs).setOnClickListener(v -> {
            gestionAuth.documents().genererDocumentOfficiel(VisaDocument.Type.ATTESTATION_LOGEMENT);
            gestionAuth.documents().genererDocumentOfficiel(VisaDocument.Type.LETTRE_MOTIVATION);
            Toast.makeText(this, "Documents officiels actualisés avec votre profil.", Toast.LENGTH_SHORT).show();
            rafraichirDonnees();
        });

        findViewById(R.id.btn_open_doc_1).setOnClickListener(v -> {
            VisaDocument doc = gestionAuth.documents().genererDocumentOfficiel(VisaDocument.Type.ATTESTATION_LOGEMENT);
            ouvrirApercu(doc);
        });

        findViewById(R.id.btn_open_doc_2).setOnClickListener(v -> {
            VisaDocument doc = gestionAuth.documents().genererDocumentOfficiel(VisaDocument.Type.LETTRE_MOTIVATION);
            ouvrirApercu(doc);
        });

        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_ACCUEIL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gestionAuth.estConnecte()) {
            rafraichirDonnees();
            ProfileAvatarHelper.chargerAvatar(btnAvatar, gestionAuth.getUtilisateurConnecte());
        }
    }

    private void rafraichirDonnees() {
        MobilityProfile profil = gestionAuth.mobilite().getProfilMobiliteActuel();
        int score = profil != null ? profil.scoreVisa : 0;

        txtSousTitreScore.setText(score + "% complété");
        txtAnneauScore.setText(score + "%");
        barreScore.setProgress(score);

        List<VisaDocument> docs = gestionAuth.documents().getDocumentsCandidat();
        boolean financierApprouve = false;
        VisaDocument docAttestation = null;
        VisaDocument docMotivation = null;

        for (VisaDocument doc : docs) {
            if (doc.type == VisaDocument.Type.BANK_STATEMENT && doc.statut == VisaDocument.Status.APPROVED) {
                financierApprouve = true;
            } else if (doc.type == VisaDocument.Type.ATTESTATION_LOGEMENT) {
                docAttestation = doc;
            } else if (doc.type == VisaDocument.Type.LETTRE_MOTIVATION) {
                docMotivation = doc;
            }
        }

        if (financierApprouve) {
            iconeEtapeFinanciere.setImageResource(R.drawable.ic_check_circle);
            iconeEtapeFinanciere.setColorFilter(ContextCompat.getColor(this, R.color.success));
            txtEtapeFinanciere.setText("Justificatif financier vérifié");
            txtEtapeFinanciere.setTextColor(ContextCompat.getColor(this, R.color.success));
        } else {
            iconeEtapeFinanciere.setImageResource(R.drawable.ic_radio_unchecked);
            iconeEtapeFinanciere.setColorFilter(ContextCompat.getColor(this, R.color.text_slate_400));
            txtEtapeFinanciere.setText("Justificatif financier requis");
            txtEtapeFinanciere.setTextColor(ContextCompat.getColor(this, R.color.text_slate_700));
        }

        if (docAttestation != null) {
            txtDateDoc1.setText("Mis à jour le " + docAttestation.dateMiseAJour + " • " + docAttestation.codeDocument);
        }
        if (docMotivation != null) {
            txtDateDoc2.setText("Mis à jour le " + docMotivation.dateMiseAJour + " • " + docMotivation.codeDocument);
        }
    }

    private void ouvrirApercu(VisaDocument doc) {
        Intent intention = new Intent(this, DocumentPreviewActivity.class);
        if (doc != null) {
            intention.putExtra("docId", doc.id);
            intention.putExtra("docType", doc.type.name());
            intention.putExtra("docCode", doc.codeDocument);
        }
        startActivity(intention);
    }
}
