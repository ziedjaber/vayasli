package com.example.vayasli.model;

/**
 * Candidature à une offre d'emploi enrichie avec le dossier visa du candidat (vue Administrateur).
 */
public class AdminJobApplicationItem {
    public final String idCandidature;
    public final String idOffre;
    public final String titreOffre;
    public final String idCandidat;
    public final String nomCandidat;
    public final String emailCandidat;
    public final String nationalite;
    public final String niveauEtudes;
    public final int scoreVisa;
    public final String statutVisa;
    public final String statutCandidature;
    public final String dateCandidature;

    public AdminJobApplicationItem(String idCandidature, String idOffre, String titreOffre, String idCandidat,
                                   String nomCandidat, String emailCandidat, String nationalite,
                                   String niveauEtudes, int scoreVisa, String statutVisa,
                                   String statutCandidature, String dateCandidature) {
        this.idCandidature = idCandidature;
        this.idOffre = idOffre;
        this.titreOffre = titreOffre;
        this.idCandidat = idCandidat;
        this.nomCandidat = nomCandidat;
        this.emailCandidat = emailCandidat;
        this.nationalite = nationalite;
        this.niveauEtudes = niveauEtudes;
        this.scoreVisa = scoreVisa;
        this.statutVisa = statutVisa;
        this.statutCandidature = statutCandidature;
        this.dateCandidature = dateCandidature;
    }
}
