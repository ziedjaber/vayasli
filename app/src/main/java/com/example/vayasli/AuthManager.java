package com.example.vayasli;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Patterns;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Focused Authentication, Session & User RBAC Manager.
 * All data models live in their own files (User, AuthResult, MobilityProfile, VisaDocument,
 * HousingListing, HousingReservation, JobOffer, etc.) and domain operations live in their own
 * repositories (MobilityRepository, DocumentRepository, HousingRepository, JobRepository).
 */
public class AuthManager {

    private static final String PREFS_SESSION = "vayasli_auth_session";
    private static final String KEY_TOKEN = "session_token";
    private static final String KEY_USER_ID = "user_id";

    private static AuthManager instance;

    private final DatabaseHelper dbHelper;
    private final SharedPreferences sessionPrefs;
    private final MobilityRepository mobilityRepo;
    private final DocumentRepository documentRepo;
    private final HousingRepository housingRepo;
    private final JobRepository jobRepo;
    private final ChatRepository chatRepo;

    public static synchronized AuthManager getInstance(Context context) {
        if (instance == null) {
            instance = new AuthManager(context.getApplicationContext());
        }
        return instance;
    }

    private AuthManager(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
        this.sessionPrefs = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE);
        this.mobilityRepo = new MobilityRepository(dbHelper, this);
        this.documentRepo = new DocumentRepository(dbHelper, this);
        this.housingRepo = new HousingRepository(dbHelper, this, documentRepo);
        this.jobRepo = new JobRepository(dbHelper, this);
        this.chatRepo = new ChatRepository(dbHelper, this);
    }

    public MobilityRepository mobility() { return mobilityRepo; }
    public DocumentRepository documents() { return documentRepo; }
    public HousingRepository housing() { return housingRepo; }
    public JobRepository jobs() { return jobRepo; }
    public ChatRepository chat() { return chatRepo; }

    // =========================================================================
    // AUTHENTICATION (LOGIN, SIGNUP, GOOGLE OAUTH)
    // =========================================================================

    public AuthResult login(String rawEmail, String rawPassword) {
        if (rawEmail == null || rawEmail.trim().isEmpty()) return AuthResult.error("Veuillez saisir votre adresse e-mail.");
        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) return AuthResult.error("Format d'adresse e-mail invalide.");
        if (rawPassword == null || rawPassword.isEmpty()) return AuthResult.error("Veuillez saisir votre mot de passe.");

        User user = findUserByEmail(email);
        if (user == null || !user.passwordHash.equals(DatabaseHelper.hashPassword(rawPassword))) {
            return AuthResult.error("Identifiants invalides. Vérifiez votre e-mail et votre mot de passe.");
        }
        if (user.isBanned) return AuthResult.error("Ce compte a été suspendu (banni) par un administrateur.");

        createSession(user);
        return AuthResult.ok(user);
    }

    public AuthResult signupCandidat(String rawFullName, String rawEmail, String rawPassword,
                                     String confirmPassword, boolean acceptedTerms) {
        if (rawFullName == null || rawFullName.trim().length() < 2) return AuthResult.error("Veuillez renseigner votre nom complet.");
        if (rawEmail == null || !Patterns.EMAIL_ADDRESS.matcher(rawEmail.trim()).matches()) return AuthResult.error("Veuillez saisir une adresse e-mail valide.");
        if (rawPassword == null || rawPassword.length() < 8) return AuthResult.error("Le mot de passe doit contenir au moins 8 caractères.");
        if (!rawPassword.equals(confirmPassword)) return AuthResult.error("Les mots de passe ne correspondent pas.");
        if (!acceptedTerms) return AuthResult.error("Veuillez accepter les conditions d'utilisation.");

        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        if (findUserByEmail(email) != null) return AuthResult.error("Un compte existe déjà avec cette adresse e-mail.");

        String id = UUID.randomUUID().toString();
        String createdAt = DatabaseHelper.nowIso();
        String passwordHash = DatabaseHelper.hashPassword(rawPassword);

        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("full_name", rawFullName.trim());
        values.put("email", email);
        values.put("password_hash", passwordHash);
        values.put("role", User.Role.CANDIDAT.name());
        values.put("onboarding_completed", 0);
        values.put("is_premium", 0);
        values.put("is_banned", 0);
        values.put("created_at", createdAt);

        if (dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_USERS, null, values) == -1) {
            return AuthResult.error("Erreur lors de la création du compte.");
        }
        User created = new User(id, rawFullName.trim(), email, passwordHash, User.Role.CANDIDAT, false, false, false, createdAt);
        createSession(created);
        return AuthResult.ok(created);
    }

    public AuthResult loginWithGoogleOAuth(String googleEmail, String displayName) {
        String email = googleEmail.toLowerCase(Locale.ROOT).trim();
        User existing = findUserByEmail(email);
        if (existing != null) {
            if (existing.isBanned) return AuthResult.error("Ce compte Google a été suspendu par un administrateur.");
            createSession(existing);
            return AuthResult.ok(existing);
        }
        String id = UUID.randomUUID().toString();
        String createdAt = DatabaseHelper.nowIso();
        String hash = DatabaseHelper.hashPassword(UUID.randomUUID().toString());
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("full_name", displayName);
        values.put("email", email);
        values.put("password_hash", hash);
        values.put("role", User.Role.CANDIDAT.name());
        values.put("onboarding_completed", 0);
        values.put("is_premium", 0);
        values.put("is_banned", 0);
        values.put("created_at", createdAt);
        dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_USERS, null, values);

        User googleUser = new User(id, displayName, email, hash, User.Role.CANDIDAT, false, false, false, createdAt);
        createSession(googleUser);
        return AuthResult.ok(googleUser);
    }

    // =========================================================================
    // USER SELF-SERVICE CRUD & ADMIN USER MANAGEMENT + BAN
    // =========================================================================

    public AuthResult updateOwnProfile(String newFullName, String newEmail, String newPasswordOptional) {
        User current = getCurrentUser();
        if (current == null) return AuthResult.error("Session expirée. Veuillez vous reconnecter.");
        if (newFullName == null || newFullName.trim().length() < 2) return AuthResult.error("Le nom complet doit contenir au moins 2 caractères.");
        if (newEmail == null || !Patterns.EMAIL_ADDRESS.matcher(newEmail.trim()).matches()) return AuthResult.error("Adresse e-mail invalide.");

        String normalizedEmail = newEmail.toLowerCase(Locale.ROOT).trim();
        User emailOwner = findUserByEmail(normalizedEmail);
        if (emailOwner != null && !emailOwner.id.equals(current.id)) return AuthResult.error("Cette adresse e-mail est déjà utilisée.");

        ContentValues values = new ContentValues();
        values.put("full_name", newFullName.trim());
        values.put("email", normalizedEmail);
        if (newPasswordOptional != null && !newPasswordOptional.trim().isEmpty()) {
            if (newPasswordOptional.length() < 8) return AuthResult.error("Le nouveau mot de passe doit contenir au moins 8 caractères.");
            values.put("password_hash", DatabaseHelper.hashPassword(newPasswordOptional));
        }

        int rows = dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, values, "id = ?", new String[]{current.id});
        return rows > 0 ? AuthResult.ok(findUserById(current.id)) : AuthResult.error("Impossible de mettre à jour le profil.");
    }

    public AuthResult deleteOwnAccount() {
        User current = getCurrentUser();
        if (current == null) return AuthResult.error("Aucun compte connecté.");
        if (current.role == User.Role.ADMIN) return AuthResult.error("Un compte Administrateur actif ne peut pas s'auto-supprimer.");

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        if (db.delete(DatabaseHelper.TABLE_USERS, "id = ?", new String[]{current.id}) > 0) {
            db.delete(DatabaseHelper.TABLE_MOBILITY_PROFILES, "user_id = ?", new String[]{current.id});
            db.delete(DatabaseHelper.TABLE_VISA_CHECKLIST, "user_id = ?", new String[]{current.id});
            db.delete(DatabaseHelper.TABLE_VISA_DOCUMENTS, "user_id = ?", new String[]{current.id});
            sessionPrefs.edit().clear().apply();
            return AuthResult.ok(current);
        }
        return AuthResult.error("Erreur lors de la suppression du compte.");
    }

    public void upgradeCurrentUserToPremium() {
        User current = getCurrentUser();
        if (current == null) return;
        ContentValues values = new ContentValues();
        values.put("is_premium", 1);
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, values, "id = ?", new String[]{current.id});
    }

    boolean isCallerAdmin() {
        User caller = getCurrentUser();
        return caller != null && !caller.isBanned && caller.role == User.Role.ADMIN;
    }

    public AuthResult adminCreateUser(String fullName, String rawEmail, String rawPassword,
                                      User.Role role, boolean onboardingCompleted, boolean isPremium) {
        if (!isCallerAdmin()) return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        if (fullName == null || fullName.trim().length() < 2) return AuthResult.error("Veuillez saisir un nom complet valide.");
        if (rawEmail == null || !Patterns.EMAIL_ADDRESS.matcher(rawEmail.trim()).matches()) return AuthResult.error("Adresse e-mail invalide.");
        if (rawPassword == null || rawPassword.length() < 6) return AuthResult.error("Le mot de passe doit contenir au moins 6 caractères.");

        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        if (findUserByEmail(email) != null) return AuthResult.error("Un utilisateur avec cet e-mail existe déjà.");

        String id = UUID.randomUUID().toString();
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("full_name", fullName.trim());
        values.put("email", email);
        values.put("password_hash", DatabaseHelper.hashPassword(rawPassword));
        values.put("role", role.name());
        values.put("onboarding_completed", (role == User.Role.ADMIN || onboardingCompleted) ? 1 : 0);
        values.put("is_premium", isPremium ? 1 : 0);
        values.put("is_banned", 0);
        values.put("created_at", DatabaseHelper.nowIso());
        dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_USERS, null, values);
        return AuthResult.ok(findUserById(id));
    }

    public List<User> adminQueryUsers(String searchQuery, String filterMode) {
        List<User> list = new ArrayList<>();
        if (!isCallerAdmin()) return list;

        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            where.append(" AND (LOWER(full_name) LIKE ? OR LOWER(email) LIKE ?)");
            String pat = "%" + searchQuery.toLowerCase(Locale.ROOT).trim() + "%";
            args.add(pat);
            args.add(pat);
        }
        if ("CANDIDAT".equalsIgnoreCase(filterMode)) where.append(" AND role = 'CANDIDAT'");
        else if ("ADMIN".equalsIgnoreCase(filterMode)) where.append(" AND role = 'ADMIN'");
        else if ("BANNED".equalsIgnoreCase(filterMode)) where.append(" AND is_banned = 1");

        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_USERS, null,
                where.toString(), args.toArray(new String[0]), null, null, "created_at DESC")) {
            while (c.moveToNext()) list.add(mapUser(c));
        }
        return list;
    }

    public AuthResult adminUpdateUser(String targetUserId, String fullName, String rawEmail,
                                      String newPasswordOptional, User.Role newRole,
                                      boolean onboardingCompleted, boolean isPremium) {
        if (!isCallerAdmin()) return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        User caller = getCurrentUser();
        User target = findUserById(targetUserId);
        if (target == null) return AuthResult.error("Utilisateur introuvable.");
        if (caller != null && caller.id.equals(target.id) && newRole != User.Role.ADMIN) return AuthResult.error("Vous ne pouvez pas retirer votre propre rôle ADMIN.");
        if (fullName == null || fullName.trim().length() < 2) return AuthResult.error("Le nom complet est trop court.");
        if (rawEmail == null || !Patterns.EMAIL_ADDRESS.matcher(rawEmail.trim()).matches()) return AuthResult.error("Adresse e-mail invalide.");

        String email = rawEmail.toLowerCase(Locale.ROOT).trim();
        User owner = findUserByEmail(email);
        if (owner != null && !owner.id.equals(targetUserId)) return AuthResult.error("Cet e-mail appartient déjà à un autre utilisateur.");

        ContentValues values = new ContentValues();
        values.put("full_name", fullName.trim());
        values.put("email", email);
        values.put("role", newRole.name());
        values.put("onboarding_completed", onboardingCompleted ? 1 : 0);
        values.put("is_premium", isPremium ? 1 : 0);
        if (newPasswordOptional != null && !newPasswordOptional.trim().isEmpty()) {
            if (newPasswordOptional.length() < 6) return AuthResult.error("Le nouveau mot de passe doit contenir au moins 6 caractères.");
            values.put("password_hash", DatabaseHelper.hashPassword(newPasswordOptional));
        }

        int updated = dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, values, "id = ?", new String[]{targetUserId});
        return updated > 0 ? AuthResult.ok(findUserById(targetUserId)) : AuthResult.error("Aucune modification enregistrée.");
    }

    public AuthResult adminSetUserBanned(String targetUserId, boolean banned) {
        if (!isCallerAdmin()) return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        User caller = getCurrentUser();
        if (caller != null && caller.id.equals(targetUserId)) return AuthResult.error("Vous ne pouvez pas bannir votre propre compte.");

        ContentValues values = new ContentValues();
        values.put("is_banned", banned ? 1 : 0);
        int updated = dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, values, "id = ?", new String[]{targetUserId});
        return updated > 0 ? AuthResult.ok(findUserById(targetUserId)) : AuthResult.error("Impossible de modifier le statut.");
    }

    public AuthResult adminDeleteUser(String targetUserId) {
        if (!isCallerAdmin()) return AuthResult.error("Action non autorisée : rôle ADMIN requis.");
        User caller = getCurrentUser();
        User target = findUserById(targetUserId);
        if (target == null) return AuthResult.error("Utilisateur introuvable.");
        if (caller != null && caller.id.equals(target.id)) return AuthResult.error("Vous ne pouvez pas supprimer votre propre compte Administrateur.");

        int deleted = dbHelper.getWritableDatabase().delete(DatabaseHelper.TABLE_USERS, "id = ?", new String[]{targetUserId});
        return deleted > 0 ? AuthResult.ok(target) : AuthResult.error("Échec de la suppression SQLite.");
    }

    public List<User> getAllUsers() {
        List<User> list = new ArrayList<>();
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_USERS, null, null, null, null, null, "created_at DESC")) {
            while (c.moveToNext()) list.add(mapUser(c));
        }
        return list;
    }

    public int[] getAdminOverviewStats() {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        HousingRepository.seedDefaultHousingIfEmpty(db);
        JobRepository.seedDefaultJobsIfEmpty(db);
        return new int[]{
                DatabaseHelper.countRows(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_USERS + " WHERE role = 'CANDIDAT'"),
                documentRepo.adminQueryUploadedDocuments("PENDING_REVIEW").size(),
                DatabaseHelper.countRows(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_HOUSING + " WHERE is_available = 1"),
                DatabaseHelper.countRows(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_JOB_OFFERS),
                DatabaseHelper.countRows(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_JOB_APPLICATIONS)
        };
    }

    // =========================================================================
    // SESSION & RBAC ROUTE GUARDS
    // =========================================================================

    public boolean isLoggedIn() {
        String token = sessionPrefs.getString(KEY_TOKEN, null);
        User user = getCurrentUser();
        if (token == null || user == null) return false;
        if (user.isBanned) { sessionPrefs.edit().clear().apply(); return false; }
        return true;
    }

    public User getCurrentUser() {
        String userId = sessionPrefs.getString(KEY_USER_ID, null);
        return userId != null ? findUserById(userId) : null;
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
        } else if (user.role == User.Role.ADMIN) {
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

    public User requireCandidate(Activity activity) {
        User user = requireAuthenticated(activity);
        if (user == null) return null;
        if (user.role == User.Role.ADMIN) {
            Intent adminIntent = new Intent(activity, AdminDashboardActivity.class);
            adminIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(adminIntent);
            activity.finish();
            return null;
        }
        return user;
    }

    public User requireAdmin(Activity activity) {
        User user = requireAuthenticated(activity);
        if (user == null) return null;
        if (user.role != User.Role.ADMIN) {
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
        sessionPrefs.edit().putString(KEY_TOKEN, UUID.randomUUID().toString()).putString(KEY_USER_ID, user.id).apply();
    }

    User findUserByEmail(String email) {
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_USERS, null, "email = ?", new String[]{email}, null, null, null)) {
            if (c.moveToFirst()) return mapUser(c);
        }
        return null;
    }

    public User findUserById(String id) {
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_USERS, null, "id = ?", new String[]{id}, null, null, null)) {
            if (c.moveToFirst()) return mapUser(c);
        }
        return null;
    }

    public boolean updateOwnAvatar(String avatarPath) {
        User current = getCurrentUser();
        if (current == null) return false;
        ContentValues cv = new ContentValues();
        cv.put("avatar_path", avatarPath);
        return dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, cv, "id = ?", new String[]{current.id}) > 0;
    }

    private User mapUser(Cursor c) {
        int banIdx = c.getColumnIndex("is_banned");
        int avIdx = c.getColumnIndex("avatar_path");
        User.Role role = "ADMIN".equalsIgnoreCase(c.getString(c.getColumnIndexOrThrow("role"))) ? User.Role.ADMIN : User.Role.CANDIDAT;
        return new User(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("full_name")),
                c.getString(c.getColumnIndexOrThrow("email")),
                c.getString(c.getColumnIndexOrThrow("password_hash")),
                role,
                c.getInt(c.getColumnIndexOrThrow("onboarding_completed")) == 1,
                c.getInt(c.getColumnIndexOrThrow("is_premium")) == 1,
                banIdx != -1 && c.getInt(banIdx) == 1,
                c.getString(c.getColumnIndexOrThrow("created_at")),
                avIdx != -1 ? c.getString(avIdx) : null
        );
    }
}
