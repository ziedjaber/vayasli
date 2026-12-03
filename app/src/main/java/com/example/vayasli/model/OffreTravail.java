package com.example.vayasli.model;

/**
 * Modèle d'une offre d'emploi étudiant compatible avec les quotas horaires du visa.
 */
public class OffreTravail {
    public final String id;
    public final String titre;
    public final String nomEntreprise;
    public final String urlLogoEntreprise;
    public final String categorie;
    public final String typeContrat;
    public final String pays;
    public final String lieu;
    public final double tauxHoraire;
    public final String symboleDevise;
    public final String heuresSemaine;
    public final String description;
    public final String noteLegaleVisa;
    public final boolean estCompatibleVisa;
    public final int nombreCandidatures;
    public final String dateCreation;
    public final double latitude;
    public final double longitude;

    public OffreTravail(String id, String titre, String nomEntreprise, String urlLogoEntreprise, String categorie,
                        String typeContrat, String pays, String lieu, double tauxHoraire,
                        String symboleDevise, String heuresSemaine, String description, String noteLegaleVisa,
                        boolean estCompatibleVisa, int nombreCandidatures, String dateCreation,
                        double latitude, double longitude) {
        this.id = id;
        this.titre = titre;
        this.nomEntreprise = nomEntreprise;
        this.urlLogoEntreprise = urlLogoEntreprise;
        this.categorie = categorie;
        this.typeContrat = typeContrat;
        this.pays = pays;
        this.lieu = lieu;
        this.tauxHoraire = tauxHoraire;
        this.symboleDevise = symboleDevise;
        this.heuresSemaine = heuresSemaine;
        this.description = description;
        this.noteLegaleVisa = noteLegaleVisa;
        this.estCompatibleVisa = estCompatibleVisa;
        this.nombreCandidatures = nombreCandidatures;
        this.dateCreation = dateCreation;
        this.latitude = latitude;
        this.longitude = longitude;
    }
}
