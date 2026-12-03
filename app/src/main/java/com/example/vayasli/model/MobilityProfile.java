package com.example.vayasli.model;

/**
 * Profil de mobilité internationale lié 1-à-1 à un candidat.
 */
public class MobilityProfile {

    public enum StatutVisa {
        NO_VISA,
        APPLIED,
        GRANTED;

        // Libellé lisible en français pour l'interface
        public String libelleFrancais() {
            if (this == APPLIED) return "En cours";
            if (this == GRANTED) return "Accordé";
            return "Sans visa";
        }
    }

    public final String idUtilisateur;
    public final String paysDestination;
    public final String niveauEtudes;
    public final String villeCible;
    public final int budgetMensuel;
    public final String symboleDevise;
    public final String dateArrivee;
    public final String nationalite;
    public final StatutVisa statutVisa;
    public final int scoreVisa;
    public final String dateMiseAJour;

    public MobilityProfile(String idUtilisateur, String paysDestination, String niveauEtudes,
                           String villeCible, int budgetMensuel, String symboleDevise,
                           String dateArrivee, String nationalite, StatutVisa statutVisa,
                           int scoreVisa, String dateMiseAJour) {
        this.idUtilisateur = idUtilisateur;
        this.paysDestination = paysDestination;
        this.niveauEtudes = niveauEtudes;
        this.villeCible = villeCible;
        this.budgetMensuel = budgetMensuel;
        this.symboleDevise = symboleDevise;
        this.dateArrivee = dateArrivee;
        this.nationalite = nationalite;
        this.statutVisa = statutVisa;
        this.scoreVisa = scoreVisa;
        this.dateMiseAJour = dateMiseAJour;
    }
}
