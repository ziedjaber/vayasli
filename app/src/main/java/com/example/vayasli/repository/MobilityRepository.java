package com.example.vayasli.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.User;
import com.example.vayasli.model.VisaChecklistItem;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Gère le projet de mobilité du candidat (pays, ville, budget, statut visa) et sa checklist
public class MobilityRepository {

    private final DatabaseHelper dbHelper;
    private final AuthManager authManager;

    public MobilityRepository(DatabaseHelper dbHelper, AuthManager authManager) {
        this.dbHelper = dbHelper;
        this.authManager = authManager;
    }

    // Associe le bon symbole monétaire selon le pays choisi
    public static String getDevisePourPays(String pays) {
        if ("Canada".equalsIgnoreCase(pays)) return "$CAD ";
        if ("Australia".equalsIgnoreCase(pays) || "Australie".equalsIgnoreCase(pays)) return "$AUD ";
        return "€";
    }

    // Retourne les principales villes étudiantes disponibles pour un pays donné
    public static String[] getVillesPourPays(String pays) {
        if ("Germany".equalsIgnoreCase(pays) || "Allemagne".equalsIgnoreCase(pays)) {
            return new String[]{"Berlin", "Munich", "Francfort", "Hambourg", "Cologne"};
        }
        if ("Canada".equalsIgnoreCase(pays)) {
            return new String[]{"Montréal", "Toronto", "Vancouver", "Ottawa", "Québec"};
        }
        if ("Australia".equalsIgnoreCase(pays) || "Australie".equalsIgnoreCase(pays)) {
            return new String[]{"Sydney", "Melbourne", "Brisbane", "Perth", "Adélaïde"};
        }
        return new String[]{"Paris", "Lyon", "Marseille", "Toulouse", "Lille", "Bordeaux"};
    }

    // Liste des nationalités proposées dans l'étape 4 de l'onboarding et dans le profil
    public static String[] getToutesLesNationalites() {
        return new String[]{
                "Tunisie", "Maroc", "Algérie", "Palestine", "Sénégal", "Côte d'Ivoire", "Cameroun",
                "Liban", "Égypte", "Jordanie", "Syrie", "Irak", "Arabie Saoudite", "Émirats arabes unis",
                "Qatar", "Koweït", "Oman", "Bahreïn", "Yémen", "Libye", "Mauritanie", "Soudan",
                "Mali", "Bénin", "Togo", "Burkina Faso", "Niger", "Guinée", "Gabon", "Congo",
                "RD Congo", "Madagascar", "Comores", "Djibouti", "France", "Belgique", "Suisse",
                "Canada", "Allemagne", "Espagne", "Italie", "Portugal", "Royaume-Uni", "Pays-Bas",
                "Suède", "Norvège", "Pologne", "Grèce", "Turquie", "États-Unis", "Brésil",
                "Argentine", "Colombie", "Mexique", "Chili", "Pérou", "Inde", "Pakistan",
                "Bangladesh", "Chine", "Japon", "Corée du Sud", "Vietnam", "Indonésie",
                "Malaisie", "Philippines", "Australie", "Nouvelle-Zélande", "Afrique du Sud",
                "Nigeria", "Ghana", "Kenya", "Éthiopie"
        };
    }

    // Enregistre tout le profil d'onboarding dans une transaction SQLite pour éviter un état à moitié sauvegardé
    public String enregistrerProfilOnboarding(String paysDestination, String niveauEtudes, String villeCible,
                                              int budgetMensuel, String dateArrivee, String nationalite,
                                              MobilityProfile.StatutVisa statutVisa) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null || actuel.estBanni) {
            return "Session expirée. Veuillez vous reconnecter.";
        }
        if (actuel.role != User.Role.CANDIDAT) {
            return "L'onboarding est réservé aux comptes CANDIDAT.";
        }

        // Valeurs par défaut si un champ arrive vide
        String pays = (paysDestination == null || paysDestination.trim().isEmpty()) ? "France" : paysDestination.trim();
        String etudes = (niveauEtudes == null || niveauEtudes.trim().isEmpty()) ? "Master" : niveauEtudes.trim();
        String ville = (villeCible == null || villeCible.trim().isEmpty()) ? getVillesPourPays(pays)[0] : villeCible.trim();
        String date = (dateArrivee == null || dateArrivee.trim().isEmpty()) ? "1 septembre 2026" : dateArrivee.trim();
        String nat = (nationalite == null || nationalite.trim().isEmpty()) ? "Tunisie" : nationalite.trim();
        MobilityProfile.StatutVisa statut = (statutVisa == null) ? MobilityProfile.StatutVisa.NO_VISA : statutVisa;

        int scoreInitial = 20;
        if (statut == MobilityProfile.StatutVisa.GRANTED) {
            scoreInitial = 80;
        } else if (statut == MobilityProfile.StatutVisa.APPLIED) {
            scoreInitial = 40;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues cv = new ContentValues();
            cv.put("user_id", actuel.id);
            cv.put("destination_country", pays);
            cv.put("education_level", etudes);
            cv.put("target_city", ville);
            cv.put("monthly_budget", Math.max(500, budgetMensuel));
            cv.put("currency_symbol", getDevisePourPays(pays));
            cv.put("arrival_date", date);
            cv.put("nationality", nat);
            cv.put("visa_status", statut.name());
            cv.put("visa_readiness_score", scoreInitial);
            cv.put("updated_at", DatabaseHelper.maintenantIso());
            db.insertWithOnConflict(DatabaseHelper.TABLE_MOBILITY_PROFILES, null, cv, SQLiteDatabase.CONFLICT_REPLACE);

            // On marque l'onboarding comme terminé sur le compte utilisateur
            ContentValues majUser = new ContentValues();
            majUser.put("onboarding_completed", 1);
            db.update(DatabaseHelper.TABLE_USERS, majUser, "id = ?", new String[]{actuel.id});

            // On prépare la checklist et les 6 documents visa du candidat
            initialiserChecklistVisa(db, actuel.id, pays, statut);
            DocumentRepository.initialiserDocumentsVisa(db, actuel.id, pays);

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return null;
    }

    // Récupère le projet de mobilité du candidat actuellement connecté
    public MobilityProfile getProfilMobiliteActuel() {
        User actuel = authManager.getUtilisateurConnecte();
        return actuel != null ? getProfilMobiliteParUtilisateur(actuel.id) : null;
    }

    // Lit le profil mobilité d'un utilisateur précis depuis SQLite
    public MobilityProfile getProfilMobiliteParUtilisateur(String idUtilisateur) {
        try (Cursor c = dbHelper.getReadableDatabase().query(
                DatabaseHelper.TABLE_MOBILITY_PROFILES, null, "user_id = ?", new String[]{idUtilisateur},
                null, null, null)) {
            if (c.moveToFirst()) {
                MobilityProfile.StatutVisa statut = MobilityProfile.StatutVisa.NO_VISA;
                try {
                    statut = MobilityProfile.StatutVisa.valueOf(c.getString(c.getColumnIndexOrThrow("visa_status")));
                } catch (Exception ignored) {}

                return new MobilityProfile(
                        c.getString(c.getColumnIndexOrThrow("user_id")),
                        c.getString(c.getColumnIndexOrThrow("destination_country")),
                        c.getString(c.getColumnIndexOrThrow("education_level")),
                        c.getString(c.getColumnIndexOrThrow("target_city")),
                        c.getInt(c.getColumnIndexOrThrow("monthly_budget")),
                        c.getString(c.getColumnIndexOrThrow("currency_symbol")),
                        c.getString(c.getColumnIndexOrThrow("arrival_date")),
                        c.getString(c.getColumnIndexOrThrow("nationality")),
                        statut,
                        c.getInt(c.getColumnIndexOrThrow("visa_readiness_score")),
                        c.getString(c.getColumnIndexOrThrow("updated_at"))
                );
            }
        }
        return null;
    }

    // Met à jour le projet de mobilité depuis l'écran Profil (et adapte la checklist si le pays change)
    public String mettreAJourProfilMobilite(String paysDestination, String niveauEtudes,
                                            String villeCible, int budgetMensuel,
                                            String dateArrivee, String nationalite,
                                            MobilityProfile.StatutVisa statutVisa) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null || actuel.estBanni) return "Session expirée.";

        MobilityProfile existant = getProfilMobiliteParUtilisateur(actuel.id);
        boolean paysModifie = existant == null || !existant.paysDestination.equalsIgnoreCase(paysDestination);

        String pays = (paysDestination == null || paysDestination.trim().isEmpty()) ? "France" : paysDestination.trim();
        String etudes = (niveauEtudes == null || niveauEtudes.trim().isEmpty()) ? "Master" : niveauEtudes.trim();
        String ville = (villeCible == null || villeCible.trim().isEmpty()) ? getVillesPourPays(pays)[0] : villeCible.trim();
        String date = (dateArrivee == null || dateArrivee.trim().isEmpty()) ? "1 septembre 2026" : dateArrivee.trim();
        String nat = (nationalite == null || nationalite.trim().isEmpty()) ? "Tunisie" : nationalite.trim();
        MobilityProfile.StatutVisa statut = (statutVisa == null) ? MobilityProfile.StatutVisa.NO_VISA : statutVisa;

        int score = existant != null ? existant.scoreVisa : 20;
        if (statut == MobilityProfile.StatutVisa.GRANTED && score < 80) {
            score = 80;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_id", actuel.id);
        cv.put("destination_country", pays);
        cv.put("education_level", etudes);
        cv.put("target_city", ville);
        cv.put("monthly_budget", Math.max(500, budgetMensuel));
        cv.put("currency_symbol", getDevisePourPays(pays));
        cv.put("arrival_date", date);
        cv.put("nationality", nat);
        cv.put("visa_status", statut.name());
        cv.put("visa_readiness_score", score);
        cv.put("updated_at", DatabaseHelper.maintenantIso());
        db.insertWithOnConflict(DatabaseHelper.TABLE_MOBILITY_PROFILES, null, cv, SQLiteDatabase.CONFLICT_REPLACE);

        if (paysModifie) {
            initialiserChecklistVisa(db, actuel.id, pays, statut);
        }
        return null;
    }

    // Crée les 5 étapes de la checklist visa adaptées au pays choisi
    public static void initialiserChecklistVisa(SQLiteDatabase db, String idUtilisateur, String pays,
                                                MobilityProfile.StatutVisa statut) {
        db.delete(DatabaseHelper.TABLE_VISA_CHECKLIST, "user_id = ?", new String[]{idUtilisateur});
        boolean dejaAccord = (statut == MobilityProfile.StatutVisa.GRANTED);

        String[][] etapes = {
                {"Pièce d'identité / Passeport", "Validé lors de l'inscription", "APPROVED"},
                {"Inscription universitaire (" + pays + ")", dejaAccord ? "Vérifié" : "À téléverser", dejaAccord ? "APPROVED" : "PENDING"},
                {"Relevé bancaire / Ressources", "Étape suivante recommandée", dejaAccord ? "APPROVED" : "ACTION_REQUIRED"},
                {"Assurance santé internationale", "En attente de justificatif", dejaAccord ? "APPROVED" : "PENDING"},
                {"Attestation d'hébergement", "Générez depuis un logement Visa-Ready", "PENDING"}
        };

        for (int i = 0; i < etapes.length; i++) {
            ContentValues cv = new ContentValues();
            cv.put("id", UUID.randomUUID().toString());
            cv.put("user_id", idUtilisateur);
            cv.put("title", etapes[i][0]);
            cv.put("subtitle", etapes[i][1]);
            cv.put("status", etapes[i][2]);
            cv.put("sort_order", i);
            db.insert(DatabaseHelper.TABLE_VISA_CHECKLIST, null, cv);
        }
    }

    // Retourne la checklist visa triée par ordre d'affichage
    public List<VisaChecklistItem> getChecklistVisa() {
        List<VisaChecklistItem> elements = new ArrayList<>();
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null) return elements;

        try (Cursor c = dbHelper.getReadableDatabase().query(
                DatabaseHelper.TABLE_VISA_CHECKLIST, null, "user_id = ?", new String[]{actuel.id},
                null, null, "sort_order ASC")) {
            while (c.moveToNext()) {
                elements.add(new VisaChecklistItem(
                        c.getString(c.getColumnIndexOrThrow("id")),
                        c.getString(c.getColumnIndexOrThrow("user_id")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getString(c.getColumnIndexOrThrow("subtitle")),
                        c.getString(c.getColumnIndexOrThrow("status")),
                        c.getInt(c.getColumnIndexOrThrow("sort_order"))
                ));
            }
        }
        return elements;
    }

    // Inverse l'état d'une étape de la checklist et met à jour le score en base
    public int basculerEtapeChecklist(String idEtape) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null) return 20;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String statutActuel = "PENDING";
        try (Cursor c = db.query(DatabaseHelper.TABLE_VISA_CHECKLIST, new String[]{"status"},
                "id = ? AND user_id = ?", new String[]{idEtape, actuel.id}, null, null, null)) {
            if (c.moveToFirst()) statutActuel = c.getString(0);
        }

        String prochainStatut = "APPROVED".equals(statutActuel) ? "PENDING" : "APPROVED";
        ContentValues cv = new ContentValues();
        cv.put("status", prochainStatut);
        cv.put("subtitle", "APPROVED".equals(prochainStatut) ? "Document vérifié" : "En attente de justificatif");
        db.update(DatabaseHelper.TABLE_VISA_CHECKLIST, cv, "id = ? AND user_id = ?", new String[]{idEtape, actuel.id});

        // Recalcule le pourcentage en fonction du nombre d'étapes approuvées
        List<VisaChecklistItem> toutes = getChecklistVisa();
        int approuvees = 0;
        for (VisaChecklistItem etape : toutes) {
            if ("APPROVED".equals(etape.statut)) approuvees++;
        }

        int nouveauScore = toutes.isEmpty() ? 20 : Math.round((approuvees * 100f) / toutes.size());
        ContentValues prof = new ContentValues();
        prof.put("visa_readiness_score", nouveauScore);
        prof.put("updated_at", DatabaseHelper.maintenantIso());
        db.update(DatabaseHelper.TABLE_MOBILITY_PROFILES, prof, "user_id = ?", new String[]{actuel.id});
        return nouveauScore;
    }
}
