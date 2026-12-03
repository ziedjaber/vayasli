package com.example.vayasli.model;

/**
 * Modèle représentant un utilisateur de Vayasli (Candidat ou Administrateur).
 */
public class User {

    public enum Role {
        CANDIDAT,
        ADMIN
    }

    public final String id;
    public final String nomComplet;
    public final String email;
    public final String motDePasseHash;
    public final Role role;
    public final boolean onboardingTermine;
    public final boolean estPremium;
    public final boolean estBanni;
    public final String dateCreation;
    public final String cheminAvatar;

    public User(String id, String nomComplet, String email, String motDePasseHash,
                Role role, boolean onboardingTermine, boolean estPremium,
                boolean estBanni, String dateCreation) {
        this(id, nomComplet, email, motDePasseHash, role, onboardingTermine, estPremium, estBanni, dateCreation, null);
    }

    public User(String id, String nomComplet, String email, String motDePasseHash,
                Role role, boolean onboardingTermine, boolean estPremium,
                boolean estBanni, String dateCreation, String cheminAvatar) {
        this.id = id;
        this.nomComplet = nomComplet;
        this.email = email;
        this.motDePasseHash = motDePasseHash;
        this.role = role;
        this.onboardingTermine = onboardingTermine;
        this.estPremium = estPremium;
        this.estBanni = estBanni;
        this.dateCreation = dateCreation;
        this.cheminAvatar = cheminAvatar;
    }

    // Retourne vrai si l'utilisateur possède un abonnement Premium actif
    public boolean estPremium() {
        return estPremium;
    }
}
