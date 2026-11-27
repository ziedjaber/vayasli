package com.example.vayasli;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

/**
 * Admin Document Verification Module (/admin/documents):
 * - Protected by requireAdmin().
 * - Filter candidate uploaded proofs by status: En attente (PENDING_REVIEW), Validés (APPROVED), Rejetés (REJECTED), Tous.
 * - Preview file metadata, Approve (recalculates candidate visaReadinessScore), or Reject with reason.
 */
public class AdminDocumentsActivity extends AppCompatActivity {

    private AuthManager authManager;
    private LinearLayout containerDocs;
    private TextView tvCount;
    private TextView chipPending, chipApproved, chipRejected, chipAll;
    private String activeFilter = "PENDING_REVIEW";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);
        if (authManager.requireAdmin(this) == null) {
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_admin_documents);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.admin_docs_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        containerDocs = findViewById(R.id.container_admin_documents);
        tvCount = findViewById(R.id.tv_admin_docs_count);
        chipPending = findViewById(R.id.chip_doc_pending);
        chipApproved = findViewById(R.id.chip_doc_approved);
        chipRejected = findViewById(R.id.chip_doc_rejected);
        chipAll = findViewById(R.id.chip_doc_all);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        chipPending.setOnClickListener(v -> setFilter("PENDING_REVIEW", 0));
        chipApproved.setOnClickListener(v -> setFilter("APPROVED", 1));
        chipRejected.setOnClickListener(v -> setFilter("REJECTED", 2));
        chipAll.setOnClickListener(v -> setFilter("ALL", 3));

        refreshDocuments();
    }

    private void setFilter(String filter, int selectedIdx) {
        activeFilter = filter;
        TextView[] chips = {chipPending, chipApproved, chipRejected, chipAll};
        int[] inactiveColors = {
                Color.parseColor("#D97706"),
                Color.parseColor("#10B981"),
                Color.parseColor("#DC2626"),
                Color.parseColor("#334155")
        };
        for (int i = 0; i < chips.length; i++) {
            if (i == selectedIdx) {
                chips[i].setBackgroundResource(R.drawable.bg_pill_active);
                chips[i].setTextColor(Color.WHITE);
            } else {
                chips[i].setBackgroundResource(R.drawable.bg_auth_card);
                chips[i].setTextColor(inactiveColors[i]);
            }
        }
        refreshDocuments();
    }

    private void refreshDocuments() {
        List<AuthManager.AdminDocumentItem> items = authManager.adminQueryUploadedDocuments(activeFilter);
        tvCount.setText("DOCUMENTS TROUVÉS (" + items.size() + ")");
        containerDocs.removeAllViews();

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Aucun justificatif dans cette catégorie.");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(14f);
            empty.setPadding(16, 48, 16, 48);
            empty.setGravity(Gravity.CENTER);
            containerDocs.addView(empty);
            return;
        }

        for (AuthManager.AdminDocumentItem item : items) {
            containerDocs.addView(buildAdminDocCard(item));
        }
    }

    private LinearLayout buildAdminDocCard(AuthManager.AdminDocumentItem item) {
        AuthManager.VisaDocument doc = item.document;

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_auth_card);
        int pad = dp(16);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(12);
        card.setLayoutParams(cardLp);

        // Header: Candidate Name + Status Pill
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvCandidate = new TextView(this);
        tvCandidate.setText(item.candidateName);
        tvCandidate.setTextColor(Color.parseColor("#0F172A"));
        tvCandidate.setTextSize(16f);
        tvCandidate.setTypeface(null, Typeface.BOLD);
        tvCandidate.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topRow.addView(tvCandidate);

        TextView tvStatus = new TextView(this);
        tvStatus.setTextSize(10f);
        tvStatus.setTypeface(null, Typeface.BOLD);
        tvStatus.setPadding(dp(10), dp(4), dp(10), dp(4));
        if (doc.status == AuthManager.DocumentStatus.APPROVED) {
            tvStatus.setText("VALIDÉ");
            tvStatus.setBackgroundResource(R.drawable.bg_badge_green_soft);
            tvStatus.setTextColor(Color.parseColor("#059669"));
        } else if (doc.status == AuthManager.DocumentStatus.REJECTED) {
            tvStatus.setText("REJETÉ");
            tvStatus.setBackgroundResource(R.drawable.bg_error_banner);
            tvStatus.setTextColor(Color.parseColor("#DC2626"));
        } else {
            tvStatus.setText("EN ATTENTE");
            tvStatus.setBackgroundResource(R.drawable.bg_icon_amber);
            tvStatus.setTextColor(Color.parseColor("#D97706"));
        }
        topRow.addView(tvStatus);
        card.addView(topRow);

        // Metadata: Destination + Doc Type + File Name
        TextView tvMeta = new TextView(this);
        String meta = "Destination : " + item.destinationCountry + " (" + item.targetCity + ")\n"
                + "Type : " + doc.title + " • Réf. " + doc.documentCode + "\n"
                + "Fichier : " + (doc.fileUrl != null ? doc.fileUrl : "justificatif.pdf") + " • " + doc.updatedAt;
        if (doc.status == AuthManager.DocumentStatus.REJECTED && doc.rejectionReason != null) {
            meta += "\nMotif du refus : " + doc.rejectionReason;
        }
        tvMeta.setText(meta);
        tvMeta.setTextColor(Color.parseColor("#64748B"));
        tvMeta.setTextSize(12.5f);
        tvMeta.setPadding(0, dp(8), 0, dp(12));
        card.addView(tvMeta);

        // Action Buttons Row: Prévisualiser | Approuver | Rejeter
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView btnPreview = makeBtn("Prévisualiser", "#1D4ED8", R.drawable.bg_input_box);
        btnPreview.setOnClickListener(v -> showFilePreviewDialog(item));
        actions.addView(btnPreview);

        TextView btnApprove = makeBtn("Approuver", "#059669", R.drawable.bg_badge_green_soft);
        ((LinearLayout.LayoutParams) btnApprove.getLayoutParams()).leftMargin = dp(8);
        btnApprove.setOnClickListener(v -> {
            AuthManager.AuthResult res = authManager.adminReviewDocument(doc.id, true, null);
            if (res.success) {
                Toast.makeText(this, "Document approuvé ! Score Visa Readiness recalculé.", Toast.LENGTH_SHORT).show();
                refreshDocuments();
            } else {
                Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
            }
        });
        actions.addView(btnApprove);

        TextView btnReject = makeBtn("Rejeter", "#DC2626", R.drawable.bg_error_banner);
        ((LinearLayout.LayoutParams) btnReject.getLayoutParams()).leftMargin = dp(8);
        btnReject.setOnClickListener(v -> showRejectDialog(item));
        actions.addView(btnReject);

        card.addView(actions);
        return card;
    }

    private TextView makeBtn(String text, String colorHex, int bgRes) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setTextSize(12f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(bgRes);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
        return tv;
    }

    private void showFilePreviewDialog(AuthManager.AdminDocumentItem item) {
        AuthManager.VisaDocument doc = item.document;
        new AlertDialog.Builder(this)
                .setTitle("Aperçu — " + doc.title)
                .setMessage("Candidat : " + item.candidateName + " (" + item.candidateEmail + ")\n"
                        + "Destination : " + item.destinationCountry + " • " + item.targetCity + "\n"
                        + "Référence : " + doc.documentCode + "\n"
                        + "Fichier soumis : " + doc.fileUrl + "\n"
                        + "Dernière mise à jour : " + doc.updatedAt)
                .setPositiveButton("Approuver", (d, w) -> {
                    authManager.adminReviewDocument(doc.id, true, null);
                    Toast.makeText(this, "Document validé !", Toast.LENGTH_SHORT).show();
                    refreshDocuments();
                })
                .setNegativeButton("Fermer", null)
                .show();
    }

    private void showRejectDialog(AuthManager.AdminDocumentItem item) {
        EditText etReason = new EditText(this);
        etReason.setHint("Ex: Document expiré, image floue, nom illisible...");
        int pad = dp(20);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, dp(8), pad, 0);
        box.addView(etReason, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Rejeter : " + item.document.title)
                .setMessage("Indiquez le motif du refus qui sera affiché au candidat " + item.candidateName + " :")
                .setView(box)
                .setPositiveButton("Confirmer le refus", (d, w) -> {
                    String reason = etReason.getText().toString().trim();
                    AuthManager.AuthResult res = authManager.adminReviewDocument(item.document.id, false, reason);
                    if (!res.success) {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Document rejeté et candidat notifié.", Toast.LENGTH_SHORT).show();
                        refreshDocuments();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
