package com.example.vayasli.repository;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Patterns;
import android.widget.Toast;

import com.example.vayasli.model.User;
import com.example.vayasli.view.admin.AdminDashboardActivity;
import com.example.vayasli.view.candidate.DashboardActivity;
import com.example.vayasli.view.candidate.OnboardingStep1Activity;
import com.example.vayasli.view.common.LoginActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

// Gère la connexion, l'inscription, la session locale et la sécurité par rôle (RBAC).
// Par simplicité, chaque action d'écriture renvoie null si tout va bien, ou le message d'erreur en français.
public class AuthManager {

    private static final String PREFS_SESSION = "vayasli_auth_session";
    private static final String CLE_JETON = "session_token";
    private static final String CLE_ID_UTILISATEUR = "user_id";

    private static AuthManager instance;

    private final DatabaseHelper dbHelper;
    private final SharedPreferences prefsSession;

    // Accès centralisé aux 4 autres repositories de l'application
    private final MobilityRepository mobiliteRepo;
    private final DocumentRepository documentRepo;
    private final HousingRepository logementRepo;
    private final JobRepository emploiRepo;

    public static synchronized AuthManager getInstance(Context context) {
        if (instance == null) {
            instance = new AuthManager(context.getApplicationContext());
        }
        return instance;
    }

    private AuthManager(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
        this.prefsSession = context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE);
        this.mobiliteRepo = new MobilityRepository(dbHelper, this);
        this.documentRepo = new DocumentRepository(dbHelper, this);
        this.logementRepo = new HousingRepository(dbHelper, this);
        this.emploiRepo = new JobRepository(dbHelper, this);
    }

    public MobilityRepository mobilite() { return mobiliteRepo; }
    public DocumentRepository documents() { return documentRepo; }
    public HousingRepository logements() { return logementRepo; }
    public JobRepository emplois() { return emploiRepo; }

    // Vérifie l'e-mail, le mot de passe haché et le statut banni avant d'ouvrir la session
    public String connecter(String emailBrut, String motDePasse) {
        if (emailBrut == null || emailBrut.trim().isEmpty()) {
            return "Veuillez saisir votre adresse e-mail.";
        }
        String email = emailBrut.toLowerCase(Locale.ROOT).trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return "Format d'adresse e-mail invalide.";
        }
        if (motDePasse == null || motDePasse.isEmpty()) {
            return "Veuillez saisir votre mot de passe.";
        }

        User utilisateur = trouverUtilisateurParEmail(email);
        if (utilisateur == null || !utilisateur.motDePasseHash.equals(DatabaseHelper.hacherMotDePasse(motDePasse))) {
            return "Identifiants invalides. Vérifiez votre e-mail et votre mot de passe.";
        }
        if (utilisateur.estBanni) {
            return "Ce compte a été suspendu (banni) par un administrateur.";
        }

        creerSession(utilisateur);
        return null;
    }

    // Crée un nouveau compte CANDIDAT dans SQLite après validation des champs
    public String inscrireCandidat(String nomBrut, String emailBrut, String motDePasse,
                                   String confirmation, boolean conditionsAcceptees) {
        if (nomBrut == null || nomBrut.trim().length() < 2) {
            return "Veuillez renseigner votre nom complet.";
        }
        if (emailBrut == null || !Patterns.EMAIL_ADDRESS.matcher(emailBrut.trim()).matches()) {
            return "Veuillez saisir une adresse e-mail valide.";
        }
        if (motDePasse == null || motDePasse.length() < 8) {
            return "Le mot de passe doit contenir au moins 8 caractères.";
        }
        if (!motDePasse.equals(confirmation)) {
            return "Les mots de passe ne correspondent pas.";
        }
        if (!conditionsAcceptees) {
            return "Veuillez accepter les conditions d'utilisation.";
        }

        // On normalise l'e-mail en minuscules pour éviter les doublons
        String email = emailBrut.toLowerCase(Locale.ROOT).trim();
        if (trouverUtilisateurParEmail(email) != null) {
            return "Un compte existe déjà avec cette adresse e-mail.";
        }

        String id = UUID.randomUUID().toString();
        String dateCreation = DatabaseHelper.maintenantIso();
        String motDePasseHash = DatabaseHelper.hacherMotDePasse(motDePasse);

        ContentValues valeurs = new ContentValues();
        valeurs.put("id", id);
        valeurs.put("full_name", nomBrut.trim());
        valeurs.put("email", email);
        valeurs.put("password_hash", motDePasseHash);
        valeurs.put("role", User.Role.CANDIDAT.name());
        valeurs.put("onboarding_completed", 0);
        valeurs.put("is_premium", 0);
        valeurs.put("is_banned", 0);
        valeurs.put("created_at", dateCreation);

        long resultat = dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_USERS, null, valeurs);
        if (resultat == -1) {
            return "Erreur lors de la création du compte.";
        }

        User cree = new User(id, nomBrut.trim(), email, motDePasseHash, User.Role.CANDIDAT, false, false, false, dateCreation);
        creerSession(cree);
        return null;
    }

    // Permet à l'utilisateur connecté de modifier son nom, son e-mail ou son mot de passe
    public String modifierMonProfil(String nouveauNom, String nouvelEmail, String nouveauMotDePasseOptionnel) {
        User actuel = getUtilisateurConnecte();
        if (actuel == null) return "Session expirée. Veuillez vous reconnecter.";
        if (nouveauNom == null || nouveauNom.trim().length() < 2) {
            return "Le nom complet doit contenir au moins 2 caractères.";
        }
        if (nouvelEmail == null || !Patterns.EMAIL_ADDRESS.matcher(nouvelEmail.trim()).matches()) {
            return "Adresse e-mail invalide.";
        }

        String emailNormalise = nouvelEmail.toLowerCase(Locale.ROOT).trim();
        User proprietaire = trouverUtilisateurParEmail(emailNormalise);
        if (proprietaire != null && !proprietaire.id.equals(actuel.id)) {
            return "Cette adresse e-mail est déjà utilisée.";
        }

        ContentValues valeurs = new ContentValues();
        valeurs.put("full_name", nouveauNom.trim());
        valeurs.put("email", emailNormalise);

        // Le mot de passe n'est mis à jour que si l'utilisateur en saisit un nouveau
        if (nouveauMotDePasseOptionnel != null && !nouveauMotDePasseOptionnel.trim().isEmpty()) {
            if (nouveauMotDePasseOptionnel.length() < 8) {
                return "Le nouveau mot de passe doit contenir au moins 8 caractères.";
            }
            valeurs.put("password_hash", DatabaseHelper.hacherMotDePasse(nouveauMotDePasseOptionnel));
        }

        int lignes = dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_USERS, valeurs, "id = ?", new String[]{actuel.id});
        return lignes > 0 ? null : "Impossible de mettre à jour le profil.";
    }

    // Supprime le compte candidat connecté ainsi que son profil mobilité et ses documents
    public String supprimerMonCompte() {
        User actuel = getUtilisateurConnecte();
        if (actuel == null) return "Aucun compte connecté.";
        if (actuel.role == User.Role.ADMIN) {
            return "Un compte Administrateur actif ne peut pas s'auto-supprimer.";
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        if (db.delete(DatabaseHelper.TABLE_USERS, "id = ?", new String[]{actuel.id}) > 0) {
            db.delete(DatabaseHelper.TABLE_MOBILITY_PROFILES, "user_id = ?", new String[]{actuel.id});
            db.delete(DatabaseHelper.TABLE_VISA_CHECKLIST, "user_id = ?", new String[]{actuel.id});
            db.delete(DatabaseHelper.TABLE_VISA_DOCUMENTS, "user_id = ?", new String[]{actuel.id});
            prefsSession.edit().clear().apply();
            return null;
        }
        return "Erreur lors de la suppression du compte.";
    }

    // Passe le compte connecté en Premium (is_premium = 1) après confirmation Stripe
    public void activerPremiumUtilisateurConnecte() {
        User actuel = getUtilisateurConnecte();
        if (actuel == null) return;
        ContentValues valeurs = new ContentValues();
        valeurs.put("is_premium", 1);
        dbHelper.getWritableDatabase().update(DatabaseHelper.TABLE_USERS, valeurs, "id = ?", new String[]{actuel.id});
    }

    // Vérifie si l'utilisateur actuel a bien le rôle ADMIN et n'est pas banni
    boolean estAdminConnecte() {
        User appelant = getUtilisateurConnecte();
        return appelant != null && !appelant.estBanni && appelant.role == User.Role.ADMIN;
    }

    // Création manuelle d'un compte utilisateur depuis l'espace Administrateur
    public String adminCreerUtilisateur(String nomComplet, String emailBrut, String motDePasse,
                                        User.Role role, boolean onboardingTermine, boolean estPremium) {
        if (!estAdminConnecte()) return "Action non autorisée : rôle ADMIN requis.";
        if (nomComplet == null || nomComplet.trim().length() < 2) return "Veuillez saisir un nom complet valide.";
        if (emailBrut == null || !Patterns.EMAIL_ADDRESS.matcher(emailBrut.trim()).matches()) return "Adresse e-mail invalide.";
        if (motDePasse == null || motDePasse.length() < 6) return "Le mot de passe doit contenir au moins 6 caractères.";

        String email = emailBrut.toLowerCase(Locale.ROOT).trim();
        if (trouverUtilisateurParEmail(email) != null) return "Un utilisateur avec cet e-mail existe déjà.";

        ContentValues valeurs = new ContentValues();
        valeurs.put("id", UUID.randomUUID().toString());
        valeurs.put("full_name", nomComplet.trim());
        valeurs.put("email", email);
        valeurs.put("password_hash", DatabaseHelper.hacherMotDePasse(motDePasse));
        valeurs.put("role", role.name());
        valeurs.put("onboarding_completed", (role == User.Role.ADMIN || onboardingTermine) ? 1 : 0);
        valeurs.put("is_premium", estPremium ? 1 : 0);
        valeurs.put("is_banned", 0);
        valeurs.put("created_at", DatabaseHelper.maintenantIso());
        dbHelper.getWritableDatabase().insert(DatabaseHelper.TABLE_USERS, null, valeurs);
        return null;
    }

    // Recherche et filtre les comptes utilisateurs (tous, candidats, admins ou bannis)
    public List<User> adminRechercherUtilisateurs(String recherche, String modeFiltre) {
        List<User> liste = new ArrayList<>();
        if (!estAdminConnecte()) return liste;

        StringBuilder clauseWhere = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();

        if (recherche != null && !recherche.trim().isEmpty()) {
            clauseWhere.append(" AND (LOWER(full_name) LIKE ? OR LOWER(email) LIKE ?)");
            String motif = "%" + recherche.toLowerCase(Locale.ROOT).trim() + "%";
            args.add(motif);
            args.add(motif);
        }
        if ("CANDIDAT".equalsIgnoreCase(modeFiltre)) {
            clauseWhere.append(" AND role = 'CANDIDAT'");
        } else if ("ADMIN".equalsIgnoreCase(modeFiltre)) {
            clauseWhere.append(" AND role = 'ADMIN'");
        } else if ("BANNED".equalsIgnoreCase(modeFiltre)) {
            clauseWhere.append(" AND is_banned = 1");
        }

        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_USERS, null,
                clauseWhere.toString(), args.toArray(new String[0]), null, null, "created_at DESC")) {
            while (c.moveToNext()) {
                liste.add(convertirUtilisateur(c));
            }
        }
        return liste;
    }

    // Modifie les informations, le rôle ou le statut d'un compte depuis le portail Admin
    public String adminModifierUtilisateur(String idCible, String nomComplet, String emailBrut,
                                           String nouveauMotDePasseOptionnel, User.Role nouveauRole,
                                           boolean onboardingTermine, boolean estPremium) {
        if (!estAdminConnecte()) return "Action non autorisée : rôle ADMIN requis.";
        User appelant = getUtilisateurConnecte();
        User cible = trouverUtilisateurParId(idCible);
        if (cible == null) return "Utilisateur introuvable.";
        if (appelant != null && appelant.id.equals(cible.id) && nouveauRole != User.Role.ADMIN) {
            return "Vous ne pouvez pas retirer votre propre rôle ADMIN.";
        }
        if (nomComplet == null || nomComplet.trim().length() < 2) return "Le nom complet est trop court.";
        if (emailBrut == null || !Patterns.EMAIL_ADDRESS.matcher(emailBrut.trim()).matches()) return "Adresse e-mail invalide.";

        String email = emailBrut.toLowerCase(Locale.ROOT).trim();
        User proprietaire = trouverUtilisateurParEmail(email);
        if (proprietaire != null && !proprietaire.id.equals(idCible)) {
            return "Cet e-mail appartient déjà à un autre utilisateur.";
        }

        ContentValues valeurs = new ContentValues();
        valeurs.put("full_name", nomComplet.trim());
        valeurs.put("email", email);
        valeurs.put("role", nouveauRole.name());
        valeurs.put("onboarding_completed", onboardingTermine ? 1 : 0);
        valeurs.put("is_premium", estPremium ? 1 : 0);
        if (nouveauMotDePasseOptionnel != null && !nouveauMotDePasseOptionnel.trim().isEmpty()) {
            if (nouveauMotDePasseOptionnel.length() < 6) {
                return "Le nouveau mot de passe doit contenir au moins 6 caractères.";
            }
            valeurs.put("password_hash", DatabaseHelper.hacherMotDePasse(nouveauMotDePasseOptionnel));
        }

        int lignes = dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_USERS, valeurs, "id = ?", new String[]{idCible});
        return lignes > 0 ? null : "Aucune modification enregistrée.";
    }

    // Bannit ou réactive un utilisateur (un admin ne peut pas se bannir lui-même)
    public String adminChangerBannissement(String idCible, boolean banni) {
        if (!estAdminConnecte()) return "Action non autorisée : rôle ADMIN requis.";
        User appelant = getUtilisateurConnecte();
        if (appelant != null && appelant.id.equals(idCible)) {
            return "Vous ne pouvez pas bannir votre propre compte.";
        }

        ContentValues valeurs = new ContentValues();
        valeurs.put("is_banned", banni ? 1 : 0);
        int lignes = dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_USERS, valeurs, "id = ?", new String[]{idCible});
        return lignes > 0 ? null : "Impossible de modifier le statut.";
    }

    // Supprime définitivement un compte de SQLite
    public String adminSupprimerUtilisateur(String idCible) {
        if (!estAdminConnecte()) return "Action non autorisée : rôle ADMIN requis.";
        User appelant = getUtilisateurConnecte();
        User cible = trouverUtilisateurParId(idCible);
        if (cible == null) return "Utilisateur introuvable.";
        if (appelant != null && appelant.id.equals(cible.id)) {
            return "Vous ne pouvez pas supprimer votre propre compte Administrateur.";
        }

        int supprime = dbHelper.getWritableDatabase().delete(
                DatabaseHelper.TABLE_USERS, "id = ?", new String[]{idCible});
        return supprime > 0 ? null : "Échec de la suppression SQLite.";
    }

    // Calcule les compteurs globaux affichés dans le tableau de bord Admin
    public int[] getStatistiquesAdmin() {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return new int[]{
                DatabaseHelper.compterLignes(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_USERS + " WHERE role = 'CANDIDAT'"),
                documentRepo.adminListerDocuments("PENDING_REVIEW").size(),
                DatabaseHelper.compterLignes(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_HOUSING + " WHERE is_available = 1"),
                DatabaseHelper.compterLignes(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_JOB_OFFERS),
                DatabaseHelper.compterLignes(db, "SELECT COUNT(*) FROM " + DatabaseHelper.TABLE_JOB_APPLICATIONS)
        };
    }

    // Indique si une session valide (non bannie) existe dans SharedPreferences
    public boolean estConnecte() {
        String jeton = prefsSession.getString(CLE_JETON, null);
        User utilisateur = getUtilisateurConnecte();
        if (jeton == null || utilisateur == null) return false;
        if (utilisateur.estBanni) {
            prefsSession.edit().clear().apply();
            return false;
        }
        return true;
    }

    // Relit l'ID enregistré dans SharedPreferences puis charge l'utilisateur à jour depuis SQLite
    public User getUtilisateurConnecte() {
        String idUtilisateur = prefsSession.getString(CLE_ID_UTILISATEUR, null);
        return idUtilisateur != null ? trouverUtilisateurParId(idUtilisateur) : null;
    }

    // Efface la session locale et renvoie vers l'écran de connexion
    public void deconnecter(Activity activity) {
        prefsSession.edit().clear().apply();
        Intent intent = new Intent(activity, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }

    // Redirige automatiquement après connexion selon le rôle et l'avancement de l'onboarding
    public void redirigerApresConnexion(Activity activity) {
        User utilisateur = getUtilisateurConnecte();
        Intent cible;
        if (utilisateur == null || utilisateur.estBanni) {
            prefsSession.edit().clear().apply();
            cible = new Intent(activity, LoginActivity.class);
        } else if (utilisateur.role == User.Role.ADMIN) {
            cible = new Intent(activity, AdminDashboardActivity.class);
        } else if (!utilisateur.onboardingTermine) {
            cible = new Intent(activity, OnboardingStep1Activity.class);
        } else {
            cible = new Intent(activity, DashboardActivity.class);
        }
        cible.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(cible);
        activity.finish();
    }

    // Garde d'accès générale : redirige vers LoginActivity si personne n'est connecté
    public User exigerConnexion(Activity activity) {
        User utilisateur = getUtilisateurConnecte();
        if (utilisateur == null || utilisateur.estBanni) {
            if (utilisateur != null && utilisateur.estBanni) {
                prefsSession.edit().clear().apply();
                Toast.makeText(activity, "Votre compte a été suspendu par un administrateur.", Toast.LENGTH_LONG).show();
            }
            Intent intent = new Intent(activity, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(intent);
            activity.finish();
            return null;
        }
        return utilisateur;
    }

    // Garde d'accès RBAC pour les écrans Candidat (renvoie un Admin vers son propre tableau de bord)
    public User exigerCandidat(Activity activity) {
        User utilisateur = exigerConnexion(activity);
        if (utilisateur == null) return null;
        if (utilisateur.role == User.Role.ADMIN) {
            Intent intentAdmin = new Intent(activity, AdminDashboardActivity.class);
            intentAdmin.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(intentAdmin);
            activity.finish();
            return null;
        }
        return utilisateur;
    }

    // Garde d'accès RBAC pour les écrans Admin (bloque tout compte Candidat)
    public User exigerAdmin(Activity activity) {
        User utilisateur = exigerConnexion(activity);
        if (utilisateur == null) return null;
        if (utilisateur.role != User.Role.ADMIN) {
            Toast.makeText(activity, "Accès réservé aux administrateurs.", Toast.LENGTH_SHORT).show();
            Intent repli = utilisateur.onboardingTermine
                    ? new Intent(activity, DashboardActivity.class)
                    : new Intent(activity, OnboardingStep1Activity.class);
            repli.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(repli);
            activity.finish();
            return null;
        }
        return utilisateur;
    }

    // Enregistre l'ID utilisateur et un jeton unique dans SharedPreferences
    private void creerSession(User utilisateur) {
        prefsSession.edit()
                .putString(CLE_JETON, UUID.randomUUID().toString())
                .putString(CLE_ID_UTILISATEUR, utilisateur.id)
                .apply();
    }

    User trouverUtilisateurParEmail(String email) {
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_USERS, null, "email = ?",
                new String[]{email}, null, null, null)) {
            if (c.moveToFirst()) return convertirUtilisateur(c);
        }
        return null;
    }

    public User trouverUtilisateurParId(String id) {
        try (Cursor c = dbHelper.getReadableDatabase().query(DatabaseHelper.TABLE_USERS, null, "id = ?",
                new String[]{id}, null, null, null)) {
            if (c.moveToFirst()) return convertirUtilisateur(c);
        }
        return null;
    }

    // Sauvegarde le chemin local de la photo de profil choisie par l'utilisateur
    public boolean mettreAJourAvatar(String cheminAvatar) {
        User actuel = getUtilisateurConnecte();
        if (actuel == null) return false;
        ContentValues cv = new ContentValues();
        cv.put("avatar_path", cheminAvatar);
        return dbHelper.getWritableDatabase().update(
                DatabaseHelper.TABLE_USERS, cv, "id = ?", new String[]{actuel.id}) > 0;
    }

    // Convertit une ligne SQLite (Cursor) en objet User Java
    private User convertirUtilisateur(Cursor c) {
        int idxBanni = c.getColumnIndex("is_banned");
        int idxAvatar = c.getColumnIndex("avatar_path");
        User.Role role = "ADMIN".equalsIgnoreCase(c.getString(c.getColumnIndexOrThrow("role")))
                ? User.Role.ADMIN
                : User.Role.CANDIDAT;

        return new User(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("full_name")),
                c.getString(c.getColumnIndexOrThrow("email")),
                c.getString(c.getColumnIndexOrThrow("password_hash")),
                role,
                c.getInt(c.getColumnIndexOrThrow("onboarding_completed")) == 1,
                c.getInt(c.getColumnIndexOrThrow("is_premium")) == 1,
                idxBanni != -1 && c.getInt(idxBanni) == 1,
                c.getString(c.getColumnIndexOrThrow("created_at")),
                idxAvatar != -1 ? c.getString(idxAvatar) : null
        );
    }
}
