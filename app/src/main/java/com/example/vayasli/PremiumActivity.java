package com.example.vayasli;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class PremiumActivity extends AppCompatActivity {

    private AuthManager authManager;
    private TextView toggleMonthly, toggleAnnual, tvPrice;
    private boolean isAnnual = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = AuthManager.getInstance(this);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_premium);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.premium_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        toggleMonthly = findViewById(R.id.toggle_monthly);
        toggleAnnual = findViewById(R.id.toggle_annual);
        tvPrice = findViewById(R.id.tv_premium_price);

        toggleMonthly.setOnClickListener(v -> selectBilling(false));
        toggleAnnual.setOnClickListener(v -> selectBilling(true));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        findViewById(R.id.btn_subscribe_premium).setOnClickListener(v -> showStripeCheckoutDialog());

        // Barre de navigation unifiée Candidat
        CandidateNavHelper.setup(this, CandidateNavHelper.TAB_PROFILE);
    }

    private void selectBilling(boolean annual) {
        isAnnual = annual;
        int primary = ContextCompat.getColor(this, R.color.primary);
        int muted = ContextCompat.getColor(this, R.color.text_slate_600);

        if (annual) {
            toggleAnnual.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_card_white));
            toggleAnnual.setTextColor(primary);
            toggleMonthly.setBackground(null);
            toggleMonthly.setTextColor(muted);
            tvPrice.setText("14,99€");
        } else {
            toggleMonthly.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_card_white));
            toggleMonthly.setTextColor(primary);
            toggleAnnual.setBackground(null);
            toggleAnnual.setTextColor(muted);
            tvPrice.setText("18,99€");
        }
    }

    private void showStripeCheckoutDialog() {
        int amountCents = isAnnual ? 1499 : 1899;
        String priceLabel = isAnnual ? "14,99 € (Abonnement Annuel)" : "18,99 € (Abonnement Mensuel)";

        int pad = Math.round(18 * getResources().getDisplayMetrics().density);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(pad, pad, pad, pad);

        TextView info = new TextView(this);
        info.setText("Paiement sécurisé Stripe — Mode Test\nMontant : " + priceLabel + "\nCarte test Visa pré-remplie :");
        info.setTextSize(13f);
        form.addView(info);

        EditText etCard = new EditText(this);
        etCard.setHint("Numéro de carte");
        etCard.setText("4242 4242 4242 4242");
        etCard.setInputType(InputType.TYPE_CLASS_NUMBER);
        form.addView(etCard);

        EditText etExp = new EditText(this);
        etExp.setHint("Expiration (MM/AA)");
        etExp.setText("12/28");
        form.addView(etExp);

        EditText etCvc = new EditText(this);
        etCvc.setHint("CVC");
        etCvc.setText("424");
        etCvc.setInputType(InputType.TYPE_CLASS_NUMBER);
        form.addView(etCvc);

        new AlertDialog.Builder(this)
                .setTitle("Paiement Stripe (Test Mode)")
                .setView(form)
                .setPositiveButton("Payer " + (isAnnual ? "14,99 €" : "18,99 €"), (d, w) -> {
                    String cardDigits = etCard.getText().toString().replaceAll("\\s+", "");
                    if (cardDigits.length() < 12) {
                        Toast.makeText(this, "Numéro de carte invalide.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    processStripePayment(amountCents, "Vayasli Premium - " + priceLabel);
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void processStripePayment(int amountCents, String description) {
        AlertDialog loading = new AlertDialog.Builder(this)
                .setTitle("Traitement Stripe...")
                .setMessage("Connexion à l'API Stripe Mode Test en cours...")
                .setCancelable(false)
                .show();

        User current = authManager.getCurrentUser();
        String email = current != null ? current.email : "";

        StripePaymentManager.payWithTestCard(amountCents, description, email, new StripePaymentManager.Callback() {
            @Override
            public void onSuccess(String paymentIntentId, String status) {
                if (loading.isShowing()) loading.dismiss();
                authManager.upgradeCurrentUserToPremium();
                new AlertDialog.Builder(PremiumActivity.this)
                        .setTitle("✓ Paiement Stripe réussi !")
                        .setMessage("Votre abonnement Vayasli Premium est activé.\n\nTransaction Stripe : " + paymentIntentId + "\nStatut : " + status + "\nMode : TEST")
                        .setPositiveButton("Retour au profil", (d, w) -> {
                            startActivity(new Intent(PremiumActivity.this, ProfileActivity.class));
                            finish();
                        })
                        .setCancelable(false)
                        .show();
            }

            @Override
            public void onError(String message) {
                if (loading.isShowing()) loading.dismiss();
                Toast.makeText(PremiumActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
