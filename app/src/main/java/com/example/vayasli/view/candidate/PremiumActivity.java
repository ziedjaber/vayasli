package com.example.vayasli.view.candidate;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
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

import com.example.vayasli.R;
import com.example.vayasli.model.User;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.util.CandidateNavHelper;
import com.example.vayasli.util.StripePaymentManager;

/**
 * Gestion de l'abonnement Premium & paiement Stripe (Mode Test).
 * Masque le bouton Stripe et affiche un bandeau vert si l'utilisateur est déjà abonné.
 */
public class PremiumActivity extends AppCompatActivity {

    private AuthManager gestionAuth;
    private TextView choixMensuel, choixAnnuel, txtPrix, txtBandeauPremiumActif;
    private View btnPayerStripe;
    private boolean formuleAnnuelle = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gestionAuth = AuthManager.getInstance(this);
        if (gestionAuth.exigerCandidat(this) == null) return;

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_premium);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.premium_root), (v, insets) -> {
            Insets barres = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barres.left, barres.top, barres.right, barres.bottom);
            return insets;
        });

        choixMensuel = findViewById(R.id.toggle_monthly);
        choixAnnuel = findViewById(R.id.toggle_annual);
        txtPrix = findViewById(R.id.tv_premium_price);
        btnPayerStripe = findViewById(R.id.btn_subscribe_premium);
        txtBandeauPremiumActif = findViewById(R.id.tv_premium_active_banner);

        choixMensuel.setOnClickListener(v -> choisirFormule(false));
        choixAnnuel.setOnClickListener(v -> choisirFormule(true));
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnPayerStripe.setOnClickListener(v -> afficherPaiementStripe());

        // Vérification du statut Premium pour masquer ou afficher le bouton Stripe
        actualiserStatutPremium();

        CandidateNavHelper.configurer(this, CandidateNavHelper.ONGLET_PROFIL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        actualiserStatutPremium();
    }

    // Met à jour l'interface selon user.estPremium() en base SQLite
    private void actualiserStatutPremium() {
        User utilisateur = gestionAuth.getUtilisateurConnecte();
        boolean estPremium = utilisateur != null && utilisateur.estPremium();
        if (estPremium) {
            btnPayerStripe.setVisibility(View.GONE);
            txtBandeauPremiumActif.setVisibility(View.VISIBLE);
        } else {
            btnPayerStripe.setVisibility(View.VISIBLE);
            txtBandeauPremiumActif.setVisibility(View.GONE);
        }
    }

    private void choisirFormule(boolean annuelle) {
        formuleAnnuelle = annuelle;
        int primaire = ContextCompat.getColor(this, R.color.primary);
        int discret = ContextCompat.getColor(this, R.color.text_slate_600);

        choixAnnuel.setBackground(annuelle ? ContextCompat.getDrawable(this, R.drawable.bg_card_white) : null);
        choixAnnuel.setTextColor(annuelle ? primaire : discret);
        choixMensuel.setBackground(annuelle ? null : ContextCompat.getDrawable(this, R.drawable.bg_card_white));
        choixMensuel.setTextColor(annuelle ? discret : primaire);
        txtPrix.setText(annuelle ? "14,99€" : "18,99€");
    }

    private void afficherPaiementStripe() {
        int montantCentimes = formuleAnnuelle ? 1499 : 1899;
        String libellePrix = formuleAnnuelle ? "14,99 € (Annuel)" : "18,99 € (Mensuel)";

        int marge = Math.round(18 * getResources().getDisplayMetrics().density);
        LinearLayout formulaire = new LinearLayout(this);
        formulaire.setOrientation(LinearLayout.VERTICAL);
        formulaire.setPadding(marge, marge, marge, marge);

        TextView info = new TextView(this);
        info.setText("Paiement sécurisé Stripe (Mode Test)\nMontant : " + libellePrix);
        info.setTextSize(13f);
        formulaire.addView(info);

        EditText champCarte = new EditText(this);
        champCarte.setHint("Numéro de carte");
        champCarte.setText("4242 4242 4242 4242");
        champCarte.setInputType(InputType.TYPE_CLASS_NUMBER);
        formulaire.addView(champCarte);

        EditText champExp = new EditText(this);
        champExp.setHint("Expiration (MM/AA)");
        champExp.setText("12/28");
        formulaire.addView(champExp);

        EditText champCvc = new EditText(this);
        champCvc.setHint("Code CVC");
        champCvc.setText("424");
        champCvc.setInputType(InputType.TYPE_CLASS_NUMBER);
        formulaire.addView(champCvc);

        new AlertDialog.Builder(this)
                .setTitle("Paiement Stripe (Mode Test)")
                .setView(formulaire)
                .setPositiveButton("Payer " + (formuleAnnuelle ? "14,99 €" : "18,99 €"), (d, w) -> {
                    String chiffres = champCarte.getText().toString().replaceAll("\\s+", "");
                    if (chiffres.length() < 12) {
                        Toast.makeText(this, "Numéro de carte invalide.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    executerPaiementStripe(montantCentimes, "Vayasli Premium - " + libellePrix);
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    // Exécute le paiement test Stripe et active estPremium = 1 dans SQLite
    private void executerPaiementStripe(int montantCentimes, String description) {
        AlertDialog chargement = new AlertDialog.Builder(this)
                .setTitle("Traitement Stripe...")
                .setMessage("Validation du paiement en Mode Test...")
                .setCancelable(false)
                .show();

        User actuel = gestionAuth.getUtilisateurConnecte();
        String email = actuel != null ? actuel.email : "";

        StripePaymentManager.payerAvecCarteTest(montantCentimes, description, email, new StripePaymentManager.EcouteurPaiement() {
            @Override
            public void surSucces(String idPaiement, String statut) {
                if (chargement.isShowing()) chargement.dismiss();
                gestionAuth.activerPremiumUtilisateurConnecte();
                Toast.makeText(PremiumActivity.this, "Paiement réussi ! Vous êtes maintenant membre Premium.", Toast.LENGTH_LONG).show();
                actualiserStatutPremium();
            }

            @Override
            public void surErreur(String message) {
                if (chargement.isShowing()) chargement.dismiss();
                Toast.makeText(PremiumActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
