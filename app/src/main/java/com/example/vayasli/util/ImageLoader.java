package com.example.vayasli.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Chargeur d'images léger avec cache mémoire LRU :
 * supporte les fichiers locaux, les ressources ("res:...") et les URLs HTTPS avec image de secours.
 */
public final class ImageLoader {

    private static final ExecutorService EXECUTEUR = Executors.newFixedThreadPool(3);
    private static final Handler HANDLER_PRINCIPAL = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(32);

    private ImageLoader() {
    }

    public static void chargerDans(ImageView cible, String sourceImage, int imageSecours) {
        if (cible == null) return;
        cible.setImageResource(imageSecours);
        if (sourceImage == null || sourceImage.trim().isEmpty()) return;

        String src = sourceImage.trim();

        // 1. Ressource drawable locale ("res:photo_housing_bastille")
        if (src.startsWith("res:")) {
            String nomRessource = src.substring(4);
            int resId = cible.getContext().getResources().getIdentifier(
                    nomRessource, "drawable", cible.getContext().getPackageName());
            if (resId != 0) {
                cible.setImageResource(resId);
            }
            return;
        }

        // 2. Fichier local stocké sur le téléphone
        if (!src.startsWith("http://") && !src.startsWith("https://")) {
            Bitmap enCacheLocal = CACHE.get(src);
            if (enCacheLocal != null) {
                cible.setImageBitmap(enCacheLocal);
                return;
            }
            File fichier = new File(src);
            if (fichier.exists()) {
                Bitmap bmp = decoderFichierRedimensionne(fichier.getAbsolutePath(), 900, 650);
                if (bmp != null) {
                    CACHE.put(src, bmp);
                    cible.setImageBitmap(bmp);
                }
            }
            return;
        }

        // 3. URL HTTPS distante exécutée en arrière-plan pour ne pas bloquer l'interface
        Bitmap enCache = CACHE.get(src);
        if (enCache != null) {
            cible.setImageBitmap(enCache);
            return;
        }

        cible.setTag(src);
        EXECUTEUR.execute(() -> {
            HttpURLConnection connexion = null;
            try {
                connexion = (HttpURLConnection) new URL(src).openConnection();
                connexion.setConnectTimeout(4500);
                connexion.setReadTimeout(4500);
                connexion.setInstanceFollowRedirects(true);
                try (InputStream flux = connexion.getInputStream()) {
                    Bitmap bmp = BitmapFactory.decodeStream(flux);
                    if (bmp != null) {
                        CACHE.put(src, bmp);
                        HANDLER_PRINCIPAL.post(() -> {
                            if (src.equals(cible.getTag())) {
                                cible.setImageBitmap(bmp);
                            }
                        });
                    }
                }
            } catch (Exception ignored) {
                // Conserve l'image locale par défaut si hors-ligne
            } finally {
                if (connexion != null) connexion.disconnect();
            }
        });
    }

    private static Bitmap decoderFichierRedimensionne(String chemin, int largeurReq, int hauteurReq) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(chemin, opts);
            int facteur = 1;
            while ((opts.outHeight / facteur) > hauteurReq * 2 || (opts.outWidth / facteur) > largeurReq * 2) {
                facteur *= 2;
            }
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = facteur;
            return BitmapFactory.decodeFile(chemin, opts);
        } catch (Exception e) {
            return null;
        }
    }
}
