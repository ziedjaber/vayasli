package com.example.vayasli.model;

/**
 * Élément de vérification documentaire (document + infos du candidat) pour l'Administrateur.
 */
public class AdminDocumentItem {
    public final VisaDocument document;
    public final String nomCandidat;
    public final String emailCandidat;
    public final String paysDestination;
    public final String villeCible;

    public AdminDocumentItem(VisaDocument document, String nomCandidat, String emailCandidat,
                             String paysDestination, String villeCible) {
        this.document = document;
        this.nomCandidat = nomCandidat;
        this.emailCandidat = emailCandidat;
        this.paysDestination = paysDestination;
        this.villeCible = villeCible;
    }
}
