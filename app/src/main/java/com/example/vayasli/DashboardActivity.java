package com.example.vayasli;

import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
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
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class DashboardActivity extends AppCompatActivity {

    private AuthManager authManager;
    private TextView tvUsername, tvReadinessPct, tvReadinessRing, tvNextStep;
    private ProgressBar pbReadiness;
    private LinearLayout checklistContainer;

    private VisaDocument.Type pendingUploadType = VisaDocument.Type.BANK_STATEMENT;
    private VisaDocument nextActionDoc;

    private final ActivityResultLauncher<String[]> filePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && pendingUploadType != null) {
                    String displayName = resolveFileName(uri);
                    String storedPath = copyUriToLocalUploads(uri, displayName);
                    AuthResult res = authManager.documents().uploadProofDocument(pendingUploadType, storedPath);
                    if (res.success) {
                        Toast.makeText(this, "Fichier envoyé pour vérification admin : " + displayName, Toast.LENGTH_LONG).show();
                        refreshDashboardData();
                    } else {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);

        User user = authManager.requireAuthenticated(this);
        if (user == null) {
            return;
        }
        if (user.role == User.Role.ADMIN) {
            startActivity(new Intent(this, AdminDashboardActivity.class));
            finish();
            return;
        }
        if (!user.onboardingCompleted) {
            startActivity(new Intent(this, OnboardingStep1Activity.class));
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_dashboard);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.dashboard_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvUsername = findViewById(R.id.tv_dashboard_username);
        tvReadinessPct = findViewById(R.id.tv_dashboard_readiness_pct);
        tvReadinessRing = findViewById(R.id.tv_dashboard_readiness_ring);
        tvNextStep = findViewById(R.id.tv_dashboard_next_step);
        pbReadiness = findViewById(R.id.pb_dashboard_readiness);
        checklistContainer = findViewById(R.id.container_dashboard_checklist);

        refreshDashboardData();

        findViewById(R.id.btn_avatar).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        findViewById(R.id.btn_upload_now).setOnClickListener(v -> {
            if (nextActionDoc != null) {
                showUploadModal(nextActionDoc);
            } else {
                startActivity(new Intent(this, VisaDocumentsActivity.class));
            }
        });

        findViewById(R.id.btn_see_all_tasks).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));

        findViewById(R.id.qa_item_housing).setOnClickListener(v ->
                startActivity(new Intent(this, HousingActivity.class)));

        findViewById(R.id.qa_item_jobs).setOnClickListener(v ->
                startActivity(new Intent(this, JobsActivity.class)));

        findViewById(R.id.qa_item_docs).setOnClickListener(v ->
                startActivity(new Intent(this, VisaDocumentsActivity.class)));

        findViewById(R.id.qa_item_messages).setOnClickListener(v ->
                startActivity(new Intent(this, MessagesActivity.class)));

        // Barre de navigation unifiée Candidat
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_HOME);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tvUsername != null) {
            refreshDashboardData();
        }
    }

    private void refreshDashboardData() {
        User user = authManager.getCurrentUser();
        if (user == null) return;
        tvUsername.setText(user.fullName);
        ProfileAvatarHelper.loadAvatar(findViewById(R.id.btn_avatar), user);

        List<VisaDocument> allDocs = authManager.documents().getCandidateDocuments();
        List<VisaDocument> proofDocs = new ArrayList<>();
        nextActionDoc = null;

        for (VisaDocument doc : allDocs) {
            if (doc.category == VisaDocument.Category.UPLOADED_PROOF) {
                proofDocs.add(doc);
                if (nextActionDoc == null && (doc.status == VisaDocument.Status.REJECTED
                        || doc.status == VisaDocument.Status.MISSING)) {
                    nextActionDoc = doc;
                }
            }
        }
        if (nextActionDoc == null) {
            for (VisaDocument doc : proofDocs) {
                if (doc.status == VisaDocument.Status.PENDING_REVIEW) {
                    nextActionDoc = doc;
                    break;
                }
            }
        }

        MobilityProfile profile = authManager.mobility().getCurrentMobilityProfile();
        int score = profile != null ? profile.visaReadinessScore : 20;
        pbReadiness.setProgress(score);
        tvReadinessPct.setText(score + "% complété");
        tvReadinessRing.setText(score + "%");

        if (nextActionDoc != null) {
            if (nextActionDoc.status == VisaDocument.Status.REJECTED) {
                tvNextStep.setText("Renvoyer : " + nextActionDoc.title);
            } else if (nextActionDoc.status == VisaDocument.Status.PENDING_REVIEW) {
                tvNextStep.setText(nextActionDoc.title + " en attente de validation admin");
            } else {
                tvNextStep.setText("Envoyer " + nextActionDoc.title + " pour vérification");
            }
        } else {
            tvNextStep.setText("Tous les justificatifs visa sont approuvés !");
        }

        checklistContainer.removeAllViews();
        for (VisaDocument doc : proofDocs) {
            checklistContainer.addView(buildChecklistCard(doc));
        }
    }

    private LinearLayout buildChecklistCard(VisaDocument doc) {
        int p16 = dp(16);
        int p10 = dp(10);
        int p12 = dp(12);
        int iconSize = dp(24);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(doc.status == VisaDocument.Status.REJECTED
                ? R.drawable.bg_error_banner : R.drawable.bg_card_white);
        card.setPadding(p16, p16, p16, p16);
        card.setClickable(true);
        card.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = p10;
        card.setLayoutParams(lp);

        // Left status icon
        ImageView icon = new ImageView(this);
        icon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        if (doc.status == VisaDocument.Status.APPROVED) {
            icon.setImageResource(R.drawable.ic_check_circle);
            icon.setColorFilter(Color.parseColor("#10B981"));
        } else if (doc.status == VisaDocument.Status.PENDING_REVIEW) {
            icon.setImageResource(R.drawable.ic_info);
            icon.setColorFilter(Color.parseColor("#F59E0B"));
        } else if (doc.status == VisaDocument.Status.REJECTED) {
            icon.setImageResource(R.drawable.ic_info);
            icon.setColorFilter(Color.parseColor("#DC2626"));
        } else {
            icon.setImageResource(R.drawable.ic_radio_unchecked);
            icon.setColorFilter(Color.parseColor("#1D4ED8"));
        }
        card.addView(icon);

        // Middle Title + Status Subtitle
        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(p12);
        textCol.setLayoutParams(tlp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(doc.title);
        tvTitle.setTextSize(14f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(ContextCompat.getColor(this, R.color.text_slate_900));
        textCol.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setTextSize(12f);
        if (doc.status == VisaDocument.Status.APPROVED) {
            tvSub.setText("Vérifié • " + doc.updatedAt);
            tvSub.setTextColor(Color.parseColor("#10B981"));
        } else if (doc.status == VisaDocument.Status.PENDING_REVIEW) {
            tvSub.setText("En cours de vérification par l'admin");
            tvSub.setTextColor(Color.parseColor("#D97706"));
        } else if (doc.status == VisaDocument.Status.REJECTED) {
            String reason = (doc.rejectionReason != null && !doc.rejectionReason.isEmpty())
                    ? doc.rejectionReason : "Document illisible ou expiré";
            tvSub.setText("Rejeté : " + reason);
            tvSub.setTextColor(Color.parseColor("#DC2626"));
        } else {
            tvSub.setText("En attente d'envoi");
            tvSub.setTextColor(ContextCompat.getColor(this, R.color.text_slate_500));
        }
        textCol.addView(tvSub);
        card.addView(textCol);

        // Right Action (Re-upload badge for REJECTED, chevron for MISSING)
        if (doc.status == VisaDocument.Status.REJECTED) {
            TextView btnReupload = new TextView(this);
            btnReupload.setText("Ré-uploader");
            btnReupload.setTextColor(Color.WHITE);
            btnReupload.setTextSize(11f);
            btnReupload.setTypeface(null, Typeface.BOLD);
            btnReupload.setBackgroundResource(R.drawable.bg_pill_active);
            btnReupload.setPadding(dp(10), dp(6), dp(10), dp(6));
            btnReupload.setOnClickListener(v -> showUploadModal(doc));
            card.addView(btnReupload);
        } else if (doc.status == VisaDocument.Status.MISSING) {
            ImageView chevron = new ImageView(this);
            chevron.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(20)));
            chevron.setImageResource(R.drawable.ic_chevron_right);
            card.addView(chevron);
        }

        card.setOnClickListener(v -> {
            if (doc.status == VisaDocument.Status.MISSING || doc.status == VisaDocument.Status.REJECTED) {
                showUploadModal(doc);
            } else if (doc.status == VisaDocument.Status.PENDING_REVIEW) {
                Toast.makeText(this, doc.title + " (" + doc.fileUrl + ") est en attente de validation admin.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, doc.title + " déjà approuvé (" + doc.documentCode + ")", Toast.LENGTH_SHORT).show();
            }
        });

        return card;
    }

    private void showUploadModal(VisaDocument doc) {
        pendingUploadType = doc.type;
        String sampleFile = doc.type.name().toLowerCase() + "_candidat.pdf";
        new AlertDialog.Builder(this)
                .setTitle("Téléverser : " + doc.title)
                .setMessage("Choisissez un justificatif (PDF, JPG ou PNG) depuis votre appareil. Il passera en statut « En cours de vérification par l'admin ».")
                .setPositiveButton("Choisir un fichier", (d, w) ->
                        filePickerLauncher.launch(new String[]{"application/pdf", "image/jpeg", "image/png"}))
                .setNeutralButton("Simuler upload (" + sampleFile + ")", (d, w) -> {
                    AuthResult res = authManager.documents().uploadProofDocument(doc.type, sampleFile);
                    if (res.success) {
                        Toast.makeText(this, "Justificatif envoyé à l'administrateur !", Toast.LENGTH_SHORT).show();
                        refreshDashboardData();
                    } else {
                        Toast.makeText(this, res.errorMessage, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void showQuickActionModal() {
        String[] actions = {
                "Téléverser un justificatif visa (PDF / Image)",
                "Générer ou ouvrir mes PDF officiels"
        };
        new AlertDialog.Builder(this)
                .setTitle("Action rapide — Documents Visa")
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        if (nextActionDoc != null) {
                            showUploadModal(nextActionDoc);
                        } else {
                            Toast.makeText(this, "Tous vos justificatifs sont déjà soumis !", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        startActivity(new Intent(this, VisaDocumentsActivity.class));
                    }
                })
                .show();
    }

    private String copyUriToLocalUploads(Uri uri, String displayName) {
        try {
            File uploadsDir = new File(getFilesDir(), "uploads");
            if (!uploadsDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                uploadsDir.mkdirs();
            }
            String safeName = displayName.replaceAll("[^a-zA-Z0-9._-]", "_");
            File dest = new File(uploadsDir, System.currentTimeMillis() + "_" + safeName);
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(dest)) {
                if (in == null) return displayName;
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
            }
            return dest.getAbsolutePath();
        } catch (Exception e) {
            return displayName;
        }
    }

    private String resolveFileName(Uri uri) {
        String result = uri.getLastPathSegment();
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    result = cursor.getString(idx);
                }
            }
        } catch (Exception ignored) {
        }
        return (result != null && !result.trim().isEmpty()) ? result : "document_justificatif.pdf";
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
