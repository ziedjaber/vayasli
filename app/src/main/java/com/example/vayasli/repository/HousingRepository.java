package com.example.vayasli.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.vayasli.R;
import com.example.vayasli.model.HousingReservation;
import com.example.vayasli.model.Logement;
import com.example.vayasli.model.User;
import com.example.vayasli.model.VisaDocument;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

// Gère le catalogue des logements Visa-Ready, les demandes de réservation et le CRUD Admin
public class HousingRepository {

    private final DatabaseHelper dbHelper;
    private final AuthManager authManager;

    public HousingRepository(DatabaseHelper dbHelper, AuthManager authManager) {
        this.dbHelper = dbHelper;
        this.authManager = authManager;
    }

    // Recherche les logements disponibles selon les filtres choisis par le candidat
    public List<Logement> rechercherLogements(boolean eligibleVisaUniquement, int loyerMax,
                                              String filtreVille, String filtreType) {
        List<Logement> liste = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        StringBuilder clauseWhere = new StringBuilder("is_available = 1");
        List<String> args = new ArrayList<>();

        if (eligibleVisaUniquement) {
            clauseWhere.append(" AND is_visa_ready = 1");
        }
        if (loyerMax > 0) {
            clauseWhere.append(" AND monthly_rent <= ?");
            args.add(String.valueOf(loyerMax));
        }
        if (filtreVille != null && !filtreVille.isEmpty() && !"ALL".equalsIgnoreCase(filtreVille)) {
            clauseWhere.append(" AND LOWER(city) = ?");
            args.add(filtreVille.toLowerCase(Locale.ROOT).trim());
        }
        if (filtreType != null && !filtreType.isEmpty() && !"ALL".equalsIgnoreCase(filtreType)) {
            clauseWhere.append(" AND UPPER(housing_type) = ?");
            args.add(filtreType.toUpperCase(Locale.ROOT).trim());
        }

        try (Cursor c = db.query(DatabaseHelper.TABLE_HOUSING, null, clauseWhere.toString(),
                args.toArray(new String[0]), null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                liste.add(convertirLogement(c));
            }
        }
        return liste;
    }

    // Liste tous les logements (même indisponibles) pour la gestion côté Administrateur
    public List<Logement> adminListerTous() {
        List<Logement> liste = new ArrayList<>();
        if (!authManager.estAdminConnecte()) return liste;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_HOUSING, null, null, null, null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                liste.add(convertirLogement(c));
            }
        }
        return liste;
    }

    public Logement getParId(String id) {
        if (id == null) return null;
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_HOUSING, null, "id = ?",
                new String[]{id}, null, null, null)) {
            if (c.moveToFirst()) return convertirLogement(c);
        }
        return null;
    }

    // Retourne le dernier statut de réservation du candidat pour un logement donné (PENDING, CONFIRMED, CANCELLED ou null)
    public String getStatutDemandeCandidat(String idLogement) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null || idLogement == null) return null;

        try (Cursor c = dbHelper.getReadableDatabase().query(
                DatabaseHelper.TABLE_HOUSING_BOOKINGS, new String[]{"status"},
                "user_id = ? AND housing_id = ?", new String[]{actuel.id, idLogement},
                null, null, "rowid DESC", "1")) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return null;
    }

    // Enregistre une nouvelle demande en attente (PENDING) ; l'attestation PDF reste bloquée jusqu'à validation Admin
    public String demanderLogement(String idLogement) {
        User actuel = authManager.getUtilisateurConnecte();
        Logement logement = getParId(idLogement);
        if (actuel == null || logement == null) return "Logement introuvable.";

        String statutExistant = getStatutDemandeCandidat(idLogement);
        if ("PENDING".equalsIgnoreCase(statutExistant)) {
            return "Votre demande est déjà en attente de validation par l'administrateur.";
        }
        if ("CONFIRMED".equalsIgnoreCase(statutExistant)) {
            return null;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues reservation = new ContentValues();
        reservation.put("id", UUID.randomUUID().toString());
        reservation.put("user_id", actuel.id);
        reservation.put("housing_id", logement.id);
        reservation.put("housing_title", logement.titre);
        reservation.put("housing_address", logement.adresse);
        reservation.put("monthly_rent", logement.loyerMensuel);
        reservation.put("status", "PENDING");
        reservation.put("certificate_generated", 0);
        reservation.put("created_at", DatabaseHelper.dateAffichageActuelle());
        db.insert(DatabaseHelper.TABLE_HOUSING_BOOKINGS, null, reservation);
        return null;
    }

    // Active ou désactive le badge Visa-Ready d'un logement (1 = vrai, 0 = faux dans SQLite)
    public String adminBasculerEligibleVisa(String id, boolean eligibleVisa) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";
        ContentValues cv = new ContentValues();
        cv.put("is_visa_ready", eligibleVisa ? 1 : 0);
        int lignes = dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_HOUSING, cv, "id = ?", new String[]{id});
        return lignes > 0 ? null : "Logement introuvable.";
    }

    // Liste les demandes de réservation avec les infos du candidat et du logement (jointure SQL)
    public List<HousingReservation> adminListerReservations(String filtreStatut, String filtreIdLogement) {
        List<HousingReservation> resultats = new ArrayList<>();
        if (!authManager.estAdminConnecte()) return resultats;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        StringBuilder sql = new StringBuilder(
                "SELECT b.*, u.full_name, u.email, "
                        + "COALESCE(h.city, 'Paris') AS h_city, "
                        + "COALESCE(h.currency_symbol, '€') AS h_currency "
                        + "FROM " + DatabaseHelper.TABLE_HOUSING_BOOKINGS + " b "
                        + "INNER JOIN " + DatabaseHelper.TABLE_USERS + " u ON b.user_id = u.id "
                        + "LEFT JOIN " + DatabaseHelper.TABLE_HOUSING + " h ON b.housing_id = h.id "
                        + "WHERE 1=1");

        List<String> args = new ArrayList<>();
        if (filtreStatut != null && !"ALL".equalsIgnoreCase(filtreStatut)) {
            sql.append(" AND b.status = ?");
            args.add(filtreStatut.toUpperCase(Locale.ROOT));
        }
        if (filtreIdLogement != null && !filtreIdLogement.trim().isEmpty()) {
            sql.append(" AND b.housing_id = ?");
            args.add(filtreIdLogement.trim());
        }
        sql.append(" ORDER BY CASE b.status WHEN 'PENDING' THEN 0 WHEN 'CONFIRMED' THEN 1 ELSE 2 END, b.created_at DESC");

        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                int idxCertif = c.getColumnIndex("certificate_generated");
                boolean certifGenere = idxCertif != -1 && c.getInt(idxCertif) == 1;
                resultats.add(new HousingReservation(
                        c.getString(c.getColumnIndexOrThrow("id")),
                        c.getString(c.getColumnIndexOrThrow("user_id")),
                        c.getString(c.getColumnIndexOrThrow("full_name")),
                        c.getString(c.getColumnIndexOrThrow("email")),
                        c.getString(c.getColumnIndexOrThrow("housing_id")),
                        c.getString(c.getColumnIndexOrThrow("housing_title")),
                        c.getString(c.getColumnIndexOrThrow("housing_address")),
                        c.getString(c.getColumnIndexOrThrow("h_city")),
                        c.getInt(c.getColumnIndexOrThrow("monthly_rent")),
                        c.getString(c.getColumnIndexOrThrow("h_currency")),
                        c.getString(c.getColumnIndexOrThrow("status")),
                        certifGenere,
                        c.getString(c.getColumnIndexOrThrow("created_at"))
                ));
            }
        }
        return resultats;
    }

    // Confirme ou annule une réservation : la confirmation débloque l'attestation d'hébergement PDF du candidat
    public String adminTraiterReservation(String idReservation, String nouveauStatut) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String idCandidat = null;
        try (Cursor c = db.query(DatabaseHelper.TABLE_HOUSING_BOOKINGS, new String[]{"user_id"}, "id = ?",
                new String[]{idReservation}, null, null, null)) {
            if (c.moveToFirst()) idCandidat = c.getString(0);
        }
        if (idCandidat == null) return "Réservation introuvable.";

        boolean confirme = "CONFIRMED".equalsIgnoreCase(nouveauStatut);
        ContentValues cv = new ContentValues();
        cv.put("status", confirme ? "CONFIRMED" : "CANCELLED");
        cv.put("certificate_generated", confirme ? 1 : 0);
        db.update(DatabaseHelper.TABLE_HOUSING_BOOKINGS, cv, "id = ?", new String[]{idReservation});

        // Si la réservation est validée, on met l'attestation PDF du candidat en statut READY
        if (confirme) {
            ContentValues docCv = new ContentValues();
            docCv.put("status", VisaDocument.Status.READY.name());
            docCv.put("updated_at", DatabaseHelper.dateAffichageActuelle());
            db.update(DatabaseHelper.TABLE_VISA_DOCUMENTS, docCv, "user_id = ? AND doc_type = ?",
                    new String[]{idCandidat, VisaDocument.Type.ATTESTATION_LOGEMENT.name()});
            DocumentRepository.recalculerScoreVisa(db, idCandidat);
        }
        return null;
    }

    // Ajoute un nouveau logement dans SQLite depuis le formulaire Administrateur
    public String adminCreer(String titre, String description, String pays, String ville,
                             String adresse, int loyerMensuel, int surfaceM2,
                             String typeLogement, int placesTotales, int placesOccupees,
                             String equipements, String clePhoto, boolean estMeuble,
                             boolean estEligibleVisa, String nomHebergeur, String infoNaissanceHebergeur,
                             String galerieImages) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";
        if (titre == null || titre.trim().length() < 3) return "Titre du logement requis.";
        if (ville == null || ville.trim().isEmpty()) return "Ville requise.";
        if (loyerMensuel <= 0) return "Loyer mensuel invalide.";

        ContentValues cv = new ContentValues();
        cv.put("id", UUID.randomUUID().toString());
        cv.put("title", titre.trim());
        cv.put("description", description != null && !description.trim().isEmpty()
                ? description.trim() : "Logement certifié Visa-Ready par Vayasli.");
        cv.put("country", pays != null && !pays.trim().isEmpty() ? pays.trim() : "France");
        cv.put("city", ville.trim());
        cv.put("address", adresse != null && !adresse.trim().isEmpty() ? adresse.trim() : ville.trim());
        cv.put("monthly_rent", loyerMensuel);
        cv.put("currency_symbol", MobilityRepository.getDevisePourPays(pays));
        cv.put("surface_sqm", Math.max(10, surfaceM2));
        cv.put("housing_type", normaliserType(typeLogement));
        cv.put("total_spots", Math.max(1, placesTotales));
        cv.put("occupied_spots", Math.max(0, Math.min(placesOccupees, Math.max(1, placesTotales))));
        cv.put("amenities", equipements != null && !equipements.trim().isEmpty()
                ? equipements.trim() : "Meublé,Charges incl.,Fibre Optique");
        cv.put("photo_key", clePhoto != null ? clePhoto : "paris");

        // La première photo de la galerie sert aussi d'image principale sur la carte
        if (galerieImages != null && !galerieImages.trim().isEmpty()) {
            cv.put("gallery_images", galerieImages.trim());
            cv.put("image_url", galerieImages.split("\\|")[0].trim());
        }

        cv.put("is_furnished", estMeuble ? 1 : 0);
        cv.put("is_visa_ready", estEligibleVisa ? 1 : 0);
        cv.put("is_available", 1);
        cv.put("host_full_name", nomHebergeur != null && !nomHebergeur.trim().isEmpty()
                ? nomHebergeur.trim() : "M. Jean-Pierre Laurent");
        cv.put("host_birth_info", infoNaissanceHebergeur != null && !infoNaissanceHebergeur.trim().isEmpty()
                ? infoNaissanceHebergeur.trim() : "né le 14/05/1975 à Paris");
        cv.put("rating", 4.8);
        cv.put("reviews_count", 1);
        cv.put("created_at", DatabaseHelper.maintenantIso());

        dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_HOUSING, null, cv);
        return null;
    }

    // Met à jour un logement existant dans SQLite
    public String adminModifier(String id, String titre, String description, String pays, String ville,
                                String adresse, int loyerMensuel, int surfaceM2,
                                String typeLogement, int placesTotales, int placesOccupees,
                                String equipements, boolean estMeuble, boolean estEligibleVisa,
                                boolean estDisponible, String nomHebergeur, String infoNaissanceHebergeur,
                                String galerieImages) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";
        if (titre == null || titre.trim().length() < 3) return "Titre du logement requis.";

        ContentValues cv = new ContentValues();
        cv.put("title", titre.trim());
        cv.put("description", description != null ? description.trim() : "");
        cv.put("country", pays != null ? pays.trim() : "France");
        cv.put("city", ville != null ? ville.trim() : "Paris");
        cv.put("address", adresse != null ? adresse.trim() : "");
        cv.put("monthly_rent", Math.max(100, loyerMensuel));
        cv.put("currency_symbol", MobilityRepository.getDevisePourPays(pays));
        cv.put("surface_sqm", Math.max(10, surfaceM2));
        cv.put("housing_type", normaliserType(typeLogement));
        cv.put("total_spots", Math.max(1, placesTotales));
        cv.put("occupied_spots", Math.max(0, Math.min(placesOccupees, Math.max(1, placesTotales))));
        cv.put("amenities", equipements != null ? equipements.trim() : "Meublé");

        if (galerieImages != null && !galerieImages.trim().isEmpty()) {
            cv.put("gallery_images", galerieImages.trim());
            cv.put("image_url", galerieImages.split("\\|")[0].trim());
        }

        cv.put("is_furnished", estMeuble ? 1 : 0);
        cv.put("is_visa_ready", estEligibleVisa ? 1 : 0);
        cv.put("is_available", estDisponible ? 1 : 0);
        cv.put("host_full_name", nomHebergeur != null && !nomHebergeur.trim().isEmpty()
                ? nomHebergeur.trim() : "M. Jean-Pierre Laurent");
        cv.put("host_birth_info", infoNaissanceHebergeur != null && !infoNaissanceHebergeur.trim().isEmpty()
                ? infoNaissanceHebergeur.trim() : "né le 14/05/1975 à Paris");

        int lignes = dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_HOUSING, cv, "id = ?", new String[]{id});
        return lignes > 0 ? null : "Logement introuvable.";
    }

    // Supprime un logement de la base
    public String adminSupprimer(String id) {
        if (!authManager.estAdminConnecte()) return "Accès réservé aux administrateurs.";
        int supprime = dbHelper.getWritableDatabase().delete(
                DatabaseHelper.TABLE_HOUSING, "id = ?", new String[]{id});
        return supprime > 0 ? null : "Échec de la suppression.";
    }

    // Choisit une photo locale par défaut si le logement n'a pas d'image personnalisée
    public static int resoudreImageDefaut(String clePhoto) {
        if ("latin".equalsIgnoreCase(clePhoto) || "marais".equalsIgnoreCase(clePhoto)) {
            return R.drawable.photo_housing_latin;
        }
        if ("lyon".equalsIgnoreCase(clePhoto)) {
            return R.drawable.photo_housing_lyon;
        }
        if ("berlin".equalsIgnoreCase(clePhoto)) {
            return R.drawable.photo_housing_berlin;
        }
        if ("montreal".equalsIgnoreCase(clePhoto)) {
            return R.drawable.photo_housing_montreal;
        }
        if ("toulouse".equalsIgnoreCase(clePhoto) || "bordeaux".equalsIgnoreCase(clePhoto)) {
            return R.drawable.photo_housing_toulouse;
        }
        return R.drawable.photo_housing_bastille;
    }

    private static String normaliserType(String brut) {
        if ("COLOCATION".equalsIgnoreCase(brut) || "COLIVING".equalsIgnoreCase(brut)) return "COLOCATION";
        if ("APARTMENT".equalsIgnoreCase(brut) || "APPARTEMENT".equalsIgnoreCase(brut)) return "APARTMENT";
        return "STUDIO";
    }

    // Convertit une ligne SQLite en objet Logement (avec valeurs par défaut pour les colonnes optionnelles)
    private Logement convertirLogement(Cursor c) {
        int idxImg = c.getColumnIndex("image_url");
        int idxMeuble = c.getColumnIndex("is_furnished");
        int idxHebergeur = c.getColumnIndex("host_full_name");
        int idxNaissance = c.getColumnIndex("host_birth_info");
        int idxLat = c.getColumnIndex("latitude");
        int idxLng = c.getColumnIndex("longitude");
        int idxGalerie = c.getColumnIndex("gallery_images");

        double lat = idxLat != -1 ? c.getDouble(idxLat) : 48.8566;
        double lng = idxLng != -1 ? c.getDouble(idxLng) : 2.3522;

        return new Logement(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("description")),
                c.getString(c.getColumnIndexOrThrow("country")),
                c.getString(c.getColumnIndexOrThrow("city")),
                c.getString(c.getColumnIndexOrThrow("address")),
                c.getInt(c.getColumnIndexOrThrow("monthly_rent")),
                c.getString(c.getColumnIndexOrThrow("currency_symbol")),
                c.getInt(c.getColumnIndexOrThrow("surface_sqm")),
                c.getString(c.getColumnIndexOrThrow("housing_type")),
                c.getInt(c.getColumnIndexOrThrow("total_spots")),
                c.getInt(c.getColumnIndexOrThrow("occupied_spots")),
                c.getString(c.getColumnIndexOrThrow("amenities")),
                c.getString(c.getColumnIndexOrThrow("photo_key")),
                idxImg != -1 ? c.getString(idxImg) : null,
                idxMeuble == -1 || c.getInt(idxMeuble) == 1,
                c.getInt(c.getColumnIndexOrThrow("is_visa_ready")) == 1,
                c.getInt(c.getColumnIndexOrThrow("is_available")) == 1,
                idxHebergeur != -1 ? c.getString(idxHebergeur) : "M. Jean-Pierre Laurent",
                idxNaissance != -1 ? c.getString(idxNaissance) : "né le 14/05/1975 à Paris",
                c.getDouble(c.getColumnIndexOrThrow("rating")),
                c.getInt(c.getColumnIndexOrThrow("reviews_count")),
                c.getString(c.getColumnIndexOrThrow("created_at")),
                lat,
                lng,
                idxGalerie != -1 ? c.getString(idxGalerie) : null
        );
    }
}
