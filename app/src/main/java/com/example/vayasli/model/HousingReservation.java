package com.example.vayasli.model;

/**
 * Demande de réservation de logement enrichie par jointure SQL pour le suivi Administrateur.
 */
public class HousingReservation {
    public final String id;
    public final String idUtilisateur;
    public final String nomCandidat;
    public final String emailCandidat;
    public final String idLogement;
    public final String titreLogement;
    public final String adresseLogement;
    public final String ville;
    public final int loyerMensuel;
    public final String symboleDevise;
    public final String statut;
    public final boolean attestationGeneree;
    public final String dateCreation;

    public HousingReservation(String id, String idUtilisateur, String nomCandidat, String emailCandidat,
                              String idLogement, String titreLogement, String adresseLogement, String ville,
                              int loyerMensuel, String symboleDevise, String statut,
                              boolean attestationGeneree, String dateCreation) {
        this.id = id;
        this.idUtilisateur = idUtilisateur;
        this.nomCandidat = nomCandidat;
        this.emailCandidat = emailCandidat;
        this.idLogement = idLogement;
        this.titreLogement = titreLogement;
        this.adresseLogement = adresseLogement;
        this.ville = ville;
        this.loyerMensuel = loyerMensuel;
        this.symboleDevise = symboleDevise;
        this.statut = statut;
        this.attestationGeneree = attestationGeneree;
        this.dateCreation = dateCreation;
    }
}
