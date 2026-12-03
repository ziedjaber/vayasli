package com.example.vayasli.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Modèle d'un logement étudiant certifié pour le visa.
 */
public class Logement {
    public final String id;
    public final String titre;
    public final String description;
    public final String pays;
    public final String ville;
    public final String adresse;
    public final int loyerMensuel;
    public final String symboleDevise;
    public final int surfaceM2;
    public final String typeLogement;
    public final int placesTotales;
    public final int placesOccupees;
    public final String equipements;
    public final String clePhoto;
    public final String urlImage;
    public final boolean estMeuble;
    public final boolean estEligibleVisa;
    public final boolean estDisponible;
    public final String nomHebergeur;
    public final String infoNaissanceHebergeur;
    public final double note;
    public final int nombreAvis;
    public final String dateCreation;
    public final double latitude;
    public final double longitude;
    public final String galerieImages;

    public Logement(String id, String titre, String description, String pays, String ville,
                    String adresse, int loyerMensuel, String symboleDevise, int surfaceM2,
                    String typeLogement, int placesTotales, int placesOccupees, String equipements,
                    String clePhoto, String urlImage, boolean estMeuble, boolean estEligibleVisa,
                    boolean estDisponible, String nomHebergeur, String infoNaissanceHebergeur,
                    double note, int nombreAvis, String dateCreation, double latitude, double longitude,
                    String galerieImages) {
        this.id = id;
        this.titre = titre;
        this.description = description;
        this.pays = pays;
        this.ville = ville;
        this.adresse = adresse;
        this.loyerMensuel = loyerMensuel;
        this.symboleDevise = symboleDevise;
        this.surfaceM2 = surfaceM2;
        this.typeLogement = typeLogement;
        this.placesTotales = placesTotales;
        this.placesOccupees = placesOccupees;
        this.equipements = equipements;
        this.clePhoto = clePhoto;
        this.urlImage = urlImage;
        this.estMeuble = estMeuble;
        this.estEligibleVisa = estEligibleVisa;
        this.estDisponible = estDisponible;
        this.nomHebergeur = nomHebergeur;
        this.infoNaissanceHebergeur = infoNaissanceHebergeur;
        this.note = note;
        this.nombreAvis = nombreAvis;
        this.dateCreation = dateCreation;
        this.latitude = latitude;
        this.longitude = longitude;
        this.galerieImages = galerieImages;
    }

    // Découpe la chaîne de photos (séparée par "|") pour afficher la galerie complète
    public List<String> getListeGalerie() {
        List<String> photos = new ArrayList<>();
        if (galerieImages != null && !galerieImages.trim().isEmpty()) {
            for (String morceau : galerieImages.split("\\|")) {
                if (morceau != null && !morceau.trim().isEmpty()) {
                    photos.add(morceau.trim());
                }
            }
        }
        if (photos.isEmpty()) {
            if (urlImage != null && !urlImage.trim().isEmpty()) {
                photos.add(urlImage.trim());
            }
            photos.add("res:photo_housing_kitchen");
            photos.add("res:photo_housing_desk");
            photos.add("res:photo_housing_latin");
        }
        return photos;
    }
}
