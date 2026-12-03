package com.example.vayasli.util;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.vayasli.R;
import com.example.vayasli.model.User;
import com.example.vayasli.repository.AuthManager;
import com.example.vayasli.view.admin.AdminDashboardActivity;
import com.example.vayasli.view.admin.AdminDocumentsActivity;
import com.example.vayasli.view.admin.AdminHousingActivity;
import com.example.vayasli.view.admin.AdminJobsActivity;

/**
 * Barre de navigation inférieure unifiée pour TOUTES les pages de l'Administrateur :
 * Vue globale | Logements | Jobs | Docs
 */
public final class AdminNavHelper {

    public static final int ONGLET_VUE_GLOBALE = 0;
    public static final int ONGLET_LOGEMENTS = 1;
    public static final int ONGLET_EMPLOIS = 2;
    public static final int ONGLET_DOCUMENTS = 3;

    private AdminNavHelper() {
    }

    public static void configurer(Activity activite, int ongletActif) {
        View barreNav = activite.findViewById(R.id.admin_bottom_nav);
        if (barreNav == null) return;

        // Afficher uniquement pour le rôle ADMIN
        User actuel = AuthManager.getInstance(activite).getUtilisateurConnecte();
        if (actuel == null || actuel.role != User.Role.ADMIN) {
            barreNav.setVisibility(View.GONE);
            return;
        }
        barreNav.setVisibility(View.VISIBLE);

        int[] idsOnglets = {
                R.id.admin_nav_overview,
                R.id.admin_nav_housing,
                R.id.admin_nav_jobs,
                R.id.admin_nav_docs
        };
        int[] idsIcones = {
                R.id.iv_admin_nav_overview,
                R.id.iv_admin_nav_housing,
                R.id.iv_admin_nav_jobs,
                R.id.iv_admin_nav_docs
        };
        int[] idsLibelles = {
                R.id.tv_admin_nav_overview,
                R.id.tv_admin_nav_housing,
                R.id.tv_admin_nav_jobs,
                R.id.tv_admin_nav_docs
        };
        Class<?>[] cibles = {
                AdminDashboardActivity.class,
                AdminHousingActivity.class,
                AdminJobsActivity.class,
                AdminDocumentsActivity.class
        };

        int couleurActive = ContextCompat.getColor(activite, R.color.primary);
        int couleurInactive = ContextCompat.getColor(activite, R.color.text_slate_400);

        for (int i = 0; i < idsOnglets.length; i++) {
            final int index = i;
            View onglet = activite.findViewById(idsOnglets[i]);
            ImageView iv = activite.findViewById(idsIcones[i]);
            TextView tv = activite.findViewById(idsLibelles[i]);

            boolean estActif = (i == ongletActif);
            if (iv != null) iv.setColorFilter(estActif ? couleurActive : couleurInactive);
            if (tv != null) {
                tv.setTextColor(estActif ? couleurActive : couleurInactive);
                tv.setTypeface(null, estActif ? Typeface.BOLD : Typeface.NORMAL);
            }
            if (onglet != null) {
                onglet.setOnClickListener(v -> {
                    if (activite.getClass().equals(cibles[index])) return;
                    Intent intent = new Intent(activite, cibles[index]);
                    intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                    activite.startActivity(intent);
                    activite.overridePendingTransition(R.anim.page_enter, R.anim.page_exit);
                });
            }
        }
    }
}
