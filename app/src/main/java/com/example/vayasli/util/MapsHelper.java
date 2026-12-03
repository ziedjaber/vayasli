package com.example.vayasli.util;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import java.util.Locale;

/**
 * Ouvre directement une coordonnée GPS (latitude, longitude) dans Google Maps
 * avec repli automatique vers le navigateur si l'application Maps n'est pas installée.
 */
public final class MapsHelper {

    private MapsHelper() {
    }

    // Ouvre Google Maps sur les coordonnées du bien, avec repli navigateur si l'app Maps est absente
    public static void ouvrirDansGoogleMaps(Context contexte, double lat, double lng, String libelle) {
        String libelleSur = (libelle != null && !libelle.trim().isEmpty()) ? libelle.trim() : "Vayasli";
        String uriGeo = String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                lat, lng, lat, lng, Uri.encode(libelleSur));
        Intent intentCarte = new Intent(Intent.ACTION_VIEW, Uri.parse(uriGeo));
        intentCarte.setPackage("com.google.android.apps.maps");
        try {
            contexte.startActivity(intentCarte);
        } catch (Exception e) {
            String urlWeb = String.format(Locale.US,
                    "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", lat, lng);
            try {
                contexte.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(urlWeb)));
            } catch (Exception ex) {
                Toast.makeText(contexte, "Lieu : " + libelleSur + " (" + lat + ", " + lng + ")", Toast.LENGTH_LONG).show();
            }
        }
    }
}
