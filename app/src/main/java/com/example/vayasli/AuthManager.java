package com.example.vayasli;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Patterns;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * SQLite User & RBAC Manager:
 * - Handles Authentication (Login, Signup, Google OAuth, Session Token)
 * - Enforces Ban checks (banned accounts cannot log in or keep active sessions)
 * - Role-based CRUD on SQLite `users` table:
 *     * CANDIDAT: Create (Signup), Read own profile, Update own profile/password, Delete own account
 *     * ADMIN: Create any user (CANDIDAT/ADMIN), Read/Search/Filter all users, Update any user & role,
 *              Ban / Unban users, Delete users (with self-protection).
 */
public class AuthManager extends SQLiteOpenHelper {

    private static final String DB_NAME = "vayasli_auth.db";
    private static final int DB_VERSION = 5;
    private static final String TABLE_USERS = "users";
    private static final String TABLE_MOBILITY_PROFILES = "mobility_profiles";
    private static final String TABLE_VISA_CHECKLIST = "visa_checklist";
    private static final String TABLE_VISA_DOCUMENTS = "visa_documents";
    private static final String TABLE_HOUSING = "housing_listings";
    private static final String TABLE_HOUSING_FAVORITES = "housing_favorites";
    private static final String TABLE_HOUSING_BOOKINGS = "housing_bookings";

    private static final String PREFS_SESSION = "vayasli_auth_session";
    private static final String KEY_TOKEN = "session_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String HASH_SALT = "Vayasli_RBAC_2026_Salt!";

    private static AuthManager instance;
    private final SharedPreferences sessionPrefs;

    public enum Role {
        CANDIDAT,
        ADMIN
    }

    public enum VisaStatus {
        NO_VISA,
        APPLIED,
        GRANTED
    }

    public enum DocumentCategory {
        UPLOADED_PROOF,
        GENERATED_PDF
    }

    public enum DocumentType {
        ID_VERIFICATION,
        UNIVERSITY_ENROLLMENT,
        BANK_STATEMENT,
        HEALTH_INSURANCE,
        ATTESTATION_LOGEMENT,
        LETTRE_MOTIVATION
    }

    public enum DocumentStatus {
        MISSING,
        PENDING_REVIEW,
        APPROVED,
        REJECTED,
        READY
    }

    public static class VisaDocument {
        public final String id;
        public final String documentCode;
        public final String userId;
        public final DocumentCategory category;
        public final DocumentType type;
        public final String title;
        public final String fileUrl;
        public final DocumentStatus status;
        public final String rejectionReason;
        public final String updatedAt;

        public VisaDocument(String id, String documentCode, String userId,
                            DocumentCategory category, DocumentType type, String title,
                            String fileUrl, DocumentStatus status, String rejectionReason,
                            String updatedAt) {
            this.id = id;
            this.documentCode = documentCode;
            this.userId = userId;
            this.category = category;
            this.type = type;
            this.title = title;
            this.fileUrl = fileUrl;
            this.status = status;
            this.rejectionReason = rejectionReason;
            this.updatedAt = updatedAt;
        }
    }

    public static class AdminDocumentItem {
        public final VisaDocument document;
        public final String candidateName;
        public final String candidateEmail;
        public final String destinationCountry;
        public final String targetCity;

        public AdminDocumentItem(VisaDocument document, String candidateName, String candidateEmail,
                                 String destinationCountry, String targetCity) {
            this.document = document;
            this.candidateName = candidateName;
            this.candidateEmail = candidateEmail;
            this.destinationCountry = destinationCountry;
            this.targetCity = targetCity;
        }
    }

    public static class HousingListing {
        public final String id;
        public final String title;
        public final String description;
        public final String country;
        public final String city;
        public final String address;
        public final int monthlyRent;
        public final String currencySymbol;
        public final int surfaceSqm;
        public final String housingType; // STUDIO or COLOCATION
        public final int totalSpots;
        public final int occupiedSpots;
        public final String amenities;
        public final String photoKey;
        public final boolean isVisaReady;
        public final boolean isAvailable;
        public final double rating;
        public final int reviewsCount;
        public final String createdAt;

        public HousingListing(String id, String title, String description, String country, String city,
                              String address, int monthlyRent, String currencySymbol, int surfaceSqm,
                              String housingType, int totalSpots, int occupiedSpots, String amenities,
                              String photoKey, boolean isVisaReady, boolean isAvailable,
                              double rating, int reviewsCount, String createdAt) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.country = country;
            this.city = city;
            this.address = address;
            this.monthlyRent = monthlyRent;
            this.currencySymbol = currencySymbol;
            this.surfaceSqm = surfaceSqm;
            this.housingType = housingType;
            this.totalSpots = totalSpots;
            this.occupiedSpots = occupiedSpots;
            this.amenities = amenities;
            this.photoKey = photoKey;
            this.isVisaReady = isVisaReady;
            this.isAvailable = isAvailable;
            this.rating = rating;
            this.reviewsCount = reviewsCount;
            this.createdAt = createdAt;
        }
    }

    public static class MobilityProfile {
        public final String userId;
        public final String destinationCountry;
        public final String educationLevel;
        public final String targetCity;
        public final int monthlyBudget;
        public final String currencySymbol;
        public final String arrivalDate;
        public final String nationality;
        public final VisaStatus visaStatus;
        public final int visaReadinessScore;
        public final String updatedAt;

        public MobilityProfile(String userId, String destinationCountry, String educationLevel,
                               String targetCity, int monthlyBudget, String currencySymbol,
                               String arrivalDate, String nationality, VisaStatus visaStatus,
                               int visaReadinessScore, String updatedAt) {
            this.userId = userId;
            this.destinationCountry = destinationCountry;
            this.educationLevel = educationLevel;
            this.targetCity = targetCity;
            this.monthlyBudget = monthlyBudget;
            this.currencySymbol = currencySymbol;
            this.arrivalDate = arrivalDate;
            this.nationality = nationality;
            this.visaStatus = visaStatus;
            this.visaReadinessScore = visaReadinessScore;
            this.updatedAt = updatedAt;
        }
    }

    public static class VisaChecklistItem {
        public final String id;
        public final String userId;
        public final String title;
        public final String subtitle;
        public final String status; // APPROVED, PENDING, ACTION_REQUIRED
        public final int sortOrder;

        public VisaChecklistItem(String id, String userId, String title, String subtitle, String status, int sortOrder) {
            this.id = id;
            this.userId = userId;
            this.title = title;
            this.subtitle = subtitle;
            this.status = status;
            this.sortOrder = sortOrder;
        }
    }

    public static class User {
        public final String id;
        public final String fullName;
        public final String email;
        public final String passwordHash;
        public final Role role;
        public final boolean onboardingCompleted;
        public final boolean isPremium;
        public final boolean isBanned;
        public final String createdAt;

        public User(String id, String fullName, String email, String passwordHash,
                    Role role, boolean onboardingCompleted, boolean isPremium,
                    boolean isBanned, String createdAt) {
            this.id = id;
            this.fullName = fullName;
            this.email = email;
            this.passwordHash = passwordHash;
            this.role = role;
            this.onboardingCompleted = onboardingCompleted;
            this.isPremium = isPremium;
            this.isBanned = isBanned;
            this.createdAt = createdAt;
        }
    }

    public static class AuthResult {
        public final boolean success;
        public final String errorMessage;
        public final User user;

        private AuthResult(boolean success, String errorMessage, User user) {
            this.success = success;
            this.errorMessage = errorMessage;
            this.user = user;
        }

        public static AuthResult ok(User user) {
            return new AuthResult(true, null, user);
        }

        public static AuthResult error(String message) {
            return new AuthResult(false, message, null);
        }
    }

    public static synchronized AuthManager getInstance(Context context) {
        if (instance == null) {
            instance = new AuthManager(context.getApplicationContext());
        }
        return instance;
    }

    private AuthManager(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.sessionPrefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE);
        getWritableDatabase();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTableSql = "CREATE TABLE " + TABLE_USERS + " ("
                + "id TEXT PRIMARY KEY, "
                + "full_name TEXT NOT NULL, "
                + "email TEXT NOT NULL UNIQUE, "
                + "password_hash TEXT NOT NULL, "
                + "role TEXT NOT NULL DEFAULT 'CANDIDAT', "
                + "onboarding_completed INTEGER NOT NULL DEFAULT 0, "
                + "is_premium INTEGER NOT NULL DEFAULT 0, "
                + "is_banned INTEGER NOT NULL DEFAULT 0, "
                + "created_at TEXT NOT NULL"
                + ")";
        db.execSQL(createTableSql);
        createMobilityTables(db);

        // Seed accounts for immediate testing
        seedUser(db, "Administrateur Vayasli", "admin@vayasli.com", "Admin123!", Role.ADMIN, true, true, false);
        String alexId = seedUser(db, "Alex Rivera", "candidat@vayasli.com", "Candidat123!", Role.CANDIDAT, true, false, false);
        seedUser(db, "Yasmina El Amrani", "yasmina@vayasli.com", "Candidat123!", Role.CANDIDAT, false, false, false);
        seedUser(db, "Marc Lambert", "marc@vayasli.com", "Candidat123!", Role.CANDIDAT, true, true, true);

        // Seed MobilityProfile & Visa Checklist for Alex Rivera
        seedMobilityProfile(db, alexId, "France", "Master's Degree", "Paris", 1200, "€",
                "September 1, 2026", "Maroc", VisaStatus.APPLIED, 60);
    }

    private void createMobilityTables(SQLiteDatabase db) {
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
                + "is_visa_ready INTEGER NOT NULL DEFAULT 1, "
                + "is_available INTEGER NOT NULL DEFAULT 1, "
                + "rating REAL NOT NULL DEFAULT 4.8, "
                + "reviews_count INTEGER NOT NULL DEFAULT 18, "
                + "created_at TEXT NOT NULL"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_HOUSING_FAVORITES + " ("
                + "user_id TEXT NOT NULL, "
                + "housing_id TEXT NOT NULL, "
                + "PRIMARY KEY (user_id, housing_id)"
                + ")");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_HOUSING_BOOKINGS + " ("
                + "id TEXT PRIMARY KEY, "
                + "user_id TEXT NOT NULL, "
                + "housing_id TEXT NOT NULL, "
                + "housing_title TEXT NOT NULL, "
                + "housing_address TEXT NOT NULL, "
                + "monthly_rent INTEGER NOT NULL, "
                + "status TEXT NOT NULL DEFAULT 'CONFIRMED', "
                + "created_at TEXT NOT NULL"
                + ")");

        seedDefaultHousingIfEmpty(db);
    }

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
        if (oldVersion < 5) {
            createMobilityTables(db);
        }
    }

    private String seedUser(SQLiteDatabase db, String fullName, String email, String rawPassword,
                            Role role, boolean onboardingCompleted, boolean isPremium, boolean isBanned) {
        String id = UUID.randomUUID().toString();
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("full_name", fullName);
        values.put("email", email.toLowerCase(Locale.ROOT).trim());
        values.put("password_hash", hashPassword(rawPassword));
        values.put("role", role.name());
        values.put("onboarding_completed", onboardingCompleted ? 1 : 0);
        values.put("is_premium", isPremium ? 1 : 0);
        values.put("is_banned", isBanned ? 1 : 0);
        values.put("created_at", nowIso());
        db.insertWithOnConflict(TABLE_USERS, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        return id;
    }

    private void seedMobilityProfile(SQLiteDatabase db, String userId, String country, String education,
                                     String city, int budget, String currency, String arrivalDate,
                                     String nationality, VisaStatus status, int score) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("destination_country", country);
        cv.put("education_level", education);
        cv.put("target_city", city);
        cv.put("monthly_budget", budget);
        cv.put("currency_symbol", currency);
        cv.put("arrival_date", arrivalDate);
        cv.put("nationality", nationality);
        cv.put("visa_status", status.name());
        cv.put("visa_readiness_score", score);
        cv.put("updated_at", nowIso());
        db.insertWithOnConflict(TABLE_MOBILITY_PROFILES, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        initVisaChecklist(db, userId, country, status);
        initVisaDocumentsForUser(db, userId, country, true);
    }

    // =========================================================================
    // AUTHENTICATION & BAN CHECK
    // =========================================================================

    public AuthResult login(String rawEmail, String rawPassword) {
        if (rawEmail == null || rawEmail.trim().isEmpty()) {
            return AuthResult.error("Veuillez saisir votre adresse e-mail.");
        }
        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return AuthResult.error("Format d'adresse e-mail invalide.");
        }
        if (rawPassword == null || rawPassword.isEmpty()) {
            return AuthResult.error("Veuillez saisir votre mot de passe.");
        }

        User user = findUserByEmail(email);
        if (user == null || !user.passwordHash.equals(hashPassword(rawPassword))) {
            return AuthResult.error("Identifiants invalides. Vérifiez votre e-mail et votre mot de passe.");
        }

        // Block banned accounts
        if (user.isBanned) {
            return AuthResult.error("Ce compte a été suspendu (banni) par un administrateur.");
        }

        createSession(user);
        return AuthResult.ok(user);
    }

    public AuthResult signupCandidat(String rawFullName, String rawEmail, String rawPassword,
                                     String confirmPassword, boolean acceptedTerms) {
        if (rawFullName == null || rawFullName.trim().length() < 2) {
            return AuthResult.error("Veuillez renseigner votre nom complet.");
        }
        if (rawEmail == null || rawEmail.trim().isEmpty()) {
            return AuthResult.error("Veuillez saisir votre adresse e-mail.");
        }
        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return AuthResult.error("Veuillez saisir une adresse e-mail valide.");
        }
        if (rawPassword == null || rawPassword.length() < 8) {
            return AuthResult.error("Le mot de passe doit contenir au moins 8 caractères.");
        }
        if (!rawPassword.equals(confirmPassword)) {
            return AuthResult.error("Les mots de passe ne correspondent pas.");
        }
        if (!acceptedTerms) {
            return AuthResult.error("Veuillez accepter les conditions d'utilisation.");
        }
        if (findUserByEmail(email) != null) {
            return AuthResult.error("Un compte existe déjà avec cette adresse e-mail.");
        }

        String id = UUID.randomUUID().toString();
        String createdAt = nowIso();
        String passwordHash = hashPassword(rawPassword);

        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("full_name", rawFullName.trim());
        values.put("email", email);
        values.put("password_hash", passwordHash);
        values.put("role", Role.CANDIDAT.name());
        values.put("onboarding_completed", 0);
        values.put("is_premium", 0);
        values.put("is_banned", 0);
        values.put("created_at", createdAt);

        long rowId = getWritableDatabase().insert(TABLE_USERS, null, values);
        if (rowId == -1) {
            return AuthResult.error("Erreur lors de la création du compte.");
        }

        User createdUser = new User(id, rawFullName.trim(), email, passwordHash, Role.CANDIDAT, false, false, false, createdAt);
        createSession(createdUser);
        return AuthResult.ok(createdUser);
    }

    public AuthResult loginWithGoogleOAuth(String googleEmail, String displayName) {
        String email = googleEmail.toLowerCase(Locale.ROOT).trim();
        User existing = findUserByEmail(email);
        if (existing != null) {
            if (existing.isBanned) {
                return AuthResult.error("Ce compte Google a été suspendu par un administrateur.");
            }
            createSession(existing);
            return AuthResult.ok(existing);
        }

        String id = UUID.randomUUID().toString();
        String createdAt = nowIso();
        String hash = hashPassword(UUID.randomUUID().toString());

        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("full_name", displayName);
        values.put("email", email);
        values.put("password_hash", hash);
        values.put("role", Role.CANDIDAT.name());
        values.put("onboarding_completed", 0);
        values.put("is_premium", 0);
        values.put("is_banned", 0);
        values.put("created_at", createdAt);

        getWritableDatabase().insert(TABLE_USERS, null, values);
        User googleUser = new User(id, displayName, email, hash, Role.CANDIDAT, false, false, false, createdAt);
        createSession(googleUser);
        return AuthResult.ok(googleUser);
    }

    // =========================================================================
    // CANDIDAT SELF-SERVICE CRUD (READ / UPDATE OWN PROFILE / DELETE OWN ACCOUNT)
    // =========================================================================

    /**
     * Allows any authenticated user (CANDIDAT or ADMIN) to update their own name, email, and password.
     * Role and ban status cannot be modified here.
     */
    public AuthResult updateOwnProfile(String newFullName, String newEmail, String newPasswordOptional) {
        User current = getCurrentUser();
        if (current == null) {
            return AuthResult.error("Session expirée. Veuillez vous reconnecter.");
        }
        if (newFullName == null || newFullName.trim().length() < 2) {
            return AuthResult.error("Le nom complet doit contenir au moins 2 caractères.");
        }
        if (newEmail == null || !Patterns.EMAIL_ADDRESS.matcher(newEmail.trim()).matches()) {
            return AuthResult.error("Adresse e-mail invalide.");
        }
        String normalizedEmail = newEmail.toLowerCase(Locale.ROOT).trim();
        User emailOwner = findUserByEmail(normalizedEmail);
        if (emailOwner != null && !emailOwner.id.equals(current.id)) {
            return AuthResult.error("Cette adresse e-mail est déjà utilisée par un autre compte.");
        }

        ContentValues values = new ContentValues();
        values.put("full_name", newFullName.trim());
        values.put("email", normalizedEmail);

        if (newPasswordOptional != null && !newPasswordOptional.trim().isEmpty()) {
            if (newPasswordOptional.length() < 8) {
                return AuthResult.error("Le nouveau mot de passe doit contenir au moins 8 caractères.");
            }
            values.put("password_hash", hashPassword(newPasswordOptional));
        }

        int rows = getWritableDatabase().update(TABLE_USERS, values, "id = ?", new String[]{current.id});
        if (rows <= 0) {
            return AuthResult.error("Impossible de mettre à jour le profil.");
        }
        return AuthResult.ok(findUserById(current.id));
    }

    /**
     * Allows a CANDIDAT to permanently delete their own account from SQLite.
     * (Active ADMIN accounts cannot self-delete to avoid locking out administration.)
     */
    public AuthResult deleteOwnAccount() {
        User current = getCurrentUser();
        if (current == null) {
            return AuthResult.error("Aucun compte connecté.");
        }
        if (current.role == Role.ADMIN) {
            return AuthResult.error("Un compte Administrateur actif ne peut pas s'auto-supprimer.");
        }
        int deleted = getWritableDatabase().delete(TABLE_USERS, "id = ?", new String[]{current.id});
        if (deleted > 0) {
            getWritableDatabase().delete(TABLE_MOBILITY_PROFILES, "user_id = ?", new String[]{current.id});
            getWritableDatabase().delete(TABLE_VISA_CHECKLIST, "user_id = ?", new String[]{current.id});
            sessionPrefs.edit().clear().apply();
            return AuthResult.ok(current);
        }
        return AuthResult.error("Erreur lors de la suppression du compte.");
    }

    // =========================================================================
    // MOBILITY PROFILE & VISA CHECKLIST (POST /api/onboarding, GET/PATCH /api/profile)
    // =========================================================================

    public static String getCurrencyForCountry(String country) {
        if ("Canada".equalsIgnoreCase(country)) return "$CAD ";
        if ("Australia".equalsIgnoreCase(country)) return "$AUD ";
        return "€";
    }

    public static String[] getCitiesForCountry(String country) {
        if ("Germany".equalsIgnoreCase(country)) {
            return new String[]{"Berlin", "Munich", "Frankfurt", "Hamburg", "Cologne"};
        }
        if ("Canada".equalsIgnoreCase(country)) {
            return new String[]{"Montréal", "Toronto", "Vancouver", "Ottawa", "Québec"};
        }
        if ("Australia".equalsIgnoreCase(country)) {
            return new String[]{"Sydney", "Melbourne", "Brisbane", "Perth", "Adelaide"};
        }
        return new String[]{"Paris", "Lyon", "Marseille", "Toulouse", "Lille", "Bordeaux"};
    }

    public static String[] getAllNationalities() {
        return new String[]{
                "Tunisie",
                "Maroc",
                "Algérie",
                "Palestine",
                "Sénégal",
                "Côte d'Ivoire",
                "Cameroun",
                "Liban",
                "Égypte",
                "Jordanie",
                "Syrie",
                "Irak",
                "Arabie Saoudite",
                "Émirats arabes unis",
                "Qatar",
                "Koweït",
                "Oman",
                "Bahreïn",
                "Yémen",
                "Libye",
                "Mauritanie",
                "Soudan",
                "Mali",
                "Bénin",
                "Togo",
                "Burkina Faso",
                "Niger",
                "Guinée",
                "Gabon",
                "Congo",
                "RD Congo",
                "Madagascar",
                "Comores",
                "Djibouti",
                "France",
                "Belgique",
                "Suisse",
                "Canada",
                "Allemagne",
                "Espagne",
                "Italie",
                "Portugal",
                "Royaume-Uni",
                "Pays-Bas",
                "Suède",
                "Norvège",
                "Pologne",
                "Grèce",
                "Turquie",
                "États-Unis",
                "Brésil",
                "Argentine",
                "Colombie",
                "Mexique",
                "Chili",
                "Pérou",
                "Inde",
                "Pakistan",
                "Bangladesh",
                "Chine",
                "Japon",
                "Corée du Sud",
                "Vietnam",
                "Indonésie",
                "Malaisie",
                "Philippines",
                "Australie",
                "Nouvelle-Zélande",
                "Afrique du Sud",
                "Nigeria",
                "Ghana",
                "Kenya",
                "Éthiopie"
        };
    }

    /**
     * Equivalent to POST /api/onboarding (secured to authenticated CANDIDAT):
     * Saves 1-to-1 MobilityProfile, marks onboardingCompleted = true, and initializes country-specific Visa Checklist.
     */
    public AuthResult saveOnboardingProfile(String destinationCountry, String educationLevel,
                                            String targetCity, int monthlyBudget, String arrivalDate,
                                            String nationality, VisaStatus visaStatus) {
        User current = getCurrentUser();
        if (current == null || current.isBanned) {
            return AuthResult.error("Session expirée. Veuillez vous reconnecter.");
        }
        if (current.role != Role.CANDIDAT) {
            return AuthResult.error("L'onboarding est réservé aux comptes CANDIDAT.");
        }

        String safeCountry = (destinationCountry == null || destinationCountry.trim().isEmpty()) ? "France" : destinationCountry.trim();
        String safeEdu = (educationLevel == null || educationLevel.trim().isEmpty()) ? "Master's Degree" : educationLevel.trim();
        String safeCity = (targetCity == null || targetCity.trim().isEmpty()) ? getCitiesForCountry(safeCountry)[0] : targetCity.trim();
        String safeDate = (arrivalDate == null || arrivalDate.trim().isEmpty()) ? "September 1, 2026" : arrivalDate.trim();
        String safeNat = (nationality == null || nationality.trim().isEmpty()) ? "Maroc" : nationality.trim();
        VisaStatus safeStatus = (visaStatus == null) ? VisaStatus.NO_VISA : visaStatus;
        String currency = getCurrencyForCountry(safeCountry);

        int initialScore = (safeStatus == VisaStatus.GRANTED) ? 80 : (safeStatus == VisaStatus.APPLIED ? 40 : 20);

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues cv = new ContentValues();
            cv.put("user_id", current.id);
            cv.put("destination_country", safeCountry);
            cv.put("education_level", safeEdu);
            cv.put("target_city", safeCity);
            cv.put("monthly_budget", Math.max(500, monthlyBudget));
            cv.put("currency_symbol", currency);
            cv.put("arrival_date", safeDate);
            cv.put("nationality", safeNat);
            cv.put("visa_status", safeStatus.name());
            cv.put("visa_readiness_score", initialScore);
            cv.put("updated_at", nowIso());
            db.insertWithOnConflict(TABLE_MOBILITY_PROFILES, null, cv, SQLiteDatabase.CONFLICT_REPLACE);

            ContentValues userUpdate = new ContentValues();
            userUpdate.put("onboarding_completed", 1);
            db.update(TABLE_USERS, userUpdate, "id = ?", new String[]{current.id});

            initVisaChecklist(db, current.id, safeCountry, safeStatus);
            initVisaDocumentsForUser(db, current.id, safeCountry, false);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }

        return AuthResult.ok(findUserById(current.id));
    }

    /**
     * Equivalent to GET /api/profile: Returns the 1-to-1 MobilityProfile for the current user.
     */
    public MobilityProfile getCurrentMobilityProfile() {
        User current = getCurrentUser();
        if (current == null) return null;
        return getMobilityProfileByUserId(current.id);
    }

    public MobilityProfile getMobilityProfileByUserId(String userId) {
        try (Cursor c = getReadableDatabase().query(
                TABLE_MOBILITY_PROFILES, null, "user_id = ?", new String[]{userId}, null, null, null)) {
            if (c.moveToFirst()) {
                String statusStr = c.getString(c.getColumnIndexOrThrow("visa_status"));
                VisaStatus vs = VisaStatus.NO_VISA;
                try {
                    vs = VisaStatus.valueOf(statusStr);
                } catch (Exception ignored) {
                }
                return new MobilityProfile(
                        c.getString(c.getColumnIndexOrThrow("user_id")),
                        c.getString(c.getColumnIndexOrThrow("destination_country")),
                        c.getString(c.getColumnIndexOrThrow("education_level")),
                        c.getString(c.getColumnIndexOrThrow("target_city")),
                        c.getInt(c.getColumnIndexOrThrow("monthly_budget")),
                        c.getString(c.getColumnIndexOrThrow("currency_symbol")),
                        c.getString(c.getColumnIndexOrThrow("arrival_date")),
                        c.getString(c.getColumnIndexOrThrow("nationality")),
                        vs,
                        c.getInt(c.getColumnIndexOrThrow("visa_readiness_score")),
                        c.getString(c.getColumnIndexOrThrow("updated_at"))
                );
            }
        }
        return null;
    }

    /**
     * Equivalent to PATCH /api/profile: Updates MobilityProfile fields for the authenticated CANDIDAT.
     */
    public AuthResult updateCurrentMobilityProfile(String destinationCountry, String educationLevel,
                                                   String targetCity, int monthlyBudget,
                                                   String arrivalDate, String nationality,
                                                   VisaStatus visaStatus) {
        User current = getCurrentUser();
        if (current == null || current.isBanned) {
            return AuthResult.error("Session expirée.");
        }
        MobilityProfile existing = getMobilityProfileByUserId(current.id);
        boolean countryChanged = existing == null || !existing.destinationCountry.equalsIgnoreCase(destinationCountry);

        String safeCountry = (destinationCountry == null || destinationCountry.trim().isEmpty()) ? "France" : destinationCountry.trim();
        String safeEdu = (educationLevel == null || educationLevel.trim().isEmpty()) ? "Master's Degree" : educationLevel.trim();
        String safeCity = (targetCity == null || targetCity.trim().isEmpty()) ? getCitiesForCountry(safeCountry)[0] : targetCity.trim();
        String safeDate = (arrivalDate == null || arrivalDate.trim().isEmpty()) ? "September 1, 2026" : arrivalDate.trim();
        String safeNat = (nationality == null || nationality.trim().isEmpty()) ? "Maroc" : nationality.trim();
        VisaStatus safeStatus = (visaStatus == null) ? VisaStatus.NO_VISA : visaStatus;
        int score = existing != null ? existing.visaReadinessScore : 20;
        if (safeStatus == VisaStatus.GRANTED && score < 80) score = 80;

        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_id", current.id);
        cv.put("destination_country", safeCountry);
        cv.put("education_level", safeEdu);
        cv.put("target_city", safeCity);
        cv.put("monthly_budget", Math.max(500, monthlyBudget));
        cv.put("currency_symbol", getCurrencyForCountry(safeCountry));
        cv.put("arrival_date", safeDate);
        cv.put("nationality", safeNat);
        cv.put("visa_status", safeStatus.name());
        cv.put("visa_readiness_score", score);
        cv.put("updated_at", nowIso());
        db.insertWithOnConflict(TABLE_MOBILITY_PROFILES, null, cv, SQLiteDatabase.CONFLICT_REPLACE);

        if (countryChanged) {
            initVisaChecklist(db, current.id, safeCountry, safeStatus);
        }
        return AuthResult.ok(current);
    }

    private void initVisaChecklist(SQLiteDatabase db, String userId, String country, VisaStatus status) {
        db.delete(TABLE_VISA_CHECKLIST, "user_id = ?", new String[]{userId});
        String[][] items;
        if ("Germany".equalsIgnoreCase(country)) {
            items = new String[][]{
                    {"Pièce d'identité & Passeport", "Validé lors de l'inscription", "APPROVED"},
                    {"Admission universitaire (Zulassungsbescheid)", "À téléverser pour vérification", status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Compte bloqué (Sperrkonto)", "Justificatif financier requis", status == VisaStatus.GRANTED ? "APPROVED" : "ACTION_REQUIRED"},
                    {"Assurance santé (TK / Mawista)", "En attente de justificatif", status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Attestation d'hébergement (Anmeldung)", "Logement Visa-Ready requis", "PENDING"}
            };
        } else if ("Canada".equalsIgnoreCase(country)) {
            items = new String[][]{
                    {"Passeport & Données biométriques", "Validé lors de l'inscription", "APPROVED"},
                    {"Lettre d'acceptation (DLI / CAQ)", "À téléverser pour vérification", status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Preuve de ressources financières (CPG)", "Relevé bancaire requis", status == VisaStatus.GRANTED ? "APPROVED" : "ACTION_REQUIRED"},
                    {"Assurance maladie étudiante", "En attente de justificatif", status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Attestation d'hébergement", "Logement Visa-Ready requis", "PENDING"}
            };
        } else if ("Australia".equalsIgnoreCase(country)) {
            items = new String[][]{
                    {"Passeport & Identité", "Validé lors de l'inscription", "APPROVED"},
                    {"Confirmation of Enrolment (CoE)", "À téléverser pour vérification", status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Preuve de capacité financière", "Relevé bancaire requis", status == VisaStatus.GRANTED ? "APPROVED" : "ACTION_REQUIRED"},
                    {"Assurance santé obligatoire (OSHC)", "En attente de justificatif", status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Attestation d'hébergement", "Logement Visa-Ready requis", "PENDING"}
            };
        } else {
            items = new String[][]{
                    {"Pièce d'identité / Passeport", "Validé lors de l'inscription", "APPROVED"},
                    {"Inscription universitaire (Campus France)", status == VisaStatus.APPLIED || status == VisaStatus.GRANTED ? "Vérifié" : "À téléverser pour vérification", status == VisaStatus.APPLIED || status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Relevé bancaire (Justificatif AVI)", "Étape suivante recommandée", status == VisaStatus.GRANTED ? "APPROVED" : "ACTION_REQUIRED"},
                    {"Assurance santé internationale", "En attente de justificatif", status == VisaStatus.GRANTED ? "APPROVED" : "PENDING"},
                    {"Attestation d'hébergement", "Générez depuis un logement Visa-Ready", "PENDING"}
            };
        }

        for (int i = 0; i < items.length; i++) {
            ContentValues cv = new ContentValues();
            cv.put("id", UUID.randomUUID().toString());
            cv.put("user_id", userId);
            cv.put("title", items[i][0]);
            cv.put("subtitle", items[i][1]);
            cv.put("status", items[i][2]);
            cv.put("sort_order", i);
            db.insert(TABLE_VISA_CHECKLIST, null, cv);
        }
    }

    public List<VisaChecklistItem> getVisaChecklistForCurrentUser() {
        List<VisaChecklistItem> items = new ArrayList<>();
        User current = getCurrentUser();
        if (current == null) return items;
        try (Cursor c = getReadableDatabase().query(
                TABLE_VISA_CHECKLIST, null, "user_id = ?", new String[]{current.id},
                null, null, "sort_order ASC")) {
            while (c.moveToNext()) {
                items.add(new VisaChecklistItem(
                        c.getString(c.getColumnIndexOrThrow("id")),
                        c.getString(c.getColumnIndexOrThrow("user_id")),
                        c.getString(c.getColumnIndexOrThrow("title")),
                        c.getString(c.getColumnIndexOrThrow("subtitle")),
                        c.getString(c.getColumnIndexOrThrow("status")),
                        c.getInt(c.getColumnIndexOrThrow("sort_order"))
                ));
            }
        }
        return items;
    }

    public int toggleChecklistItem(String itemId) {
        User current = getCurrentUser();
        if (current == null) return 20;
        SQLiteDatabase db = getWritableDatabase();
        String currentStatus = "PENDING";
        try (Cursor c = db.query(TABLE_VISA_CHECKLIST, new String[]{"status"}, "id = ? AND user_id = ?",
                new String[]{itemId, current.id}, null, null, null)) {
            if (c.moveToFirst()) {
                currentStatus = c.getString(0);
            }
        }
        String nextStatus = "APPROVED".equals(currentStatus) ? "PENDING" : "APPROVED";
        ContentValues cv = new ContentValues();
        cv.put("status", nextStatus);
        cv.put("subtitle", "APPROVED".equals(nextStatus) ? "Document vérifié" : "En attente de justificatif");
        db.update(TABLE_VISA_CHECKLIST, cv, "id = ? AND user_id = ?", new String[]{itemId, current.id});

        // Recalculate visaReadinessScore in mobility_profiles
        List<VisaChecklistItem> all = getVisaChecklistForCurrentUser();
        int approved = 0;
        for (VisaChecklistItem it : all) {
            if ("APPROVED".equals(it.status)) approved++;
        }
        int newScore = all.isEmpty() ? 20 : Math.round((approved * 100f) / all.size());
        ContentValues prof = new ContentValues();
        prof.put("visa_readiness_score", newScore);
        prof.put("updated_at", nowIso());
        db.update(TABLE_MOBILITY_PROFILES, prof, "user_id = ?", new String[]{current.id});
        return newScore;
    }

    // =========================================================================
    // VISA DOCUMENTS ENGINE (GET /api/documents, POST /upload, POST /generate,
    //                        GET /api/admin/documents, PATCH /admin/documents/[id]/review)
    // =========================================================================

    private static String countryPrefix(String country) {
        if ("Germany".equalsIgnoreCase(country)) return "DE";
        if ("Canada".equalsIgnoreCase(country)) return "CA";
        if ("Australia".equalsIgnoreCase(country)) return "AU";
        return "FR";
    }

    private static String makeDocCode(String country, String suffix) {
        int num = 1000 + Math.abs(UUID.randomUUID().hashCode() % 9000);
        return countryPrefix(country) + "-" + num + "-" + suffix;
    }

    private void initVisaDocumentsForUser(SQLiteDatabase db, String userId, String country, boolean demoSeed) {
        db.delete(TABLE_VISA_DOCUMENTS, "user_id = ?", new String[]{userId});
        String now = nowDisplayDate();

        insertVisaDoc(db, userId, makeDocCode(country, "ID"), DocumentCategory.UPLOADED_PROOF,
                DocumentType.ID_VERIFICATION, "ID Verification",
                demoSeed ? "passport_alex_rivera.pdf" : "passport_verified.pdf",
                DocumentStatus.APPROVED, null, now);

        insertVisaDoc(db, userId, makeDocCode(country, "UN"), DocumentCategory.UPLOADED_PROOF,
                DocumentType.UNIVERSITY_ENROLLMENT, "University Enrollment",
                demoSeed ? "campus_france_attestation.pdf" : null,
                demoSeed ? DocumentStatus.APPROVED : DocumentStatus.MISSING, null, now);

        insertVisaDoc(db, userId, makeDocCode(country, "BK"), DocumentCategory.UPLOADED_PROOF,
                DocumentType.BANK_STATEMENT, "Bank Statement",
                demoSeed ? "releve_bancaire_avi_2026.pdf" : null,
                demoSeed ? DocumentStatus.PENDING_REVIEW : DocumentStatus.MISSING, null, now);

        insertVisaDoc(db, userId, makeDocCode(country, "HI"), DocumentCategory.UPLOADED_PROOF,
                DocumentType.HEALTH_INSURANCE, "Health Insurance",
                null, DocumentStatus.MISSING, null, now);

        insertVisaDoc(db, userId, countryPrefix(country) + "-7728-H", DocumentCategory.GENERATED_PDF,
                DocumentType.ATTESTATION_LOGEMENT, "Attestation de logement",
                "Attestation_Hebergement.pdf", DocumentStatus.READY, null, now);

        insertVisaDoc(db, userId, countryPrefix(country) + "-7729-M", DocumentCategory.GENERATED_PDF,
                DocumentType.LETTRE_MOTIVATION, "Lettre de motivation",
                "Lettre_de_Motivation_Visa.pdf", DocumentStatus.READY, null, now);

        recalculateVisaReadinessScore(db, userId);
    }

    private void insertVisaDoc(SQLiteDatabase db, String userId, String code,
                               DocumentCategory category, DocumentType type, String title,
                               String fileUrl, DocumentStatus status, String rejectionReason,
                               String updatedAt) {
        ContentValues cv = new ContentValues();
        cv.put("id", UUID.randomUUID().toString());
        cv.put("document_code", code);
        cv.put("user_id", userId);
        cv.put("category", category.name());
        cv.put("doc_type", type.name());
        cv.put("title", title);
        cv.put("file_url", fileUrl);
        cv.put("status", status.name());
        cv.put("rejection_reason", rejectionReason);
        cv.put("updated_at", updatedAt);
        db.insert(TABLE_VISA_DOCUMENTS, null, cv);
    }

    public int recalculateVisaReadinessScore(SQLiteDatabase db, String userId) {
        int score = 0;
        try (Cursor c = db.query(TABLE_VISA_DOCUMENTS, new String[]{"category", "status"},
                "user_id = ?", new String[]{userId}, null, null, null)) {
            while (c.moveToNext()) {
                String cat = c.getString(0);
                String st = c.getString(1);
                if (DocumentCategory.UPLOADED_PROOF.name().equals(cat)) {
                    if (DocumentStatus.APPROVED.name().equals(st)) {
                        score += 20;
                    } else if (DocumentStatus.PENDING_REVIEW.name().equals(st)) {
                        score += 5;
                    }
                } else if (DocumentCategory.GENERATED_PDF.name().equals(cat)) {
                    if (DocumentStatus.READY.name().equals(st)) {
                        score += 10;
                    }
                }
            }
        }
        if (score > 100) score = 100;
        ContentValues prof = new ContentValues();
        prof.put("visa_readiness_score", score);
        prof.put("updated_at", nowIso());
        db.update(TABLE_MOBILITY_PROFILES, prof, "user_id = ?", new String[]{userId});
        return score;
    }

    /**
     * Equivalent to GET /api/documents: returns all checklist + generated PDF documents for current candidate.
     */
    public List<VisaDocument> getCandidateDocuments() {
        List<VisaDocument> list = new ArrayList<>();
        User current = getCurrentUser();
        if (current == null) return list;

        SQLiteDatabase db = getWritableDatabase();
        try (Cursor c = db.query(TABLE_VISA_DOCUMENTS, null, "user_id = ?",
                new String[]{current.id}, null, null, null)) {
            while (c.moveToNext()) {
                list.add(mapVisaDocument(c));
            }
        }
        if (list.isEmpty()) {
            MobilityProfile mp = getMobilityProfileByUserId(current.id);
            String country = mp != null ? mp.destinationCountry : "France";
            initVisaDocumentsForUser(db, current.id, country, "candidat@vayasli.com".equalsIgnoreCase(current.email));
            try (Cursor c = db.query(TABLE_VISA_DOCUMENTS, null, "user_id = ?",
                    new String[]{current.id}, null, null, null)) {
                while (c.moveToNext()) {
                    list.add(mapVisaDocument(c));
                }
            }
        }
        return list;
    }

    /**
     * Equivalent to POST /api/documents/upload (CANDIDAT): uploads a proof file and sets PENDING_REVIEW.
     */
    public AuthResult uploadProofDocument(DocumentType type, String fileNameOrUri) {
        User current = getCurrentUser();
        if (current == null || current.isBanned) {
            return AuthResult.error("Session expirée.");
        }
        if (fileNameOrUri == null || fileNameOrUri.trim().isEmpty()) {
            return AuthResult.error("Veuillez sélectionner un fichier PDF, JPG ou PNG.");
        }
        getCandidateDocuments(); // ensure initialized
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("file_url", fileNameOrUri.trim());
        cv.put("status", DocumentStatus.PENDING_REVIEW.name());
        cv.put("rejection_reason", (String) null);
        cv.put("updated_at", nowDisplayDate());
        db.update(TABLE_VISA_DOCUMENTS, cv, "user_id = ? AND doc_type = ?",
                new String[]{current.id, type.name()});
        recalculateVisaReadinessScore(db, current.id);
        return AuthResult.ok(current);
    }

    /**
     * Equivalent to POST /api/documents/generate (CANDIDAT): generates/regenerates an official PDF document.
     */
    public VisaDocument generateOfficialDocument(DocumentType type) {
        User current = getCurrentUser();
        if (current == null) return null;
        getCandidateDocuments();
        MobilityProfile mp = getMobilityProfileByUserId(current.id);
        String country = mp != null ? mp.destinationCountry : "France";
        String suffix = (type == DocumentType.ATTESTATION_LOGEMENT) ? "H" : "M";
        String newCode = makeDocCode(country, suffix);
        String fileName = (type == DocumentType.ATTESTATION_LOGEMENT)
                ? "Attestation_Hebergement_" + newCode + ".pdf"
                : "Lettre_Motivation_" + newCode + ".pdf";

        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("document_code", newCode);
        cv.put("file_url", fileName);
        cv.put("status", DocumentStatus.READY.name());
        cv.put("updated_at", nowDisplayDate());
        db.update(TABLE_VISA_DOCUMENTS, cv, "user_id = ? AND doc_type = ?",
                new String[]{current.id, type.name()});
        recalculateVisaReadinessScore(db, current.id);

        try (Cursor c = db.query(TABLE_VISA_DOCUMENTS, null, "user_id = ? AND doc_type = ?",
                new String[]{current.id, type.name()}, null, null, null)) {
            if (c.moveToFirst()) {
                return mapVisaDocument(c);
            }
        }
        return null;
    }

    public VisaDocument getDocumentById(String docId) {
        if (docId == null) return null;
        try (Cursor c = getReadableDatabase().query(TABLE_VISA_DOCUMENTS, null, "id = ?",
                new String[]{docId}, null, null, null)) {
            if (c.moveToFirst()) {
                return mapVisaDocument(c);
            }
        }
        return null;
    }

    /**
     * Equivalent to GET /api/admin/documents (ADMIN only): lists candidate uploaded proof documents.
     */
    public List<AdminDocumentItem> adminQueryUploadedDocuments(String statusFilter) {
        List<AdminDocumentItem> results = new ArrayList<>();
        if (!isCallerAdmin()) {
            return results;
        }
        // Ensure seeded candidate has documents in case DB upgraded from v3
        User demoCand = findUserByEmail("candidat@vayasli.com");
        if (demoCand != null) {
            try (Cursor check = getReadableDatabase().query(TABLE_VISA_DOCUMENTS, new String[]{"id"},
                    "user_id = ?", new String[]{demoCand.id}, null, null, null)) {
                if (!check.moveToFirst()) {
                    initVisaDocumentsForUser(getWritableDatabase(), demoCand.id, "France", true);
                }
            }
        }

        StringBuilder sql = new StringBuilder(
                "SELECT d.*, u.full_name, u.email, "
                        + "COALESCE(m.destination_country, 'France') AS dest_country, "
                        + "COALESCE(m.target_city, 'Paris') AS dest_city "
                        + "FROM " + TABLE_VISA_DOCUMENTS + " d "
                        + "INNER JOIN " + TABLE_USERS + " u ON d.user_id = u.id "
                        + "LEFT JOIN " + TABLE_MOBILITY_PROFILES + " m ON d.user_id = m.user_id "
                        + "WHERE d.category = 'UPLOADED_PROOF' AND d.status != 'MISSING'");
        List<String> args = new ArrayList<>();
        if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append(" AND d.status = ?");
            args.add(statusFilter);
        }
        sql.append(" ORDER BY CASE d.status WHEN 'PENDING_REVIEW' THEN 0 WHEN 'REJECTED' THEN 1 ELSE 2 END, d.updated_at DESC");

        try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                VisaDocument doc = mapVisaDocument(c);
                String name = c.getString(c.getColumnIndexOrThrow("full_name"));
                String email = c.getString(c.getColumnIndexOrThrow("email"));
                String destCountry = c.getString(c.getColumnIndexOrThrow("dest_country"));
                String destCity = c.getString(c.getColumnIndexOrThrow("dest_city"));
                results.add(new AdminDocumentItem(doc, name, email, destCountry, destCity));
            }
        }
        return results;
    }

    /**
     * Equivalent to PATCH /api/admin/documents/[id]/review (ADMIN only):
     * Approves or rejects a document and automatically recalculates the candidate's visaReadinessScore.
     */
    public AuthResult adminReviewDocument(String docId, boolean approve, String rejectionReason) {
        if (!isCallerAdmin()) {
            return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        }
        VisaDocument doc = getDocumentById(docId);
        if (doc == null) {
            return AuthResult.error("Document introuvable.");
        }
        if (!approve && (rejectionReason == null || rejectionReason.trim().isEmpty())) {
            return AuthResult.error("Veuillez indiquer la raison du refus.");
        }

        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("status", approve ? DocumentStatus.APPROVED.name() : DocumentStatus.REJECTED.name());
        cv.put("rejection_reason", approve ? null : rejectionReason.trim());
        cv.put("updated_at", nowDisplayDate());
        db.update(TABLE_VISA_DOCUMENTS, cv, "id = ?", new String[]{docId});

        recalculateVisaReadinessScore(db, doc.userId);
        return AuthResult.ok(findUserById(doc.userId));
    }

    private VisaDocument mapVisaDocument(Cursor c) {
        return new VisaDocument(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("document_code")),
                c.getString(c.getColumnIndexOrThrow("user_id")),
                DocumentCategory.valueOf(c.getString(c.getColumnIndexOrThrow("category"))),
                DocumentType.valueOf(c.getString(c.getColumnIndexOrThrow("doc_type"))),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("file_url")),
                DocumentStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))),
                c.getString(c.getColumnIndexOrThrow("rejection_reason")),
                c.getString(c.getColumnIndexOrThrow("updated_at"))
        );
    }

    private static String nowDisplayDate() {
        return new SimpleDateFormat("MMM dd, yyyy", Locale.ENGLISH).format(new Date());
    }

    // =========================================================================
    // HOUSING VISA-READY MODULE (CATALOG, FAVORITES, VISA BOOKING, ADMIN CRUD)
    // =========================================================================

    private void seedDefaultHousingIfEmpty(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_HOUSING, null)) {
            if (c.moveToFirst() && c.getInt(0) > 0) {
                return;
            }
        }
        insertSeedHousing(db, "Bright Studio Near Bastille",
                "Studio lumineux de 24m² entièrement meublé et équipé, situé dans le dynamique 11ème arrondissement de Paris. Proche métro Bastille, idéal pour étudiants internationaux. Attestation d'hébergement officielle fournie sous 24h.",
                "France", "Paris", "11th Arrondissement, Paris", 850, "€", 24, "STUDIO", 1, 0,
                "Meublé,Charges incl.,Fibre Optique", "paris", true, true, 4.9, 31);

        insertSeedHousing(db, "Chambre lumineuse en coliving - Quartier Latin",
                "Magnifique chambre de 18m² entièrement rénovée dans un appartement de 120m². Situé au cœur du Quartier Latin, à deux pas du Panthéon et de la Sorbonne. L'appartement dispose d'un grand salon lumineux et cuisine équipée.",
                "France", "Paris", "Paris 5ème, Rue Soufflot", 790, "€", 18, "COLOCATION", 4, 2,
                "Meublé,Charges incl.,Fibre Optique,Lave-linge", "marais", true, true, 4.8, 24);

        insertSeedHousing(db, "Résidence Étudiante Confluence",
                "Studio moderne de 22m² avec balcon et vue sur la Saône. Accès direct tramway vers les campus de Lyon 2 et Lyon 3. Certificat Visa-Ready garanti par l'administration Vayasli.",
                "France", "Lyon", "Quartier Confluence, Lyon 2ème", 680, "€", 22, "STUDIO", 1, 0,
                "Meublé,Charges incl.,Fibre Optique", "lyon", true, true, 4.7, 19);

        insertSeedHousing(db, "Coliving Chartrons - Terrasse",
                "Grande chambre privée en coliving convivial de 4 étudiants internationaux au cœur des Chartrons à Bordeaux. Espaces coworking et fibre très haut débit inclus.",
                "France", "Bordeaux", "Cours des Chartrons, Bordeaux", 620, "€", 19, "COLOCATION", 4, 1,
                "Meublé,Charges incl.,Fibre Optique", "bordeaux", true, true, 4.8, 15);

        insertSeedHousing(db, "Modern Student Studio Mitte",
                "Bright furnished apartment in Berlin Mitte with Anmeldung certificate guaranteed within 24h for student visa registration.",
                "Germany", "Berlin", "Torstraße, Berlin Mitte", 920, "€", 26, "STUDIO", 1, 0,
                "Meublé,Charges incl.,Fibre Optique", "paris", true, true, 4.9, 22);

        insertSeedHousing(db, "Coliving Plateau Mont-Royal",
                "Chambre chaleureuse dans un coliving étudiant tout inclus à 5 min du métro Mont-Royal, proche McGill et UdeM. Preuve de logement visa incluse.",
                "Canada", "Montréal", "Avenue du Mont-Royal, Montréal", 1050, "$CAD ", 20, "COLOCATION", 4, 2,
                "Meublé,Charges incl.,Fibre Optique", "marais", true, true, 4.8, 17);
    }

    private void insertSeedHousing(SQLiteDatabase db, String title, String desc, String country, String city,
                                   String address, int rent, String currency, int sqm, String type,
                                   int totalSpots, int occupiedSpots, String amenities, String photoKey,
                                   boolean visaReady, boolean available, double rating, int reviewsCount) {
        ContentValues cv = new ContentValues();
        cv.put("id", UUID.randomUUID().toString());
        cv.put("title", title);
        cv.put("description", desc);
        cv.put("country", country);
        cv.put("city", city);
        cv.put("address", address);
        cv.put("monthly_rent", rent);
        cv.put("currency_symbol", currency);
        cv.put("surface_sqm", sqm);
        cv.put("housing_type", type);
        cv.put("total_spots", totalSpots);
        cv.put("occupied_spots", occupiedSpots);
        cv.put("amenities", amenities);
        cv.put("photo_key", photoKey);
        cv.put("is_visa_ready", visaReady ? 1 : 0);
        cv.put("is_available", available ? 1 : 0);
        cv.put("rating", rating);
        cv.put("reviews_count", reviewsCount);
        cv.put("created_at", nowIso());
        db.insert(TABLE_HOUSING, null, cv);
    }

    public List<HousingListing> queryHousingListings(boolean visaReadyOnly, int maxRent,
                                                     String cityFilter, String typeFilter) {
        List<HousingListing> list = new ArrayList<>();
        SQLiteDatabase db = getWritableDatabase();
        seedDefaultHousingIfEmpty(db);

        StringBuilder where = new StringBuilder("is_available = 1");
        List<String> args = new ArrayList<>();
        if (visaReadyOnly) {
            where.append(" AND is_visa_ready = 1");
        }
        if (maxRent > 0) {
            where.append(" AND monthly_rent <= ?");
            args.add(String.valueOf(maxRent));
        }
        if (cityFilter != null && !cityFilter.isEmpty() && !"ALL".equalsIgnoreCase(cityFilter)) {
            where.append(" AND LOWER(city) = ?");
            args.add(cityFilter.toLowerCase(Locale.ROOT).trim());
        }
        if (typeFilter != null && !typeFilter.isEmpty() && !"ALL".equalsIgnoreCase(typeFilter)) {
            where.append(" AND UPPER(housing_type) = ?");
            args.add(typeFilter.toUpperCase(Locale.ROOT).trim());
        }

        try (Cursor c = db.query(TABLE_HOUSING, null, where.toString(),
                args.toArray(new String[0]), null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                list.add(mapHousing(c));
            }
        }
        return list;
    }

    public List<HousingListing> adminGetAllHousing() {
        List<HousingListing> list = new ArrayList<>();
        if (!isCallerAdmin()) return list;
        SQLiteDatabase db = getWritableDatabase();
        seedDefaultHousingIfEmpty(db);
        try (Cursor c = db.query(TABLE_HOUSING, null, null, null, null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                list.add(mapHousing(c));
            }
        }
        return list;
    }

    public HousingListing getHousingById(String id) {
        if (id == null) return null;
        try (Cursor c = getReadableDatabase().query(TABLE_HOUSING, null, "id = ?",
                new String[]{id}, null, null, null)) {
            if (c.moveToFirst()) {
                return mapHousing(c);
            }
        }
        return null;
    }

    public boolean isHousingFavorited(String housingId) {
        User current = getCurrentUser();
        if (current == null || housingId == null) return false;
        try (Cursor c = getReadableDatabase().query(TABLE_HOUSING_FAVORITES, new String[]{"housing_id"},
                "user_id = ? AND housing_id = ?", new String[]{current.id, housingId}, null, null, null)) {
            return c.moveToFirst();
        }
    }

    public boolean toggleHousingFavorite(String housingId) {
        User current = getCurrentUser();
        if (current == null || housingId == null) return false;
        SQLiteDatabase db = getWritableDatabase();
        if (isHousingFavorited(housingId)) {
            db.delete(TABLE_HOUSING_FAVORITES, "user_id = ? AND housing_id = ?", new String[]{current.id, housingId});
            return false;
        } else {
            ContentValues cv = new ContentValues();
            cv.put("user_id", current.id);
            cv.put("housing_id", housingId);
            db.insertWithOnConflict(TABLE_HOUSING_FAVORITES, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
            return true;
        }
    }

    /**
     * Books a housing listing for Visa, creates a SQLite booking record, generates/updates the candidate's
     * official Attestation d'Hébergement PDF in visa_documents, and recalculates Visa Readiness score.
     */
    public VisaDocument bookHousingForVisa(String housingId) {
        User current = getCurrentUser();
        HousingListing listing = getHousingById(housingId);
        if (current == null || listing == null) return null;

        SQLiteDatabase db = getWritableDatabase();
        ContentValues bk = new ContentValues();
        bk.put("id", UUID.randomUUID().toString());
        bk.put("user_id", current.id);
        bk.put("housing_id", listing.id);
        bk.put("housing_title", listing.title);
        bk.put("housing_address", listing.address);
        bk.put("monthly_rent", listing.monthlyRent);
        bk.put("status", "CONFIRMED");
        bk.put("created_at", nowIso());
        db.insert(TABLE_HOUSING_BOOKINGS, null, bk);

        if ("COLOCATION".equalsIgnoreCase(listing.housingType) && listing.occupiedSpots < listing.totalSpots) {
            ContentValues upd = new ContentValues();
            upd.put("occupied_spots", listing.occupiedSpots + 1);
            db.update(TABLE_HOUSING, upd, "id = ?", new String[]{listing.id});
        }

        return generateOfficialDocument(DocumentType.ATTESTATION_LOGEMENT);
    }

    public AuthResult adminCreateHousing(String title, String description, String country, String city,
                                         String address, int monthlyRent, int surfaceSqm,
                                         String housingType, int totalSpots, int occupiedSpots,
                                         String amenities, String photoKey, boolean isVisaReady) {
        if (!isCallerAdmin()) return AuthResult.error("Accès réservé aux administrateurs.");
        if (title == null || title.trim().length() < 3) return AuthResult.error("Titre du logement requis.");
        if (city == null || city.trim().isEmpty()) return AuthResult.error("Ville requise.");
        if (monthlyRent <= 0) return AuthResult.error("Loyer mensuel invalide.");

        ContentValues cv = new ContentValues();
        cv.put("id", UUID.randomUUID().toString());
        cv.put("title", title.trim());
        cv.put("description", description != null && !description.trim().isEmpty() ? description.trim() : "Logement certifié Visa-Ready par Vayasli.");
        cv.put("country", country != null && !country.trim().isEmpty() ? country.trim() : "France");
        cv.put("city", city.trim());
        cv.put("address", address != null && !address.trim().isEmpty() ? address.trim() : city.trim());
        cv.put("monthly_rent", monthlyRent);
        cv.put("currency_symbol", getCurrencyForCountry(country));
        cv.put("surface_sqm", Math.max(10, surfaceSqm));
        cv.put("housing_type", "COLOCATION".equalsIgnoreCase(housingType) ? "COLOCATION" : "STUDIO");
        cv.put("total_spots", Math.max(1, totalSpots));
        cv.put("occupied_spots", Math.max(0, Math.min(occupiedSpots, Math.max(1, totalSpots))));
        cv.put("amenities", amenities != null && !amenities.trim().isEmpty() ? amenities.trim() : "Meublé,Charges incl.,Fibre Optique");
        cv.put("photo_key", photoKey != null ? photoKey : "paris");
        cv.put("is_visa_ready", isVisaReady ? 1 : 0);
        cv.put("is_available", 1);
        cv.put("rating", 4.8);
        cv.put("reviews_count", 1);
        cv.put("created_at", nowIso());
        getWritableDatabase().insert(TABLE_HOUSING, null, cv);
        return AuthResult.ok(getCurrentUser());
    }

    public AuthResult adminUpdateHousing(String id, String title, String description, String country, String city,
                                         String address, int monthlyRent, int surfaceSqm,
                                         String housingType, int totalSpots, int occupiedSpots,
                                         String amenities, boolean isVisaReady, boolean isAvailable) {
        if (!isCallerAdmin()) return AuthResult.error("Accès réservé aux administrateurs.");
        if (title == null || title.trim().length() < 3) return AuthResult.error("Titre du logement requis.");

        ContentValues cv = new ContentValues();
        cv.put("title", title.trim());
        cv.put("description", description != null ? description.trim() : "");
        cv.put("country", country != null ? country.trim() : "France");
        cv.put("city", city != null ? city.trim() : "Paris");
        cv.put("address", address != null ? address.trim() : "");
        cv.put("monthly_rent", Math.max(100, monthlyRent));
        cv.put("currency_symbol", getCurrencyForCountry(country));
        cv.put("surface_sqm", Math.max(10, surfaceSqm));
        cv.put("housing_type", "COLOCATION".equalsIgnoreCase(housingType) ? "COLOCATION" : "STUDIO");
        cv.put("total_spots", Math.max(1, totalSpots));
        cv.put("occupied_spots", Math.max(0, Math.min(occupiedSpots, Math.max(1, totalSpots))));
        cv.put("amenities", amenities != null ? amenities.trim() : "Meublé");
        cv.put("is_visa_ready", isVisaReady ? 1 : 0);
        cv.put("is_available", isAvailable ? 1 : 0);
        int rows = getWritableDatabase().update(TABLE_HOUSING, cv, "id = ?", new String[]{id});
        return rows > 0 ? AuthResult.ok(getCurrentUser()) : AuthResult.error("Logement introuvable.");
    }

    public AuthResult adminDeleteHousing(String id) {
        if (!isCallerAdmin()) return AuthResult.error("Accès réservé aux administrateurs.");
        int deleted = getWritableDatabase().delete(TABLE_HOUSING, "id = ?", new String[]{id});
        return deleted > 0 ? AuthResult.ok(getCurrentUser()) : AuthResult.error("Échec de la suppression.");
    }

    public static int resolveHousingDrawable(String photoKey) {
        if ("marais".equalsIgnoreCase(photoKey)) return R.drawable.img_apartment_marais;
        if ("lyon".equalsIgnoreCase(photoKey)) return R.drawable.img_apartment_lyon;
        if ("bordeaux".equalsIgnoreCase(photoKey)) return R.drawable.img_apartment_bordeaux;
        return R.drawable.img_apartment_paris;
    }

    private HousingListing mapHousing(Cursor c) {
        return new HousingListing(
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
                c.getInt(c.getColumnIndexOrThrow("is_visa_ready")) == 1,
                c.getInt(c.getColumnIndexOrThrow("is_available")) == 1,
                c.getDouble(c.getColumnIndexOrThrow("rating")),
                c.getInt(c.getColumnIndexOrThrow("reviews_count")),
                c.getString(c.getColumnIndexOrThrow("created_at"))
        );
    }

    public void completeOnboardingForCurrentUser() {
        User current = getCurrentUser();
        if (current == null) return;
        ContentValues values = new ContentValues();
        values.put("onboarding_completed", 1);
        getWritableDatabase().update(TABLE_USERS, values, "id = ?", new String[]{current.id});
    }

    public void upgradeCurrentUserToPremium() {
        User current = getCurrentUser();
        if (current == null) return;
        ContentValues values = new ContentValues();
        values.put("is_premium", 1);
        getWritableDatabase().update(TABLE_USERS, values, "id = ?", new String[]{current.id});
    }

    // =========================================================================
    // ADMIN-ONLY USER CRUD + BAN / UNBAN OPERATIONS (SQLITE)
    // =========================================================================

    private boolean isCallerAdmin() {
        User caller = getCurrentUser();
        return caller != null && !caller.isBanned && caller.role == Role.ADMIN;
    }

    /**
     * ADMIN CREATE: Creates a new user account with explicit role (CANDIDAT or ADMIN) in SQLite.
     */
    public AuthResult adminCreateUser(String fullName, String rawEmail, String rawPassword,
                                      Role role, boolean onboardingCompleted, boolean isPremium) {
        if (!isCallerAdmin()) {
            return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        }
        if (fullName == null || fullName.trim().length() < 2) {
            return AuthResult.error("Veuillez saisir un nom complet valide.");
        }
        if (rawEmail == null || !Patterns.EMAIL_ADDRESS.matcher(rawEmail.trim()).matches()) {
            return AuthResult.error("Veuillez saisir une adresse e-mail valide.");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            return AuthResult.error("Le mot de passe doit contenir au moins 6 caractères.");
        }
        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        if (findUserByEmail(email) != null) {
            return AuthResult.error("Un utilisateur avec cet e-mail existe déjà.");
        }

        String id = UUID.randomUUID().toString();
        String createdAt = nowIso();
        String hash = hashPassword(rawPassword);

        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("full_name", fullName.trim());
        values.put("email", email);
        values.put("password_hash", hash);
        values.put("role", role.name());
        values.put("onboarding_completed", (role == Role.ADMIN || onboardingCompleted) ? 1 : 0);
        values.put("is_premium", isPremium ? 1 : 0);
        values.put("is_banned", 0);
        values.put("created_at", createdAt);

        long rowId = getWritableDatabase().insert(TABLE_USERS, null, values);
        if (rowId == -1) {
            return AuthResult.error("Échec de l'insertion SQLite.");
        }
        return AuthResult.ok(findUserById(id));
    }

    /**
     * ADMIN READ / SEARCH / FILTER: Queries SQLite users by search text and filter ("ALL", "CANDIDAT", "ADMIN", "BANNED").
     */
    public List<User> adminQueryUsers(String searchQuery, String filterMode) {
        List<User> list = new ArrayList<>();
        if (!isCallerAdmin()) {
            return list;
        }

        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();

        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            where.append(" AND (LOWER(full_name) LIKE ? OR LOWER(email) LIKE ?)");
            String pattern = "%" + searchQuery.toLowerCase(Locale.ROOT).trim() + "%";
            args.add(pattern);
            args.add(pattern);
        }

        if ("CANDIDAT".equalsIgnoreCase(filterMode)) {
            where.append(" AND role = 'CANDIDAT'");
        } else if ("ADMIN".equalsIgnoreCase(filterMode)) {
            where.append(" AND role = 'ADMIN'");
        } else if ("BANNED".equalsIgnoreCase(filterMode)) {
            where.append(" AND is_banned = 1");
        }

        try (Cursor cursor = getReadableDatabase().query(
                TABLE_USERS,
                null,
                where.toString(),
                args.toArray(new String[0]),
                null,
                null,
                "created_at DESC")) {
            while (cursor.moveToNext()) {
                list.add(mapUser(cursor));
            }
        }
        return list;
    }

    /**
     * ADMIN UPDATE: Updates any user's name, email, password (if non-empty), role, onboarding, and premium flags.
     */
    public AuthResult adminUpdateUser(String targetUserId, String fullName, String rawEmail,
                                      String newPasswordOptional, Role newRole,
                                      boolean onboardingCompleted, boolean isPremium) {
        if (!isCallerAdmin()) {
            return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        }
        User caller = getCurrentUser();
        User target = findUserById(targetUserId);
        if (target == null) {
            return AuthResult.error("Utilisateur introuvable.");
        }
        if (caller != null && caller.id.equals(target.id) && newRole != Role.ADMIN) {
            return AuthResult.error("Vous ne pouvez pas retirer votre propre rôle ADMIN.");
        }
        if (fullName == null || fullName.trim().length() < 2) {
            return AuthResult.error("Le nom complet est trop court.");
        }
        if (rawEmail == null || !Patterns.EMAIL_ADDRESS.matcher(rawEmail.trim()).matches()) {
            return AuthResult.error("Adresse e-mail invalide.");
        }
        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        User owner = findUserByEmail(email);
        if (owner != null && !owner.id.equals(targetUserId)) {
            return AuthResult.error("Cet e-mail appartient déjà à un autre utilisateur.");
        }

        ContentValues values = new ContentValues();
        values.put("full_name", fullName.trim());
        values.put("email", email);
        values.put("role", newRole.name());
        values.put("onboarding_completed", onboardingCompleted ? 1 : 0);
        values.put("is_premium", isPremium ? 1 : 0);

        if (newPasswordOptional != null && !newPasswordOptional.trim().isEmpty()) {
            if (newPasswordOptional.length() < 6) {
                return AuthResult.error("Le nouveau mot de passe doit contenir au moins 6 caractères.");
            }
            values.put("password_hash", hashPassword(newPasswordOptional));
        }

        int updated = getWritableDatabase().update(TABLE_USERS, values, "id = ?", new String[]{targetUserId});
        if (updated <= 0) {
            return AuthResult.error("Aucune modification enregistrée.");
        }
        return AuthResult.ok(findUserById(targetUserId));
    }

    /**
     * ADMIN BAN / UNBAN: Suspends or reactivates a user account in SQLite.
     */
    public AuthResult adminSetUserBanned(String targetUserId, boolean banned) {
        if (!isCallerAdmin()) {
            return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        }
        User caller = getCurrentUser();
        User target = findUserById(targetUserId);
        if (target == null) {
            return AuthResult.error("Utilisateur introuvable.");
        }
        if (caller != null && caller.id.equals(target.id)) {
            return AuthResult.error("Vous ne pouvez pas bannir votre propre compte Administrateur.");
        }

        ContentValues values = new ContentValues();
        values.put("is_banned", banned ? 1 : 0);
        int updated = getWritableDatabase().update(TABLE_USERS, values, "id = ?", new String[]{targetUserId});
        if (updated <= 0) {
            return AuthResult.error("Impossible de modifier le statut du compte.");
        }
        return AuthResult.ok(findUserById(targetUserId));
    }

    /**
     * ADMIN DELETE: Permanently deletes a user account from SQLite.
     */
    public AuthResult adminDeleteUser(String targetUserId) {
        if (!isCallerAdmin()) {
            return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        }
        User caller = getCurrentUser();
        User target = findUserById(targetUserId);
        if (target == null) {
            return AuthResult.error("Utilisateur introuvable.");
        }
        if (caller != null && caller.id.equals(target.id)) {
            return AuthResult.error("Vous ne pouvez pas supprimer votre propre compte Administrateur actif.");
        }

        int deleted = getWritableDatabase().delete(TABLE_USERS, "id = ?", new String[]{targetUserId});
        if (deleted <= 0) {
            return AuthResult.error("Échec de la suppression SQLite.");
        }
        return AuthResult.ok(target);
    }

    public List<User> getAllUsers() {
        List<User> list = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_USERS, null, null, null, null, null, "created_at DESC")) {
            while (cursor.moveToNext()) {
                list.add(mapUser(cursor));
            }
        }
        return list;
    }

    // =========================================================================
    // SESSION & ROUTE GUARDS (RBAC)
    // =========================================================================

    public boolean isLoggedIn() {
        String token = sessionPrefs.getString(KEY_TOKEN, null);
        User user = getCurrentUser();
        if (token == null || user == null) {
            return false;
        }
        if (user.isBanned) {
            sessionPrefs.edit().clear().apply();
            return false;
        }
        return true;
    }

    public User getCurrentUser() {
        String userId = sessionPrefs.getString(KEY_USER_ID, null);
        if (userId == null) return null;
        return findUserById(userId);
    }

    public void logout(Activity activity) {
        sessionPrefs.edit().clear().apply();
        Intent intent = new Intent(activity, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }

    public void redirectAfterAuth(Activity activity) {
        User user = getCurrentUser();
        Intent target;
        if (user == null || user.isBanned) {
            sessionPrefs.edit().clear().apply();
            target = new Intent(activity, LoginActivity.class);
        } else if (user.role == Role.ADMIN) {
            target = new Intent(activity, AdminDashboardActivity.class);
        } else if (!user.onboardingCompleted) {
            target = new Intent(activity, OnboardingStep1Activity.class);
        } else {
            target = new Intent(activity, DashboardActivity.class);
        }
        target.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(target);
        activity.finish();
    }

    public User requireAuthenticated(Activity activity) {
        User user = getCurrentUser();
        if (user == null || user.isBanned) {
            if (user != null && user.isBanned) {
                sessionPrefs.edit().clear().apply();
                Toast.makeText(activity, "Votre compte a été suspendu par un administrateur.", Toast.LENGTH_LONG).show();
            }
            Intent intent = new Intent(activity, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(intent);
            activity.finish();
            return null;
        }
        return user;
    }

    public User requireAdmin(Activity activity) {
        User user = requireAuthenticated(activity);
        if (user == null) {
            return null;
        }
        if (user.role != Role.ADMIN) {
            Toast.makeText(activity, "Accès réservé aux administrateurs.", Toast.LENGTH_SHORT).show();
            Intent fallback = user.onboardingCompleted
                    ? new Intent(activity, DashboardActivity.class)
                    : new Intent(activity, OnboardingStep1Activity.class);
            fallback.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(fallback);
            activity.finish();
            return null;
        }
        return user;
    }

    private void createSession(User user) {
        sessionPrefs.edit()
                .putString(KEY_TOKEN, UUID.randomUUID().toString())
                .putString(KEY_USER_ID, user.id)
                .apply();
    }

    private User findUserByEmail(String email) {
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_USERS, null, "email = ?", new String[]{email}, null, null, null)) {
            if (cursor.moveToFirst()) {
                return mapUser(cursor);
            }
        }
        return null;
    }

    public User findUserById(String id) {
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_USERS, null, "id = ?", new String[]{id}, null, null, null)) {
            if (cursor.moveToFirst()) {
                return mapUser(cursor);
            }
        }
        return null;
    }

    private User mapUser(Cursor cursor) {
        String id = cursor.getString(cursor.getColumnIndexOrThrow("id"));
        String fullName = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
        String email = cursor.getString(cursor.getColumnIndexOrThrow("email"));
        String passwordHash = cursor.getString(cursor.getColumnIndexOrThrow("password_hash"));
        String roleStr = cursor.getString(cursor.getColumnIndexOrThrow("role"));
        boolean onboarding = cursor.getInt(cursor.getColumnIndexOrThrow("onboarding_completed")) == 1;
        boolean premium = cursor.getInt(cursor.getColumnIndexOrThrow("is_premium")) == 1;
        int banIdx = cursor.getColumnIndex("is_banned");
        boolean banned = banIdx != -1 && cursor.getInt(banIdx) == 1;
        String createdAt = cursor.getString(cursor.getColumnIndexOrThrow("created_at"));

        Role role = "ADMIN".equalsIgnoreCase(roleStr) ? Role.ADMIN : Role.CANDIDAT;
        return new User(id, fullName, email, passwordHash, role, onboarding, premium, banned, createdAt);
    }

    public static String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest((HASH_SALT + password).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(encoded.length * 2);
            for (byte b : encoded) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString((HASH_SALT + password).hashCode());
        }
    }

    private static String nowIso() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(new Date());
    }
}
