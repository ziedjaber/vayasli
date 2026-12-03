package com.example.vayasli.model;

/**
 * Représente une pièce justificative ou un document PDF officiel du dossier visa.
 */
public class VisaDocument {

    public enum Category {
        UPLOADED_PROOF,
        GENERATED_PDF
    }

    public enum Type {
        ID_VERIFICATION,
        UNIVERSITY_ENROLLMENT,
        BANK_STATEMENT,
        HEALTH_INSURANCE,
        ATTESTATION_LOGEMENT,
        LETTRE_MOTIVATION
    }

    public enum Status {
        MISSING,
        PENDING_REVIEW,
        APPROVED,
        REJECTED,
        READY
    }

    public final String id;
    public final String codeDocument;
    public final String idUtilisateur;
    public final Category categorie;
    public final Type type;
    public final String titre;
    public final String urlFichier;
    public final Status statut;
    public final String motifRejet;
    public final String dateMiseAJour;

    public VisaDocument(String id, String codeDocument, String idUtilisateur, Category categorie,
                        Type type, String titre, String urlFichier, Status statut,
                        String motifRejet, String dateMiseAJour) {
        this.id = id;
        this.codeDocument = codeDocument;
        this.idUtilisateur = idUtilisateur;
        this.categorie = categorie;
        this.type = type;
        this.titre = titre;
        this.urlFichier = urlFichier;
        this.statut = statut;
        this.motifRejet = motifRejet;
        this.dateMiseAJour = dateMiseAJour;
    }
}
