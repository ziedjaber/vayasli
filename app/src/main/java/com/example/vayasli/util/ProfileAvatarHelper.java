package com.example.vayasli.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.widget.ImageView;

import com.example.vayasli.R;
import com.example.vayasli.model.User;

import java.io.File;

/**
 * Charge l'image de profil personnalisée de l'utilisateur en format CERCLE parfait
 * sur les écrans Candidat et Administrateur.
 */
public final class ProfileAvatarHelper {

    private ProfileAvatarHelper() {
    }

    public static void chargerAvatar(ImageView vueImage, User utilisateur) {
        if (vueImage == null) return;
        if (utilisateur != null && utilisateur.cheminAvatar != null && !utilisateur.cheminAvatar.trim().isEmpty()) {
            File fichier = new File(utilisateur.cheminAvatar);
            if (fichier.exists()) {
                Bitmap brut = BitmapFactory.decodeFile(fichier.getAbsolutePath());
                if (brut != null) {
                    vueImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    vueImage.setImageBitmap(convertirEnCercle(brut));
                    return;
                }
            }
        }
        vueImage.setImageResource(R.drawable.ic_avatar_lucas);
    }

    public static Bitmap convertirEnCercle(Bitmap source) {
        int taille = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - taille) / 2;
        int y = (source.getHeight() - taille) / 2;
        Bitmap carre = Bitmap.createBitmap(source, x, y, taille, taille);

        int cible = Math.min(taille, 320);
        Bitmap redimensionne = Bitmap.createScaledBitmap(carre, cible, cible, true);

        Bitmap sortie = Bitmap.createBitmap(cible, cible, Bitmap.Config.ARGB_8888);
        Canvas canevas = new Canvas(sortie);
        Paint pinceau = new Paint(Paint.ANTI_ALIAS_FLAG);
        float rayon = cible / 2f;

        canevas.drawCircle(rayon, rayon, rayon, pinceau);
        pinceau.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canevas.drawBitmap(redimensionne, new Rect(0, 0, cible, cible), new Rect(0, 0, cible, cible), pinceau);
        return sortie;
    }
}
