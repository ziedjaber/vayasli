package com.example.vayasli.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.vayasli.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Assistant centralisé pour afficher des dialogues structurés aux couleurs de Vayasli
 * (En-tête dédié, séparateur, description claire et boutons symétriques).
 */
public final class VayasliDialogHelper {

    private VayasliDialogHelper() {
    }

    public static void afficherInfo(Context contexte, String badge, String titre, String description, String libelleFermer) {
        afficherInterne(contexte, 0, badge, titre, description, libelleFermer, null, false, null);
    }

    public static void afficherConfirmation(Context contexte, String badge, String titre, String description,
                                            String libellePositif, String libelleNegatif, boolean estDanger,
                                            Runnable surConfirmation) {
        afficherInterne(contexte, 0, badge, titre, description, libellePositif, libelleNegatif, estDanger, surConfirmation);
    }

    private static void afficherInterne(Context contexte, int imageResId, String badge, String titre,
                                        String description, String libellePositif, String libelleNegatif,
                                        boolean estDanger, Runnable surConfirmation) {
        View vueDialogue = LayoutInflater.from(contexte).inflate(R.layout.dialog_vayasli_card, null);

        ImageView ivImage = vueDialogue.findViewById(R.id.ivDialogImage);
        TextView tvBadge = vueDialogue.findViewById(R.id.tvDialogBadge);
        TextView tvTitre = vueDialogue.findViewById(R.id.tvDialogTitle);
        TextView tvDesc = vueDialogue.findViewById(R.id.tvDialogDescription);
        MaterialButton btnNeg = vueDialogue.findViewById(R.id.btnDialogNegative);
        MaterialButton btnPos = vueDialogue.findViewById(R.id.btnDialogPositive);

        if (imageResId != 0) {
            ivImage.setImageResource(imageResId);
            ivImage.setVisibility(View.VISIBLE);
        } else {
            ivImage.setVisibility(View.GONE);
        }

        if (badge != null && !badge.trim().isEmpty()) {
            tvBadge.setText(badge.trim());
            tvBadge.setVisibility(View.VISIBLE);
            tvBadge.setBackgroundResource(estDanger ? R.drawable.bg_error_banner : R.drawable.bg_pill_badge);
            tvBadge.setTextColor(Color.parseColor(estDanger ? "#DC2626" : "#1D4ED8"));
        } else {
            tvBadge.setVisibility(View.GONE);
        }

        tvTitre.setText(titre != null ? titre : "");
        tvDesc.setText(description != null ? description : "");

        AlertDialog dialogue = new MaterialAlertDialogBuilder(contexte)
                .setView(vueDialogue)
                .create();

        if (libelleNegatif != null && !libelleNegatif.trim().isEmpty()) {
            btnNeg.setText(libelleNegatif);
            btnNeg.setVisibility(View.VISIBLE);
            btnNeg.setOnClickListener(v -> dialogue.dismiss());
        } else {
            btnNeg.setVisibility(View.GONE);
        }

        btnPos.setText(libellePositif != null && !libellePositif.isEmpty() ? libellePositif : "OK");
        int couleurBouton = Color.parseColor(estDanger ? "#DC2626" : "#1D4ED8");
        btnPos.setBackgroundTintList(ColorStateList.valueOf(couleurBouton));
        btnPos.setOnClickListener(v -> {
            dialogue.dismiss();
            if (surConfirmation != null) {
                surConfirmation.run();
            }
        });

        dialogue.show();

        // Applique la largeur complète avec marges latérales gérées par le conteneur
        if (dialogue.getWindow() != null) {
            dialogue.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialogue.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
}
