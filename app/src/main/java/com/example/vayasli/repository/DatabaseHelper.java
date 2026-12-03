package com.example.vayasli.repository;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.vayasli.model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

// Classe centrale qui gère la base SQLite locale (8 tables, migrations et utilitaires)
public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "vayasli_auth.db";
    public static final int DB_VERSION = 11;

    // Noms des 8 tables de la base de données
    public static final String TABLE_USERS = "users";
    public static final String TABLE_MOBILITY_PROFILES = "mobility_profiles";
    public static final String TABLE_VISA_CHECKLIST = "visa_checklist";
    public static final String TABLE_VISA_DOCUMENTS = "visa_documents";
    public static final String TABLE_HOUSING = "housing_listings";
    public static final String TABLE_HOUSING_BOOKINGS = "housing_bookings";
    public static final String TABLE_JOB_OFFERS = "job_offers";
    public static final String TABLE_JOB_APPLICATIONS = "job_applications";

    // Sel utilisé avec SHA-256 pour renforcer le hachage des mots de passe
    private static final String SEL_HACHAGE = "Vayasli_RBAC_2026_Salt!";

    // Instance unique (Singleton) pour partager la même connexion SQLite dans toute l'app
    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        // Ouvre la base dès le démarrage pour déclencher onCreate ou onUpgrade si besoin
        getWritableDatabase();
    }

    // Appelé une seule fois à la toute première installation de l'application
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_USERS + " ("
                + "id TEXT PRIMARY KEY, "
                + "full_name TEXT NOT NULL, "
                + "email TEXT NOT NULL UNIQUE, "
                + "password_hash TEXT NOT NULL, "
                + "role TEXT NOT NULL DEFAULT 'CANDIDAT', "
                + "onboarding_completed INTEGER NOT NULL DEFAULT 0, "
                + "is_premium INTEGER NOT NULL DEFAULT 0, "
                + "is_banned INTEGER NOT NULL DEFAULT 0, "
                + "avatar_path TEXT, "
                + "created_at TEXT NOT NULL"
                + ")");

        creerTablesMetier(db);

        // On crée le compte Administrateur par défaut pour pouvoir gérer la plateforme
        creerUtilisateurInitial(db, "Administrateur Vayasli", "admin@vayasli.com", "Admin123!",
                User.Role.ADMIN, true, true, false);
    }

    // Crée les 7 tables métier (profil mobilité, visa, logements, réservations, emplois)
    public void creerTablesMetier(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_MOBILITY_PROFILES + " ("
                + "user_id TEXT PRIMARY KEY, "
                + "destination_country TEXT NOT NULL, "
                + "education_level TEXT NOT NULL, "
                + "target_city TEXT NOT NULL, "
                + "monthly_budget INTEGER NOT NULL DEFAULT 1200, "
                + "currency_symbol TEXT NOT NULL DEFAULT '€', "
                + "arrival_date TEXT NOT NULL, "
                + "nationality TEXT NOT NULL, "
                + "visa_status TEXT NOT NULL DEFAULT 'NO_VISA', "
                + "visa_readiness_score INTEGER NOT NULL DEFAULT 20, "
                + "updated_at TEXT NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_VISA_CHECKLIST + " ("
                + "id TEXT PRIMARY KEY, "
                + "user_id TEXT NOT NULL, "
                + "title TEXT NOT NULL, "
                + "subtitle TEXT NOT NULL, "
                + "status TEXT NOT NULL DEFAULT 'PENDING', "
                + "sort_order INTEGER NOT NULL DEFAULT 0"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_VISA_DOCUMENTS + " ("
                + "id TEXT PRIMARY KEY, "
                + "document_code TEXT NOT NULL, "
                + "user_id TEXT NOT NULL, "
                + "category TEXT NOT NULL, "
                + "doc_type TEXT NOT NULL, "
                + "title TEXT NOT NULL, "
                + "file_url TEXT, "
                + "status TEXT NOT NULL DEFAULT 'MISSING', "
                + "rejection_reason TEXT, "
                + "updated_at TEXT NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_HOUSING + " ("
                + "id TEXT PRIMARY KEY, "
                + "title TEXT NOT NULL, "
                + "description TEXT NOT NULL, "
                + "country TEXT NOT NULL, "
                + "city TEXT NOT NULL, "
                + "address TEXT NOT NULL, "
                + "monthly_rent INTEGER NOT NULL, "
                + "currency_symbol TEXT NOT NULL DEFAULT '€', "
                + "surface_sqm INTEGER NOT NULL, "
                + "housing_type TEXT NOT NULL DEFAULT 'STUDIO', "
                + "total_spots INTEGER NOT NULL DEFAULT 1, "
                + "occupied_spots INTEGER NOT NULL DEFAULT 0, "
                + "amenities TEXT NOT NULL, "
                + "photo_key TEXT NOT NULL DEFAULT 'paris', "
                + "image_url TEXT, "
                + "gallery_images TEXT, "
                + "is_furnished INTEGER NOT NULL DEFAULT 1, "
                + "is_visa_ready INTEGER NOT NULL DEFAULT 1, "
                + "is_available INTEGER NOT NULL DEFAULT 1, "
                + "host_full_name TEXT NOT NULL DEFAULT 'M. Jean-Pierre Laurent', "
                + "host_birth_info TEXT NOT NULL DEFAULT 'né le 14/05/1975 à Paris', "
                + "rating REAL NOT NULL DEFAULT 4.8, "
                + "reviews_count INTEGER NOT NULL DEFAULT 18, "
                + "latitude REAL NOT NULL DEFAULT 48.8566, "
                + "longitude REAL NOT NULL DEFAULT 2.3522, "
                + "created_at TEXT NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_HOUSING_BOOKINGS + " ("
                + "id TEXT PRIMARY KEY, "
                + "user_id TEXT NOT NULL, "
                + "housing_id TEXT NOT NULL, "
                + "housing_title TEXT NOT NULL, "
                + "housing_address TEXT NOT NULL, "
                + "monthly_rent INTEGER NOT NULL, "
                + "status TEXT NOT NULL DEFAULT 'PENDING', "
                + "certificate_generated INTEGER NOT NULL DEFAULT 0, "
                + "created_at TEXT NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_JOB_OFFERS + " ("
                + "id TEXT PRIMARY KEY, "
                + "title TEXT NOT NULL, "
                + "company_name TEXT NOT NULL, "
                + "company_logo_url TEXT, "
                + "category TEXT NOT NULL DEFAULT 'TUTORAT', "
                + "contract_type TEXT NOT NULL DEFAULT 'Temps partiel', "
                + "country TEXT NOT NULL DEFAULT 'France', "
                + "location TEXT NOT NULL, "
                + "hourly_rate REAL NOT NULL DEFAULT 15.0, "
                + "currency_symbol TEXT NOT NULL DEFAULT '€', "
                + "weekly_hours TEXT NOT NULL DEFAULT '15h / sem', "
                + "description TEXT NOT NULL, "
                + "visa_legal_note TEXT NOT NULL, "
                + "is_visa_compatible INTEGER NOT NULL DEFAULT 1, "
                + "latitude REAL NOT NULL DEFAULT 48.8566, "
                + "longitude REAL NOT NULL DEFAULT 2.3522, "
                + "created_at TEXT NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_JOB_APPLICATIONS + " ("
                + "id TEXT PRIMARY KEY, "
                + "user_id TEXT NOT NULL, "
                + "job_offer_id TEXT NOT NULL, "
                + "status TEXT NOT NULL DEFAULT 'ENVOYEE', "
                + "applied_at TEXT NOT NULL, "
                + "UNIQUE(user_id, job_offer_id)"
                + ")");
    }

    // Met à jour la structure de la base quand DB_VERSION augmente, sans perdre les données
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN is_banned INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
                db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
                onCreate(db);
                return;
            }
        }
        if (oldVersion < 6) {
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING + " ADD COLUMN is_furnished INTEGER NOT NULL DEFAULT 1"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING + " ADD COLUMN host_full_name TEXT NOT NULL DEFAULT 'M. Jean-Pierre Laurent'"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING + " ADD COLUMN host_birth_info TEXT NOT NULL DEFAULT 'né le 14/05/1975 à Paris'"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING_BOOKINGS + " ADD COLUMN certificate_generated INTEGER NOT NULL DEFAULT 0"); } catch (Exception ignored) {}
        }
        if (oldVersion < 8) {
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING + " ADD COLUMN image_url TEXT"); } catch (Exception ignored) {}
            creerTablesMetier(db);
        }
        if (oldVersion < 9) {
            try { db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN avatar_path TEXT"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING + " ADD COLUMN latitude REAL NOT NULL DEFAULT 48.8566"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING + " ADD COLUMN longitude REAL NOT NULL DEFAULT 2.3522"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE " + TABLE_JOB_OFFERS + " ADD COLUMN latitude REAL NOT NULL DEFAULT 48.8566"); } catch (Exception ignored) {}
            try { db.execSQL("ALTER TABLE " + TABLE_JOB_OFFERS + " ADD COLUMN longitude REAL NOT NULL DEFAULT 2.3522"); } catch (Exception ignored) {}
        }
        if (oldVersion < 10) {
            try { db.execSQL("ALTER TABLE " + TABLE_HOUSING + " ADD COLUMN gallery_images TEXT"); } catch (Exception ignored) {}
        }
    }

    // Insère un compte de départ (ignore si l'e-mail existe déjà)
    private void creerUtilisateurInitial(SQLiteDatabase db, String nomComplet, String email, String motDePasse,
                                         User.Role role, boolean onboardingTermine, boolean estPremium, boolean estBanni) {
        ContentValues valeurs = new ContentValues();
        valeurs.put("id", UUID.randomUUID().toString());
        valeurs.put("full_name", nomComplet);
        valeurs.put("email", email.toLowerCase(Locale.ROOT).trim());
        valeurs.put("password_hash", hacherMotDePasse(motDePasse));
        valeurs.put("role", role.name());
        valeurs.put("onboarding_completed", onboardingTermine ? 1 : 0);
        valeurs.put("is_premium", estPremium ? 1 : 0);
        valeurs.put("is_banned", estBanni ? 1 : 0);
        valeurs.put("created_at", maintenantIso());
        db.insertWithOnConflict(TABLE_USERS, null, valeurs, SQLiteDatabase.CONFLICT_IGNORE);
    }

    // Utilitaire rapide pour les requêtes COUNT(*) utilisées dans les statistiques
    public static int compterLignes(SQLiteDatabase db, String sql) {
        try (Cursor c = db.rawQuery(sql, null)) {
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
        }
        return 0;
    }

    // Transforme le mot de passe en empreinte SHA-256 salée (jamais stocké en clair)
    public static String hacherMotDePasse(String motDePasse) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encode = digest.digest((SEL_HACHAGE + motDePasse).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(encode.length * 2);
            for (byte b : encode) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) {
                    hex.append('0');
                }
                hex.append(h);
            }
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString((SEL_HACHAGE + motDePasse).hashCode());
        }
    }

    // Date au format ISO pour le tri chronologique en base
    public static String maintenantIso() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(new Date());
    }

    // Date lisible en français pour l'affichage dans l'interface
    public static String dateAffichageActuelle() {
        return new SimpleDateFormat("dd MMM yyyy", Locale.FRANCE).format(new Date());
    }
}
