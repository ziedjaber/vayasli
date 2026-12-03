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
import com.example.vayasli.view.candidate.DashboardActivity;
import com.example.vayasli.view.candidate.HousingActivity;
import com.example.vayasli.view.candidate.JobsActivity;
import com.example.vayasli.view.candidate.ProfileActivity;

/**
 * Barre de navigation inférieure unifiée pour tous les écrans Candidat :
 * Accueil | Logements | Jobs | Profil
 */
public final class CandidateNavHelper {

    public static final int ONGLET_ACCUEIL = 0;
    public static final int ONGLET_LOGEMENTS = 1;
    public static final int ONGLET_EMPLOIS = 2;
    public static final int ONGLET_PROFIL = 3;

    private CandidateNavHelper() {
    }

    public static void configurer(Activity activite, int ongletActif) {
        View barreNav = activite.findViewById(R.id.candidate_bottom_nav);
        if (barreNav == null) return;

        // Ne jamais afficher la barre Candidat à un Administrateur
        User actuel = AuthManager.getInstance(activite).getUtilisateurConnecte();
        if (actuel != null && actuel.role == User.Role.ADMIN) {
            barreNav.setVisibility(View.GONE);
            return;
        }
        barreNav.setVisibility(View.VISIBLE);

        int[] idsOnglets = {
                R.id.nav_cand_home,
                R.id.nav_cand_housing,
                R.id.nav_cand_jobs,
                R.id.nav_cand_profile
        };
        int[] idsIcones = {
                R.id.iv_nav_cand_home,
                R.id.iv_nav_cand_housing,
                R.id.iv_nav_cand_jobs,
                R.id.iv_nav_cand_profile
        };
        int[] idsLibelles = {
                R.id.tv_nav_cand_home,
                R.id.tv_nav_cand_housing,
                R.id.tv_nav_cand_jobs,
                R.id.tv_nav_cand_profile
        };
        Class<?>[] cibles = {
                DashboardActivity.class,
                HousingActivity.class,
                JobsActivity.class,
                ProfileActivity.class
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
