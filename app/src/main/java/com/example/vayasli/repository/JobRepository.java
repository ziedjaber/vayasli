package com.example.vayasli.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.vayasli.R;
import com.example.vayasli.model.AdminJobApplicationItem;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.OffreTravail;
import com.example.vayasli.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

// Gère les offres d'emploi étudiant (max 20h/sem), les candidatures et le suivi côté Administrateur
public class JobRepository {

    private final DatabaseHelper dbHelper;
    private final AuthManager authManager;

    public JobRepository(DatabaseHelper dbHelper, AuthManager authManager) {
        this.dbHelper = dbHelper;
        this.authManager = authManager;
    }

    // Retourne une photo adaptée à la catégorie si aucune image personnalisée n'est renseignée
    public static int resoudreImageOffre(OffreTravail offre) {
        if (offre == null) return R.drawable.photo_job_tutorat;

        String entreprise = offre.nomEntreprise != null ? offre.nomEntreprise.toLowerCase(Locale.ROOT) : "";
        if (entreprise.contains("eduplus") || (offre.titre != null && offre.titre.toLowerCase(Locale.ROOT).contains("math"))) {
            return R.drawable.photo_job_math;
        }
        if (entreprise.contains("berlin") || entreprise.contains("expo")) {
            return R.drawable.photo_job_events;
        }
        if ("VENTE".equalsIgnoreCase(offre.categorie)) return R.drawable.photo_job_vente;
        if ("SERVICE".equalsIgnoreCase(offre.categorie)) return R.drawable.photo_job_barista;
        if ("TECH".equalsIgnoreCase(offre.categorie)) return R.drawable.photo_job_tech;
        return R.drawable.photo_job_tutorat;
    }

    // Recherche les offres compatibles visa selon le texte tapé, la catégorie ou les candidatures du candidat
    public List<OffreTravail> rechercherOffres(String recherche, String filtreCategorie, boolean mesCandidaturesUniquement) {
        List<OffreTravail> liste = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        User actuel = authManager.getUtilisateurConnecte();

        StringBuilder sql = new StringBuilder(
                "SELECT j.*, (SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_JOB_APPLICATIONS + " a WHERE a.job_offer_id = j.id) AS app_count "
                        + "FROM " + DatabaseHelper.TABLE_JOB_OFFERS + " j WHERE j.is_visa_compatible = 1");
        List<String> args = new ArrayList<>();

        if (mesCandidaturesUniquement && actuel != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM " + DatabaseHelper.TABLE_JOB_APPLICATIONS + " ma WHERE ma.job_offer_id = j.id AND ma.user_id = ?)");
            args.add(actuel.id);
        }
        if (filtreCategorie != null && !filtreCategorie.isEmpty() && !"ALL".equalsIgnoreCase(filtreCategorie)) {
            sql.append(" AND UPPER(j.category) = ?");
            args.add(filtreCategorie.toUpperCase(Locale.ROOT));
        }
        if (recherche != null && !recherche.trim().isEmpty()) {
            sql.append(" AND (LOWER(j.title) LIKE ? OR LOWER(j.company_name) LIKE ? OR LOWER(j.location) LIKE ?)");
            String motif = "%" + recherche.toLowerCase(Locale.ROOT).trim() + "%";
            args.add(motif);
            args.add(motif);
            args.add(motif);
        }
        sql.append(" ORDER BY j.created_at DESC");

        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                liste.add(convertirOffre(c));
            }
        }
        return liste;
    }

    public OffreTravail getParId(String id) {
        if (id == null) return null;
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT j.*, (SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_JOB_APPLICATIONS + " a WHERE a.job_offer_id = j.id) AS app_count "
                        + "FROM " + DatabaseHelper.TABLE_JOB_OFFERS + " j WHERE j.id = ?",
                new String[]{id})) {
            if (c.moveToFirst()) return convertirOffre(c);
        }
        return null;
    }

    // Vérifie si le candidat connecté a déjà postulé à cette offre et renvoie le statut (ou null)
    public String getStatutCandidature(String idOffre) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null || idOffre == null) return null;

        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_JOB_APPLICATIONS, new String[]{"status"},
                "user_id = ? AND job_offer_id = ?", new String[]{actuel.id, idOffre}, null, null, null)) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return null;
    }

    // Règle métier : impossible de postuler tant que le score du dossier visa n'est pas à 100%
    public String postuler(String idOffre) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null || actuel.estBanni) return "Session expirée.";

        MobilityProfile profil = authManager.mobilite().getProfilMobiliteActuel();
        int score = profil != null ? profil.scoreVisa : 0;
        if (score < 100) {
            return "Impossible de postuler : votre dossier visa doit être prêt à 100% (actuellement " + score + "%).";
        }
        if (getStatutCandidature(idOffre) != null) {
            return "Vous avez déjà postulé à cette offre.";
        }

        ContentValues cv = new ContentValues();
        cv.put("id", UUID.randomUUID().toString());
        cv.put("user_id", actuel.id);
        cv.put("job_offer_id", idOffre);
        cv.put("status", "ENVOYEE");
        cv.put("applied_at", DatabaseHelper.dateAffichageActuelle());
        dbHelper.getWritableDatabase().insertWithOnConflict(
                DatabaseHelper.TABLE_JOB_APPLICATIONS, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        return null;
    }

    // Liste toutes les offres avec leur nombre de candidatures pour le tableau Admin
    public List<OffreTravail> adminListerToutes() {
        List<OffreTravail> liste = new ArrayList<>();
        if (!authManager.estAdminConnecte()) return liste;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT j.*, (SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_JOB_APPLICATIONS + " a WHERE a.job_offer_id = j.id) AS app_count "
                        + "FROM " + DatabaseHelper.TABLE_JOB_OFFERS + " j ORDER BY j.created_at DESC", null)) {
            while (c.moveToNext()) {
                liste.add(convertirOffre(c));
            }
        }
        return liste;
    }

    // Publie une nouvelle offre d'emploi depuis le formulaire Admin
    public String adminCreer(String titre, String nomEntreprise, String urlLogo, String categorie,
                             String typeContrat, String pays, String lieu,
                             double tauxHoraire, String heuresSemaine, String description,
                             String noteLegaleVisa, boolean estCompatibleVisa) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";
        if (titre == null || titre.trim().length() < 3) return "Titre du poste requis.";
        if (nomEntreprise == null || nomEntreprise.trim().isEmpty()) return "Nom de l'entreprise requis.";

        ContentValues cv = new ContentValues();
        cv.put("id", UUID.randomUUID().toString());
        cv.put("title", titre.trim());
        cv.put("company_name", nomEntreprise.trim());
        cv.put("company_logo_url", urlLogo != null ? urlLogo.trim() : "");
        cv.put("category", categorie != null ? categorie.toUpperCase(Locale.ROOT) : "AUTRE");
        cv.put("contract_type", typeContrat != null && !typeContrat.trim().isEmpty() ? typeContrat.trim() : "Temps partiel");
        cv.put("country", pays != null && !pays.trim().isEmpty() ? pays.trim() : "France");
        cv.put("location", lieu != null && !lieu.trim().isEmpty() ? lieu.trim() : "Paris");
        cv.put("hourly_rate", Math.max(1.0, tauxHoraire));
        cv.put("currency_symbol", MobilityRepository.getDevisePourPays(pays));
        cv.put("weekly_hours", heuresSemaine != null && !heuresSemaine.trim().isEmpty() ? heuresSemaine.trim() : "15h / sem");
        cv.put("description", description != null ? description.trim() : "");
        cv.put("visa_legal_note", noteLegaleVisa != null && !noteLegaleVisa.trim().isEmpty()
                ? noteLegaleVisa.trim() : "Compatible visa étudiant (max 20h/semaine).");
        cv.put("is_visa_compatible", estCompatibleVisa ? 1 : 0);
        cv.put("created_at", DatabaseHelper.maintenantIso());

        dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_JOB_OFFERS, null, cv);
        return null;
    }

    // Modifie une offre d'emploi existante dans SQLite
    public String adminModifier(String id, String titre, String nomEntreprise, String urlLogo, String categorie,
                                String typeContrat, String pays, String lieu,
                                double tauxHoraire, String heuresSemaine, String description,
                                String noteLegaleVisa, boolean estCompatibleVisa) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";

        ContentValues cv = new ContentValues();
        cv.put("title", titre.trim());
        cv.put("company_name", nomEntreprise.trim());
        cv.put("company_logo_url", urlLogo != null ? urlLogo.trim() : "");
        cv.put("category", categorie != null ? categorie.toUpperCase(Locale.ROOT) : "AUTRE");
        cv.put("contract_type", typeContrat != null ? typeContrat.trim() : "Temps partiel");
        cv.put("country", pays != null ? pays.trim() : "France");
        cv.put("location", lieu != null ? lieu.trim() : "Paris");
        cv.put("hourly_rate", Math.max(1.0, tauxHoraire));
        cv.put("currency_symbol", MobilityRepository.getDevisePourPays(pays));
        cv.put("weekly_hours", heuresSemaine != null ? heuresSemaine.trim() : "15h / sem");
        cv.put("description", description != null ? description.trim() : "");
        cv.put("visa_legal_note", noteLegaleVisa != null ? noteLegaleVisa.trim() : "");
        cv.put("is_visa_compatible", estCompatibleVisa ? 1 : 0);

        int lignes = dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_JOB_OFFERS, cv, "id = ?", new String[]{id});
        return lignes > 0 ? null : "Offre introuvable.";
    }

    // Supprime une offre et nettoie les candidatures qui y étaient rattachées
    public String adminSupprimer(String id) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(DatabaseHelper.TABLE_JOB_APPLICATIONS, "job_offer_id = ?", new String[]{id});
        int supprime = db.delete(DatabaseHelper.TABLE_JOB_OFFERS, "id = ?", new String[]{id});
        return supprime > 0 ? null : "Offre introuvable.";
    }

    // Récupère la liste détaillée des candidats ayant postulé à une offre (jointure sur users et mobility_profiles)
    public List<AdminJobApplicationItem> adminListerCandidaturesPourOffre(String idOffre) {
        List<AdminJobApplicationItem> liste = new ArrayList<>();
        if (!authManager.estAdminConnecte()) return liste;

        String sql = "SELECT a.id, a.job_offer_id, j.title, a.user_id, u.full_name, u.email, "
                + "COALESCE(m.nationality, 'Non renseignée'), COALESCE(m.education_level, 'Étudiant'), "
                + "COALESCE(m.visa_readiness_score, 20), COALESCE(m.visa_status, 'NO_VISA'), a.status, a.applied_at "
                + "FROM " + DatabaseHelper.TABLE_JOB_APPLICATIONS + " a "
                + "INNER JOIN " + DatabaseHelper.TABLE_JOB_OFFERS + " j ON a.job_offer_id = j.id "
                + "INNER JOIN " + DatabaseHelper.TABLE_USERS + " u ON a.user_id = u.id "
                + "LEFT JOIN " + DatabaseHelper.TABLE_MOBILITY_PROFILES + " m ON a.user_id = m.user_id "
                + "WHERE a.job_offer_id = ? ORDER BY a.applied_at DESC";

        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql, new String[]{idOffre})) {
            while (c.moveToNext()) {
                liste.add(new AdminJobApplicationItem(
                        c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                        c.getString(4), c.getString(5), c.getString(6), c.getString(7),
                        c.getInt(8), c.getString(9), c.getString(10), c.getString(11)
                ));
            }
        }
        return liste;
    }

    // Met à jour le statut d'une candidature (ENVOYEE, VUE, ACCEPTEE ou REFUSEE)
    public String adminModifierStatutCandidature(String idCandidature, String nouveauStatut) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";
        ContentValues cv = new ContentValues();
        cv.put("status", nouveauStatut.toUpperCase(Locale.ROOT));
        int lignes = dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_JOB_APPLICATIONS, cv, "id = ?", new String[]{idCandidature});
        return lignes > 0 ? null : "Candidature introuvable.";
    }

    // Convertit une ligne SQLite en objet OffreTravail
    private OffreTravail convertirOffre(Cursor c) {
        int idxCompteur = c.getColumnIndex("app_count");
        int nbCandidatures = idxCompteur != -1 ? c.getInt(idxCompteur) : 0;
        int idxLat = c.getColumnIndex("latitude");
        int idxLng = c.getColumnIndex("longitude");
        double lat = idxLat != -1 ? c.getDouble(idxLat) : 48.8566;
        double lng = idxLng != -1 ? c.getDouble(idxLng) : 2.3522;

        return new OffreTravail(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("company_name")),
                c.getString(c.getColumnIndexOrThrow("company_logo_url")),
                c.getString(c.getColumnIndexOrThrow("category")),
                c.getString(c.getColumnIndexOrThrow("contract_type")),
                c.getString(c.getColumnIndexOrThrow("country")),
                c.getString(c.getColumnIndexOrThrow("location")),
                c.getDouble(c.getColumnIndexOrThrow("hourly_rate")),
                c.getString(c.getColumnIndexOrThrow("currency_symbol")),
                c.getString(c.getColumnIndexOrThrow("weekly_hours")),
                c.getString(c.getColumnIndexOrThrow("description")),
                c.getString(c.getColumnIndexOrThrow("visa_legal_note")),
                c.getInt(c.getColumnIndexOrThrow("is_visa_compatible")) == 1,
                nbCandidatures,
                c.getString(c.getColumnIndexOrThrow("created_at")),
                lat,
                lng
        );
    }
}
