package com.example.vayasli.model;

/**
 * Élément de la liste de suivi des démarches visa d'un candidat.
 */
public class VisaChecklistItem {
    public final String id;
    public final String idUtilisateur;
    public final String titre;
    public final String sousTitre;
    public final String statut;
    public final int ordre;

    public VisaChecklistItem(String id, String idUtilisateur, String titre, String sousTitre, String statut, int ordre) {
        this.id = id;
        this.idUtilisateur = idUtilisateur;
        this.titre = titre;
        this.sousTitre = sousTitre;
        this.statut = statut;
        this.ordre = ordre;
    }
}
