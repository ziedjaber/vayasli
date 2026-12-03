# Guide Soutenance 5 Minutes — Application Android Vayasli

Tu es assis à côté de ton professeur pour **5 minutes** (ou 7–10 minutes si l'enseignante prend plus de questions). Ce guide résume l'architecture allégée et entièrement francisée du projet, le déroulé minute par minute de ta démonstration et les réponses aux questions techniques et logiques.

---

## Résumé en 5 Points pour la Soutenance

1. **Proposition de valeur claire** : **Vayasli** est une application Android 100% **Java + XML + SQLite** (code, méthodes et attributs en français) qui centralise le parcours d'un étudiant international : **dossier visa**, **logement certifié Visa-Ready** et **job étudiant 20h/sem**.
2. **Architecture MVR par rôle** : Code structuré en `model/` (9 entités pures, sans classe intermédiaire inutile), `repository/` (accès SQLite léger retournant directement `String` : `null` = succès, texte = erreur), `util/` (Stripe, Google Maps, dialogues, barres de navigation) et `view/` séparé par rôle (`common/`, `candidate/`, `admin/`).
3. **Règles métier strictes** :
   - Impossible de postuler à un job tant que le dossier visa n'est pas validé à **100%** (`JobRepository.postuler()`).
   - Impossible de télécharger l'attestation d'hébergement PDF tant que l'Administrateur n'a pas approuvé la réservation (`HousingRepository.adminTraiterReservation()`).
4. **Base SQLite propre (v11 — 8 tables) et contrôle RBAC** : Aucun compte candidat fictif statique ; seul l'Admin (`admin@vayasli.com` / `Admin123!`) est pré-créé, les mots de passe sont hachés en **SHA-256 + sel** (`DatabaseHelper.hacherMotDePasse()`), et chaque écran Admin vérifie `AuthManager.exigerAdmin()`.
5. **Expérience complète & soignée** : Bouton direct **Google Maps** (`MapsHelper.ouvrirDansGoogleMaps()`), génération PDF native (`PdfDocument`) + aperçu/téléchargement Admin (`PdfRenderer`), paiement **Stripe Mode Test** et dialogues unifiés `MaterialCardView` (`VayasliDialogHelper.afficherConfirmation()`).

---

## 1. Plan de Présentation en 5 Minutes

### 0:00 – 0:45 — Accueil & Inscription (Candidat réel)
- Montre l'écran d'accueil Vayasli → clique sur **Créer mon compte gratuit**.
- Crée un vrai compte Candidat en direct (avec la **case à cocher d'acceptation des conditions** et l'indicateur de force du mot de passe), puis parcours rapidement les **4 étapes d'onboarding** (Pays, Études/Ville, Budget/Arrivée, Nationalité/Statut Visa).

### 0:45 – 2:30 — Parcours Candidat
1. **Accueil (Tableau de bord)** :
   - Montre la jauge de **Préparation Visa** (20% après onboarding) et téléverse un vrai justificatif depuis le téléphone (qui passe en statut `PENDING_REVIEW`).
2. **Logements** :
   - Ouvre **Logements**, montre le bouton **Voir l'emplacement sur Google Maps** (`MapsHelper.ouvrirDansGoogleMaps`), puis ouvre un logement pour montrer la galerie multi-photos et la **demande de logement** (statut `PENDING`).
3. **Jobs & Profil / Premium** :
   - Montre le verrou **`Dossier 100% requis`** sur les offres d'emploi.
   - Montre la photo de profil circulaire et **Stripe Mode Test** dans **Premium** (le bouton Stripe disparaît automatiquement une fois `User.estPremium()` vrai).

### 2:30 – 4:15 — Espace Administrateur (`admin@vayasli.com` / `Admin123!`)
1. **Vue globale** : statistiques compactes + gestion CRUD des utilisateurs (créer, modifier rôle/statut, bannir, supprimer).
2. **Documents** : ouvre un document soumis par le candidat, affiche l'aperçu réel (`Bitmap` ou page 1 `PdfRenderer`) ou télécharge-le dans `Téléchargements/Vayasli`, puis **Approuve-le**.
3. **Logements & Réservations** : approuve la demande de logement du candidat pour débloquer instantanément son **Attestation PDF officielle**.
4. **Jobs** : montre l'ajout d'offre et le suivi des candidatures.

### 4:15 – 5:00 — Architecture MVR dans Android Studio
Ouvre `app/src/main/java/com/example/vayasli/` et montre la propreté des 4 couches :
- **`model/`** (9 modèles) : `User`, `MobilityProfile`, `VisaDocument`, `VisaChecklistItem`, `Logement`, `HousingReservation`, `OffreTravail`, `AdminDocumentItem`, `AdminJobApplicationItem`.
- **`repository/`** (6 classes) : `DatabaseHelper` (v11 — 8 tables), `AuthManager`, `MobilityRepository`, `DocumentRepository`, `HousingRepository`, `JobRepository`.
- **`view/`** : `common/` (Main, Login, Signup), `candidate/` (Dashboard, Onboarding 1..4, Housing, Jobs, Docs, Premium, Profile), `admin/` (Vue globale, Docs, Logements + Form, Réservations, Jobs + Form, Profil).
- **`util/`** : `MapsHelper`, `StripePaymentManager`, `VayasliDialogHelper`, `CandidateNavHelper`, `AdminNavHelper`, `ImageLoader`, `ProfileAvatarHelper`.

---

## 2. Réponses Prêtes aux Questions du Professeur

### Logique Métier
- **« Pourquoi bloquer les candidatures emploi sous 100% ? »**
  Dans `JobRepository.postuler()`, on vérifie `score < 100` pour garantir que le dossier visa administratif est complet et validé avant toute démarche d'emploi étudiant.
- **« Comment est calculé le score Visa ? »**
  Dans `DocumentRepository.recalculerScoreVisa()` : 20% pour l'onboarding + 20% par justificatif approuvé par l'Admin (Identité, Inscription, Relevé bancaire, Assurance santé), plafonné à 100%.
- **« Comment fonctionne le contrôle d'accès Admin (RBAC) ? »**
  Chaque écran Admin appelle `gestionAuth.exigerAdmin(this)` dans `onCreate()` et `onResume()`, et `AdminNavHelper` / `CandidateNavHelper` masquent les barres de navigation incompatibles (4 onglets chacune).

### Technique (Android / Java / SQLite)
- **« Pourquoi le pattern Repository (MVR) plutôt que Controller ? »**
  Sur Android, l'`Activity` gère déjà le rôle de contrôleur d'interface, tandis que chaque `Repository` isole l'accès SQLite (`SELECT/INSERT/UPDATE/DELETE`) afin de garder les écrans propres et indépendants du stockage.
- **« Pourquoi SQLite avec `DatabaseHelper` ? »**
  Point d'accès unique (`DB_VERSION = 11`) : `onCreate()` crée les 8 tables (`users`, `mobility_profiles`, `visa_checklist`, `visa_documents`, `housing_listings`, `housing_bookings`, `job_offers`, `job_applications`) et `onUpgrade()` applique les migrations sans perte de données.
- **« Comment les mots de passe sont-ils sécurisés ? »**
  Hachage **SHA-256 avec sel** dans `DatabaseHelper.hacherMotDePasse()` + session conservée dans `SharedPreferences`.
- **« Comment gères-tu les PDF, images et Google Maps sans bloquer l'UI ? »**
  - PDF générés avec `android.graphics.pdf.PdfDocument` et prévisualisés avec `PdfRenderer`.
  - Requêtes réseau (`StripePaymentManager`, `ImageLoader`) exécutées sur un `ExecutorService` en arrière-plan avec retour sur le thread UI via `Handler(Looper.getMainLooper())`.
  - Géolocalisation via `MapsHelper.ouvrirDansGoogleMaps()` (`geo:lat,lng?q=...` avec repli automatique navigateur).
  - Dialogues uniformisés via `VayasliDialogHelper` (`MaterialCardView` + thème global `VayasliAlertDialogTheme`).
