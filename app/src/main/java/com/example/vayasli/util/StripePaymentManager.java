package com.example.vayasli.util;

import android.os.Handler;
import android.os.Looper;

import com.example.vayasli.BuildConfig;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gestionnaire de paiement Stripe (Mode Test uniquement).
 * Crée et confirme un PaymentIntent via l'API Stripe en arrière-plan sans bloquer l'interface.
 */
public final class StripePaymentManager {

    // Clé lue depuis local.properties via BuildConfig pour ne jamais la publier sur GitHub
    private static final String CLE_SECRETE = BuildConfig.STRIPE_TEST_SECRET_KEY;

    private static final ExecutorService EXECUTEUR = Executors.newSingleThreadExecutor();
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());

    public interface EcouteurPaiement {
        void surSucces(String idPaiement, String statut);
        void surErreur(String message);
    }

    private StripePaymentManager() {
    }

    public static void payerAvecCarteTest(int montantCentimes, String description, String emailClient,
                                          EcouteurPaiement ecouteur) {
        if (CLE_SECRETE == null || CLE_SECRETE.trim().isEmpty()) {
            PRINCIPAL.post(() -> ecouteur.surErreur("Clé Stripe Test manquante dans local.properties."));
            return;
        }
        EXECUTEUR.execute(() -> {
            HttpURLConnection connexion = null;
            try {
                URL url = new URL("https://api.stripe.com/v1/payment_intents");
                connexion = (HttpURLConnection) url.openConnection();
                connexion.setRequestMethod("POST");
                connexion.setConnectTimeout(12000);
                connexion.setReadTimeout(12000);
                connexion.setDoOutput(true);
                connexion.setRequestProperty("Authorization", "Bearer " + CLE_SECRETE);
                connexion.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");

                String corps = "amount=" + montantCentimes
                        + "&currency=eur"
                        + "&confirm=true"
                        + "&payment_method=pm_card_visa"
                        + "&automatic_payment_methods[enabled]=true"
                        + "&automatic_payment_methods[allow_redirects]=never"
                        + "&description=" + URLEncoder.encode(description, "UTF-8")
                        + (emailClient != null && !emailClient.isEmpty()
                        ? "&receipt_email=" + URLEncoder.encode(emailClient, "UTF-8") : "");

                try (OutputStream os = connexion.getOutputStream()) {
                    os.write(corps.getBytes(StandardCharsets.UTF_8));
                }

                int code = connexion.getResponseCode();
                InputStream flux = (code >= 200 && code < 300) ? connexion.getInputStream() : connexion.getErrorStream();
                StringBuilder reponse = new StringBuilder();
                if (flux != null) {
                    try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(flux, StandardCharsets.UTF_8))) {
                        String ligne;
                        while ((ligne = lecteur.readLine()) != null) reponse.append(ligne);
                    }
                }

                JSONObject json = new JSONObject(reponse.toString());
                if (code >= 200 && code < 300) {
                    String idPaiement = json.optString("id", "pi_test_ok");
                    String statut = json.optString("status", "succeeded");
                    PRINCIPAL.post(() -> ecouteur.surSucces(idPaiement, statut));
                } else {
                    JSONObject err = json.optJSONObject("error");
                    String msg = err != null ? err.optString("message", "Erreur Stripe") : "Paiement refusé (" + code + ")";
                    PRINCIPAL.post(() -> ecouteur.surErreur(msg));
                }
            } catch (Exception e) {
                PRINCIPAL.post(() -> ecouteur.surErreur("Erreur réseau Stripe : " + e.getMessage()));
            } finally {
                if (connexion != null) connexion.disconnect();
            }
        });
    }
}
