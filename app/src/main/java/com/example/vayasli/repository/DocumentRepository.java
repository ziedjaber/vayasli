package com.example.vayasli.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.vayasli.model.AdminDocumentItem;
import com.example.vayasli.model.MobilityProfile;
import com.example.vayasli.model.User;
import com.example.vayasli.model.VisaDocument;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Gère les justificatifs visa envoyés par le candidat, les PDF générés et leur validation par l'Admin
public class DocumentRepository {

    private final DatabaseHelper dbHelper;
    private final AuthManager authManager;

    public DocumentRepository(DatabaseHelper dbHelper, AuthManager authManager) {
        this.dbHelper = dbHelper;
        this.authManager = authManager;
    }

    // Préfixe utilisé dans la référence officielle des documents (ex: FR-4821-H)
    private static String prefixePays(String pays) {
        if ("Germany".equalsIgnoreCase(pays) || "Allemagne".equalsIgnoreCase(pays)) return "DE";
        if ("Canada".equalsIgnoreCase(pays)) return "CA";
        if ("Australia".equalsIgnoreCase(pays) || "Australie".equalsIgnoreCase(pays)) return "AU";
        return "FR";
    }

    private static String creerCodeDocument(String pays, String suffixe) {
        int numero = 1000 + Math.abs(UUID.randomUUID().hashCode() % 9000);
        return prefixePays(pays) + "-" + numero + "-" + suffixe;
    }

    // Crée les 6 documents de base d'un candidat (4 justificatifs à envoyer + 2 PDF officiels)
    public static void initialiserDocumentsVisa(SQLiteDatabase db, String idUtilisateur, String pays) {
        db.delete(DatabaseHelper.TABLE_VISA_DOCUMENTS, "user_id = ?", new String[]{idUtilisateur});
        String date = DatabaseHelper.dateAffichageActuelle();

        insererDocument(db, idUtilisateur, creerCodeDocument(pays, "ID"), VisaDocument.Category.UPLOADED_PROOF,
                VisaDocument.Type.ID_VERIFICATION, "Vérification d'identité",
                "passport_verifie.pdf", VisaDocument.Status.APPROVED, null, date);

        insererDocument(db, idUtilisateur, creerCodeDocument(pays, "UN"), VisaDocument.Category.UPLOADED_PROOF,
                VisaDocument.Type.UNIVERSITY_ENROLLMENT, "Inscription universitaire",
                null, VisaDocument.Status.MISSING, null, date);

        insererDocument(db, idUtilisateur, creerCodeDocument(pays, "BK"), VisaDocument.Category.UPLOADED_PROOF,
                VisaDocument.Type.BANK_STATEMENT, "Relevé bancaire",
                null, VisaDocument.Status.MISSING, null, date);

        insererDocument(db, idUtilisateur, creerCodeDocument(pays, "HI"), VisaDocument.Category.UPLOADED_PROOF,
                VisaDocument.Type.HEALTH_INSURANCE, "Assurance santé",
                null, VisaDocument.Status.MISSING, null, date);

        insererDocument(db, idUtilisateur, prefixePays(pays) + "-7728-H", VisaDocument.Category.GENERATED_PDF,
                VisaDocument.Type.ATTESTATION_LOGEMENT, "Attestation de logement",
                "Attestation_Hebergement.pdf", VisaDocument.Status.READY, null, date);

        insererDocument(db, idUtilisateur, prefixePays(pays) + "-7729-M", VisaDocument.Category.GENERATED_PDF,
                VisaDocument.Type.LETTRE_MOTIVATION, "Lettre de motivation",
                "Lettre_de_Motivation_Visa.pdf", VisaDocument.Status.READY, null, date);

        recalculerScoreVisa(db, idUtilisateur);
    }

    private static void insererDocument(SQLiteDatabase db, String idUtilisateur, String code,
                                        VisaDocument.Category categorie, VisaDocument.Type type,
                                        String titre, String urlFichier, VisaDocument.Status statut,
                                        String motifRejet, String dateMiseAJour) {
        ContentValues cv = new ContentValues();
        cv.put("id", UUID.randomUUID().toString());
        cv.put("document_code", code);
        cv.put("user_id", idUtilisateur);
        cv.put("category", categorie.name());
        cv.put("doc_type", type.name());
        cv.put("title", titre);
        cv.put("file_url", urlFichier);
        cv.put("status", statut.name());
        cv.put("rejection_reason", motifRejet);
        cv.put("updated_at", dateMiseAJour);
        db.insert(DatabaseHelper.TABLE_VISA_DOCUMENTS, null, cv);
    }

    // Calcule le score visa du candidat (20 pts par pièce validée, 5 pts si en attente, 10 pts par PDF prêt)
    public static int recalculerScoreVisa(SQLiteDatabase db, String idUtilisateur) {
        int score = 0;
        try (Cursor c = db.query(DatabaseHelper.TABLE_VISA_DOCUMENTS, new String[]{"category", "status"},
                "user_id = ?", new String[]{idUtilisateur}, null, null, null)) {
            while (c.moveToNext()) {
                String categorie = c.getString(0);
                String statut = c.getString(1);
                if (VisaDocument.Category.UPLOADED_PROOF.name().equals(categorie)) {
                    if (VisaDocument.Status.APPROVED.name().equals(statut)) {
                        score += 20;
                    } else if (VisaDocument.Status.PENDING_REVIEW.name().equals(statut)) {
                        score += 5;
                    }
                } else if (VisaDocument.Category.GENERATED_PDF.name().equals(categorie)) {
                    if (VisaDocument.Status.READY.name().equals(statut)) {
                        score += 10;
                    }
                }
            }
        }

        if (score > 100) score = 100;

        // Sauvegarde le nouveau score dans la table mobility_profiles
        ContentValues prof = new ContentValues();
        prof.put("visa_readiness_score", score);
        prof.put("updated_at", DatabaseHelper.maintenantIso());
        db.update(DatabaseHelper.TABLE_MOBILITY_PROFILES, prof, "user_id = ?", new String[]{idUtilisateur});
        return score;
    }

    // Récupère tous les documents du candidat connecté (et les initialise si la liste est vide)
    public List<VisaDocument> getDocumentsCandidat() {
        List<VisaDocument> liste = new ArrayList<>();
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null) return liste;

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_VISA_DOCUMENTS, null, "user_id = ?",
                new String[]{actuel.id}, null, null, null)) {
            while (c.moveToNext()) {
                liste.add(convertirDocument(c));
            }
        }

        // Sécurité : si un compte n'avait pas encore ses documents, on les crée à la volée
        if (liste.isEmpty()) {
            MobilityProfile mp = authManager.mobilite().getProfilMobiliteParUtilisateur(actuel.id);
            String pays = mp != null ? mp.paysDestination : "France";
            initialiserDocumentsVisa(db, actuel.id, pays);
            try (Cursor c = db.query(DatabaseHelper.TABLE_VISA_DOCUMENTS, null, "user_id = ?",
                    new String[]{actuel.id}, null, null, null)) {
                while (c.moveToNext()) {
                    liste.add(convertirDocument(c));
                }
            }
        }
        return liste;
    }

    // Enregistre le fichier choisi par le candidat et passe le document en attente de validation Admin
    public String televerserJustificatif(VisaDocument.Type type, String nomFichierOuChemin) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null || actuel.estBanni) return "Session expirée.";
        if (nomFichierOuChemin == null || nomFichierOuChemin.trim().isEmpty()) {
            return "Veuillez sélectionner un fichier PDF, JPG ou PNG.";
        }

        getDocumentsCandidat();
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("file_url", nomFichierOuChemin.trim());
        cv.put("status", VisaDocument.Status.PENDING_REVIEW.name());
        cv.put("rejection_reason", (String) null);
        cv.put("updated_at", DatabaseHelper.dateAffichageActuelle());
        db.update(DatabaseHelper.TABLE_VISA_DOCUMENTS, cv, "user_id = ? AND doc_type = ?",
                new String[]{actuel.id, type.name()});

        recalculerScoreVisa(db, actuel.id);
        return null;
    }

    // Met à jour la référence et la date d'un document PDF officiel (Attestation ou Lettre)
    public VisaDocument genererDocumentOfficiel(VisaDocument.Type type) {
        User actuel = authManager.getUtilisateurConnecte();
        if (actuel == null) return null;

        getDocumentsCandidat();
        MobilityProfile mp = authManager.mobilite().getProfilMobiliteParUtilisateur(actuel.id);
        String pays = mp != null ? mp.paysDestination : "France";
        String suffixe = (type == VisaDocument.Type.ATTESTATION_LOGEMENT) ? "H" : "M";
        String nouveauCode = creerCodeDocument(pays, suffixe);
        String nomFichier = (type == VisaDocument.Type.ATTESTATION_LOGEMENT)
                ? "Attestation_Hebergement_" + nouveauCode + ".pdf"
                : "Lettre_Motivation_" + nouveauCode + ".pdf";

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("document_code", nouveauCode);
        cv.put("file_url", nomFichier);
        cv.put("status", VisaDocument.Status.READY.name());
        cv.put("updated_at", DatabaseHelper.dateAffichageActuelle());
        db.update(DatabaseHelper.TABLE_VISA_DOCUMENTS, cv, "user_id = ? AND doc_type = ?",
                new String[]{actuel.id, type.name()});
        recalculerScoreVisa(db, actuel.id);

        try (Cursor c = db.query(DatabaseHelper.TABLE_VISA_DOCUMENTS, null, "user_id = ? AND doc_type = ?",
                new String[]{actuel.id, type.name()}, null, null, null)) {
            if (c.moveToFirst()) return convertirDocument(c);
        }
        return null;
    }

    public VisaDocument getDocumentParId(String idDoc) {
        if (idDoc == null) return null;
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_VISA_DOCUMENTS, null, "id = ?",
                new String[]{idDoc}, null, null, null)) {
            if (c.moveToFirst()) return convertirDocument(c);
        }
        return null;
    }

    // Liste les justificatifs envoyés par tous les candidats avec leurs infos (jointure SQL) pour l'Admin
    public List<AdminDocumentItem> adminListerDocuments(String filtreStatut) {
        List<AdminDocumentItem> resultats = new ArrayList<>();
        if (!authManager.estAdminConnecte()) return resultats;

        StringBuilder sql = new StringBuilder(
                "SELECT d.*, u.full_name, u.email, "
                        + "COALESCE(m.destination_country, 'France') AS dest_country, "
                        + "COALESCE(m.target_city, 'Paris') AS dest_city "
                        + "FROM " + DatabaseHelper.TABLE_VISA_DOCUMENTS + " d "
                        + "INNER JOIN " + DatabaseHelper.TABLE_USERS + " u ON d.user_id = u.id "
                        + "LEFT JOIN " + DatabaseHelper.TABLE_MOBILITY_PROFILES + " m ON d.user_id = m.user_id "
                        + "WHERE d.category = 'UPLOADED_PROOF' AND d.status != 'MISSING'");

        List<String> args = new ArrayList<>();
        if (filtreStatut != null && !"ALL".equalsIgnoreCase(filtreStatut)) {
            sql.append(" AND d.status = ?");
            args.add(filtreStatut);
        }
        // On place d'abord les documents en attente pour faciliter le travail de l'administrateur
        sql.append(" ORDER BY CASE d.status WHEN 'PENDING_REVIEW' THEN 0 WHEN 'REJECTED' THEN 1 ELSE 2 END, d.updated_at DESC");

        try (Cursor c = dbHelper.getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                resultats.add(new AdminDocumentItem(
                        convertirDocument(c),
                        c.getString(c.getColumnIndexOrThrow("full_name")),
                        c.getString(c.getColumnIndexOrThrow("email")),
                        c.getString(c.getColumnIndexOrThrow("dest_country")),
                        c.getString(c.getColumnIndexOrThrow("dest_city"))
                ));
            }
        }
        return resultats;
    }

    // Approuve ou rejette un justificatif côté Admin, puis recalcule aussitôt le score visa du candidat
    public String adminValiderDocument(String idDoc, boolean approuver, String motifRejet) {
        if (!authManager.estAdminConnecte()) return "Action non autorisée : rôle ADMIN requis.";
        VisaDocument doc = getDocumentParId(idDoc);
        if (doc == null) return "Document introuvable.";
        if (!approuver && (motifRejet == null || motifRejet.trim().isEmpty())) {
            return "Veuillez indiquer la raison du refus.";
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", approuver ? VisaDocument.Status.APPROVED.name() : VisaDocument.Status.REJECTED.name());
        cv.put("rejection_reason", approuver ? null : motifRejet.trim());
        cv.put("updated_at", DatabaseHelper.dateAffichageActuelle());
        db.update(DatabaseHelper.TABLE_VISA_DOCUMENTS, cv, "id = ?", new String[]{idDoc});

        recalculerScoreVisa(db, doc.idUtilisateur);
        return null;
    }

    // Transforme une ligne SQLite en objet VisaDocument
    private VisaDocument convertirDocument(Cursor c) {
        return new VisaDocument(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("document_code")),
                c.getString(c.getColumnIndexOrThrow("user_id")),
                VisaDocument.Category.valueOf(c.getString(c.getColumnIndexOrThrow("category"))),
                VisaDocument.Type.valueOf(c.getString(c.getColumnIndexOrThrow("doc_type"))),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("file_url")),
                VisaDocument.Status.valueOf(c.getString(c.getColumnIndexOrThrow("status"))),
                c.getString(c.getColumnIndexOrThrow("rejection_reason")),
                c.getString(c.getColumnIndexOrThrow("updated_at"))
        );
    }
}
