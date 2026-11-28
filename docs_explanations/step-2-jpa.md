# Guide expliqué du projet — étapes 3 à 5

**Projet :** Clinic Appointment Booking — Jakarta EE 11  
**Dépôt expliqué :** ce dépôt de code  
**Dernière vérification documentée :** 26 novembre 2026

Ce document réunit et ordonne les explications des étapes locales 3, 4 et 5, le contenu du texte collé et les précisions vérifiées dans le code. Il garde le contexte du critère R5 pour expliquer comment l’API partage les services, mais le groupe local 6–9 possède désormais son propre dossier principal autonome : [docs/ETAPES_6_7_8.md](step-1-walking-skeleton.md). Ce dossier détaille l’API, les tests, la production et la finalisation, plutôt que de renvoyer le lecteur vers un document spécialisé. Les termes, fichiers et exemples suivent le code réel; toute limite est signalée comme future ou non vérifiée.

Pour les fondations, consulter [le guide des étapes 1–2](step-0-design.md), qui conserve aussi le contexte préparatoire de l’étape locale 0. Pour les rôles et protections Web, consulter aussi [la note de sécurité](../docs/security.md). Le choix concernant les rendez-vous touchés par un changement de disponibilité est détaillé dans [la note de conception](../docs/design-note.md).

## Sommaire

1. [Ce que demandent les étapes 3, 4 et 5](#1-ce-que-demandent-les-étapes-3-4-et-5)
2. [Comment exécuter le projet](#2-comment-exécuter-le-projet)
3. [Architecture et communication entre couches](#3-architecture-et-communication-entre-couches)
4. [Étape 3 — cœur métier, horaires et concurrence](#4-étape-3--cœur-métier-horaires-et-concurrence)
5. [Étape 4 — parcours Web](#5-étape-4--parcours-web)
6. [Étape 5 — authentification et sécurité](#6-étape-5--authentification-et-sécurité)
7. [Annotations et syntaxes utilisées](#7-annotations-et-syntaxes-utilisées)
8. [Carte des dossiers et inventaire des fichiers](#8-carte-des-dossiers-et-inventaire-des-fichiers)
9. [Technologies et outils](#9-technologies-et-outils)
10. [État des critères R1 à R12 du professeur](#10-état-des-critères-r1-à-r12-du-professeur)
11. [Tests : ce qui est démontré et ce qui ne l’est pas](#11-tests--ce-qui-est-démontré-et-ce-qui-ne-lest-pas)
12. [Questions et réponses pour comprendre et préparer le viva](#12-questions-et-réponses-pour-comprendre-et-préparer-le-viva)
13. [Suite conseillée](#13-suite-conseillée)
14. [Présenter les étapes 3 à 5 au professeur](#14-présenter-les-étapes-3-à-5-au-professeur)

## 1. Ce que demandent les étapes 3, 4 et 5

Attention aux deux numérotations : **Étape 3** est une phase du plan de travail; **R3** est une exigence du barème du professeur. Elles sont liées, mais ne désignent pas la même chose.

| Étape locale | Ce qu’il faut construire | Résultat attendu à la fin |
|---|---|---|
| **3 — Cœur métier** | Règles de réservation, annulation, horaires, chevauchements et concurrence. | Le service refuse un horaire invalide ou déjà pris et permet à au plus une demande concurrente d’obtenir le même créneau. Les règles fonctionnent hors de l’interface. |
| **4 — Web** | Parcours navigateur avec Servlets, JSP, JSTL/EL, formulaires, messages d’erreur et Post/Redirect/Get. | Un patient peut consulter les médecins, voir les créneaux, réserver, recevoir un code et annuler. Le personnel a ses écrans de planning et de gestion. |
| **5 — Sécurité** | Connexion, session, rôles, contrôle de propriété et protection CSRF pour les POST. | Un médecin ne modifie et ne consulte que sa propre fiche; la réception a les opérations prévues pour son rôle; les pages publiques restent accessibles sans compte. |

Les étapes dépendent les unes des autres :

Étape 3 : règles et services métier  
↓  
Étape 4 : les Servlets appellent ces services depuis le navigateur  
↓  
Étape 5 : filtres et services protègent ces chemins

### État du projet avant ces étapes

Les étapes 0 à 2 ont posé le WAR Maven, les entités JPA, les dépôts, les premières pages et la base de test H2. Le modèle a cinq entités : User, Specialty, Doctor, AvailabilitySlot et Appointment. Doctor a des relations 1-N avec Appointment et AvailabilitySlot; chaque objet enfant contient le côté inverse N-1.

Les étapes 3 à 5 ont ajouté les services, le traitement des formulaires et la sécurité Web. Le 26 novembre, les deux profils Maven ont chacun exécuté 90 tests sans échec lorsque PostgreSQL opt-in était configuré; les deux tests PostgreSQL sont ignorés si cette configuration manque. La WAR `prod` a aussi été démarrée sur WildFly 42/JDK 25 avec PostgreSQL 17.9 dans une configuration jetable. Cela ne signifie pas que chaque formulaire a été parcouru visuellement ni que le serveur de production durable, HTTPS et les secrets sont configurés.

Le sujet demande au moins huit opérations visibles réparties sur deux rôles. Le code en représente déjà plusieurs : le patient consulte les médecins, voit les créneaux, réserve et annule; le médecin consulte son planning et ajoute/supprime ses disponibilités; la réception réserve pour un patient, consulte les plannings, gère des comptes et traite les suivis. Les écrans Web sont complétés par l’API JSON du critère R5. Les tests HTTP locaux vérifient l’API, tandis que son intégration au WildFly/RESTEasy est un contrôle runtime distinct.

## 2. Comment exécuter le projet

### Pourquoi un fichier Java indique parfois « not runnable »

Les classes comme AppointmentService, DoctorRepository ou BookingServlet ne sont pas des programmes autonomes. Elles n’ont pas de méthode main et ne se lancent pas séparément avec le bouton ▶ de l’IDE. Jakarta EE les fait fonctionner comme un ensemble dans un serveur.

Le démarrage normal est :

1. Maven compile le projet et fabrique un fichier WAR.
2. WildFly démarre et charge les composants Jakarta EE.
3. On déploie le WAR sur WildFly.
4. On ouvre l’URL de l’application dans un navigateur.

Depuis le dossier du projet, la commande de construction documentée est **mvn -Pdev clean package**. Elle produit **target/clinic-booking.war**. En développement, le profil dev utilise la source H2 ExampleDS de WildFly.

### Distinguer trois messages différents

| Message ou situation | Ce qu’il signifie | Action adaptée |
|---|---|---|
| L’IDE dit qu’une classe est « not runnable » | La classe n’est pas une application Java autonome. | Construire le WAR avec Maven puis exécuter WildFly. |
| Maven signale une erreur de compilation | Un fichier Java ou une dépendance empêche la construction. | Lire la première erreur de compilation, pas seulement les derniers messages du journal. |
| Ancien échec de déploiement WildFly | Un ancien WAR utilisait un nom JNDI `ExampleDS` avec retours à la ligne/espaces. Le journal consulté ne contient pas `XNIO001001`. | La configuration dev filtrée a été corrigée. La WAR dev actuelle a ensuite été déployée et démarrée sur WildFly 42 sous JDK 25; le premier échec n’établissait donc pas une incompatibilité Java 25. |

Le code source cible Java release 21. La machine de travail utilise JDK 25 et JDK 11; les deux builds Maven et le smoke test WildFly ont fonctionné sous JDK 25 en ciblant release 21. Un essai sur JDK 21 reste conseillé pour coller à l'environnement de cours, mais cette vérification ne justifie pas de conclure que JDK 25 causait l'ancien problème JNDI. Ne pas confondre un fichier Java non lançable tout seul avec un échec de déploiement.

## 3. Architecture et communication entre couches

### Chemin d’une requête Web

Navigateur  
→ EncodingFilter  
→ SecurityFilter  
→ CsrfFilter pour un POST  
→ Servlet  
→ Service métier  
→ Repository  
→ EntityManager / JPA / Hibernate  
→ Base de données  
→ DTO ou record  
→ Servlet  
→ JSP avec EL/JSTL  
→ HTML vers le navigateur

Le chemin REST utilise aussi les services existants, mais entre par des ressources JAX-RS. Les routes patient restent publiques. Le filtre rend disponible au service un acteur de session encore actif; le planning exige un acteur, et une réservation faite par réception conserve cette identité. Le service refuse un rôle médecin sur la réservation et vérifie encore le rôle/propriétaire du planning. Ces flux ont passé des tests HTTP locaux et un smoke test HTTP sur WildFly 42/RESTEasy; la vérification visuelle du navigateur reste distincte.

### Mission des couches

| Couche | Question à laquelle elle répond | Rôle dans ce projet |
|---|---|---|
| **Model** | « Quelles données sont stockées ? » | Les entités JPA User, Doctor, Appointment, etc. représentent les données persistées. |
| **Domain / DTO** | « Quelles valeurs ou règles simples circulent ? » | TimeRange porte la règle de temps; les records transportent uniquement les données utiles à une page. |
| **Repository** | « Comment lire ou écrire la base ? » | Utilise EntityManager, JPQL et des paramètres nommés. Ne décide pas si une réservation respecte les règles métier. |
| **Service** | « Est-ce que l’action respecte les règles ? » | Valide les demandes, vérifie le rôle/propriétaire et regroupe les changements dans une transaction. |
| **Filter** | « Cette requête peut-elle continuer ? » | Applique avant le Servlet des contrôles Web comme rôle et CSRF. |
| **Servlet** | « Comment traduire HTTP en appel de l’application ? » | Lit formulaire et URL, appelle le service, choisit status, forward ou redirect. |
| **JSP** | « Comment montrer les données ? » | Produit le HTML avec EL/JSTL. Elle ne doit pas contenir une règle métier ou une requête JPA. |

Donc : **un Servlet n’est pas JPA et n’est pas une JSP**. Le Servlet reçoit la requête; le service décide; le repository accède à la base; la JSP affiche le résultat.

Cette séparation permet à plusieurs interfaces d’utiliser les mêmes règles. L’interface Web et l’API REST appellent toutes deux AppointmentService.book() au lieu de réécrire la règle d’overlap.

### Parcours réels, fichier par fichier

#### 1. Le patient demande les créneaux

```text
GET /slots?doctorId=1&date=2026-11-27
  → SlotListServlet.doGet()
  → Forms.positiveLong() et lecture de la date
  → SlotService.findOpenSlots()
  → DoctorRepository.findById()
  → AvailabilitySlotRepository.findByDoctorAndInterval()
  → AppointmentRepository.findActiveByDoctorAndDay()
  → TimeRange.overlaps() élimine les rendez-vous BOOKED occupés
  → request.setAttribute("slots", ...)
  → forward vers WEB-INF/views/slots.jsp
  → JSTL/EL produit le HTML des créneaux
```

La Servlet adapte les paramètres HTTP et prépare la vue. Le service calcule les créneaux; les repositories lisent la base. La JSP ne fait ni requête JPA ni décision de réservation.

#### 2. Le patient réserve dans le Web

```text
GET /book?doctorId=1&date=...&start=...
  → BookingServlet.doGet()
  → SlotService.findOpenSlots() revérifie que le créneau est encore ouvert
  → BookingDraft.selectSlot() garde médecin/date/heure dans la session
  → forward vers book.jsp avec le token CSRF

POST /book avec _csrf + nom/téléphone/email
  → CsrfFilter valide le token avant la Servlet
  → BookingServlet.doPost() valide les champs de formulaire
  → AppointmentService.book() refait toutes les règles sous transaction
  → repositories + EntityManager/Hibernate écrivent sur H2 en dev
  → BookingDraft.clear(), Flash.put(), sendRedirect(/book/done)
  → BookingDoneServlet.doGet() consomme le message flash
  → book-done.jsp affiche le code secret une seule fois
```

Le GET ne réserve rien. Seul le POST appelle `book()`. Le service vérifie encore l’horaire même si le créneau était ouvert sur la page précédente; cela ferme la fenêtre de concurrence entre affichage et soumission.

#### 3. Le client REST suit la même règle

```text
GET /api/csrf → CsrfResource.token() → token + cookie de session
POST /api/appointments avec cookie + X-CSRF-Token + JSON
  → CsrfFilter protège l’écriture HTTP
  → RestApplication achemine vers AppointmentResource.create()
  → AppointmentRequestDto.toDomain() valide la frontière JSON
  → AppointmentService.book() applique la même transaction métier
  → ApiExceptionMapper transforme une erreur attendue en enveloppe JSON
  → succès : HTTP 201 + reçu AppointmentResponseDto + Location
```

Pour `GET /api/doctors/{id}/schedule`, `RestSecurityFilter` place l’`Actor` actif de la session dans le `SecurityContext`; `DoctorResource.getSchedule()` le transmet à `AppointmentService.scheduleFor()`. Le service vérifie le rôle et la propriété. Une ressource REST ne lit jamais directement `EntityManager`.

#### 4. La même exception devient une réponse selon l’interface

```text
AppointmentService détecte l’overlap
  → lance OverlapException
  → Web : BookingServlet/WebErrors fixe HTTP 409 et réaffiche book.jsp
  → REST : ApiExceptionMapper renvoie HTTP 409 et ErrorResponseDto en JSON
```

Cette séparation garde une seule règle métier et deux présentations d’erreur adaptées aux deux interfaces.

## 4. Étape 3 — cœur métier, horaires et concurrence

### 4.1 Règle de temps

Le projet représente un intervalle sous la forme semi-ouverte **[start, end)** : le début est inclus et la fin est exclue. La règle d’overlap est :

**existing.start < requested.end AND existing.end > requested.start**

Ainsi, 09:00–09:30 et 09:30–10:00 sont adjacents et autorisés. 09:00–10:00 et 09:30–10:30 se chevauchent et le second rendez-vous est refusé.

TimeRange est un record Java indépendant de JPA, des Servlets et de HTTP. Il vérifie start < end et fournit overlaps(), contains() et duration(). Il est isolé parce que cette règle mathématique peut être réutilisée et testée sans démarrer une base ou un serveur.

### 4.2 Réservation : AppointmentService.book()

Le service ne fait pas confiance à la liste de créneaux affichée : elle a pu changer après son affichage. Il revalide toute la demande sous transaction.

| Ordre | Ce que fait book() | Pourquoi |
|---|---|---|
| 1 | Vérifie les champs, le médecin, le début futur, le nom et les coordonnées. | Un formulaire invalide ne doit pas toucher la base. |
| 2 | Si un acteur existe, exige le rôle RECEPTION. Un patient public n’a pas d’Actor; la réception en a un. | Le patient anonyme peut réserver pour lui-même, mais seul le rôle réception peut utiliser une session de personnel pour réserver au nom d’un patient. |
| 3 | Prend le verrou pessimiste de la ligne Doctor avec DoctorRepository.findByIdForUpdate(). | Sérialise les réservations et modifications d’horaires de ce médecin. |
| 4 | Vérifie que le médecin et son compte existent et sont actifs. Calcule endTime depuis consultationMinutes. | Un rendez-vous doit respecter le médecin choisi et sa durée réelle. |
| 5 | Vérifie que le rendez-vous entier est dans une disponibilité et ne traverse pas minuit. | Il ne suffit pas que le seul début soit disponible. |
| 6 | Cherche un Appointment BOOKED qui chevauche. CANCELLED, RESCHEDULED et RECEPTION_ACTION_REQUIRED ne bloquent pas. | Vérifie la règle centrale juste avant l’écriture. |
| 7 | Si la réservation vient de la réception, revalide son compte actif; génère un code d’annulation aléatoire. | Le compte ne doit pas être désactivé entre le login et cette requête; le code sert de secret pour l’annulation publique. |
| 8 | Crée Appointment en statut BOOKED, avec patient, médecin, horaires et éventuellement bookedBy; fait persist via AppointmentRepository. | Une seule écriture enregistre le rendez-vous complet. |
| 9 | Retourne BookingConfirmation, un record de présentation, au Servlet. | La JSP reçoit seulement les valeurs nécessaires, pas une entité JPA ouverte. |

La fin du service valide la transaction si tout réussit. Une erreur métier est une RuntimeException; le gestionnaire de transactions annule les écritures de cette transaction (rollback).

### 4.3 Concurrence et verrou du médecin

La **concurrence** est le cas où plusieurs opérations se déroulent au même moment. Le risque ici : deux patients réservent le même médecin et la même heure.

Sans verrou :

Patient A vérifie : aucun overlap  
Patient B vérifie en même temps : aucun overlap  
Patient A insère  
Patient B insère  
Résultat incorrect : deux rendez-vous se chevauchent

findByIdForUpdate(doctorId, timeout) utilise JPA LockModeType.PESSIMISTIC_WRITE pour verrouiller la ligne du médecin jusqu’à la fin de la transaction. La séquence devient : verrou → disponibilité → overlap → insertion. La deuxième demande pour le même médecin attend la première; après son commit, elle relit les rendez-vous et détecte le conflit. Un autre médecin possède une autre ligne et n’attend pas ce verrou.

Le verrou est posé sur Doctor parce que toute réservation de ce médecin se coordonne sur une même ligne stable, y compris quand aucun Appointment correspondant n’existe encore. Verrouiller uniquement le rendez-vous à créer ne protégerait rien : cette ligne n’existe pas au moment où les demandes vérifient qu’elle est libre.

ClinicConfig fixe le délai à 5 000 ms. Ce n’est ni l’horaire d’ouverture de la clinique ni une durée de rendez-vous : c’est le maximum d’attente pour obtenir le verrou. Si la base ne le donne pas à temps, le service transforme l’erreur JPA en LockTimeoutException, affichée comme conflit réessayable.

Le test ConcurrentBookingTest crée deux transactions/contexte JPA H2 et vérifie qu’une seule réservation passe. Le test a aussi été exécuté temporairement sans verrou : les deux réservations ont réussi, donc le test a échoué; après restauration du verrou, il est repassé. Cette preuve porte sur H2, pas sur PostgreSQL ou WildFly.

### 4.4 Annulation

AppointmentService.cancel(code) est l’annulation publique du patient :

1. recherche le rendez-vous par code secret;
2. renvoie une erreur 404 si le code est vide ou inconnu;
3. si le rendez-vous est déjà `CANCELLED`, ne fait rien — c’est une opération idempotente; si le rendez-vous est déjà `RESCHEDULED`, rejette avec `409 Conflict` (`AppointmentConflictException`);
4. refuse l’annulation patient si l’heure courante est après `startTime` moins une heure;
5. sinon met `status` à `CANCELLED` et retire le flag `receptionActionRequired`.

À l’instant exact de la limite (`startTime − 1 heure`), l’annulation est encore acceptée. À moins d’une heure, elle est refusée.

`AppointmentService.cancelForReception(actor, code)` exige `RECEPTION` et permet à la réception d’annuler un rendez-vous `BOOKED` ou `RECEPTION_ACTION_REQUIRED` sans appliquer le cutoff d’annulation autonome du patient. De même, `AppointmentService.rescheduleForReception(actor, appointmentId, targetDoctorId, newStartTime)` verrouille les fiches médecin concernées en ordre croissant d’ID (prévention de deadlock), bascule l’ancien rendez-vous à `status = RESCHEDULED` (`receptionActionRequired = false`), crée un nouveau rendez-vous `BOOKED` sur le créneau libre sélectionné et lie `rescheduledTo`. Dans les deux cas, les écritures partagent la même transaction.

### 4.5 Calcul des créneaux

SlotService.findOpenSlots(doctorId, date) construit des créneaux de la durée propre au médecin :

1. charge le médecin actif et ses périodes de disponibilité de la journée;
2. charge en une requête les rendez-vous BOOKED de cette journée;
3. parcourt les périodes par pas de consultationMinutes;
4. crée un TimeRange par candidat;
5. élimine les candidats passés ou en overlap avec un rendez-vous BOOKED;
6. renvoie des records AvailableSlot.

La durée du pas est la durée d’une consultation. Le code actuel n’a pas un champ « clinique ouverte/fermée » ni une durée indépendante de pas dans ClinicConfig. Les périodes disponibles saisies par le médecin déterminent l’intervalle pendant lequel il accepte des réservations.

Ce calcul sert à afficher les candidats. book() recommence les vérifications sous le verrou au moment de l’écriture; une liste affichée ne réserve pas automatiquement une place.

### 4.6 Disponibilités et rendez-vous déjà promis

AvailabilityService ajoute ou supprime une période, vérifie qu’elle est valide, dans la même journée, et ne chevauche pas une autre disponibilité. Il prend le même verrou Doctor que la réservation.

**Choix réel de ce projet :** si une disponibilité est modifiée/supprimée (ou si le médecin est désactivé) et qu’un rendez-vous futur n’est plus couvert, le service ne le supprime jamais silencieusement mais ne le laisse plus faussement en statut `BOOKED`. `AvailabilityService.recalculateFutureFlags()` passe son statut à `RECEPTION_ACTION_REQUIRED` et `receptionActionRequired = true` dans la même transaction. Parce que les plannings actifs et la disponibilité ne prennent en compte que `status = BOOKED`, ce rendez-vous disparaît immédiatement des créneaux/plannings actifs. La réception le voit dans `/reception/home` et `/reception/appointments`, contacte le patient, puis soit l’annule (`CANCELLED`) soit le replanifie atomiquement via `/reception/reschedule` (`RESCHEDULED` + nouveau `BOOKED` lié par `rescheduledTo`). Si une disponibilité couvrante est rétablie avant l’intervention de la réception et qu’aucun autre `BOOKED` ne chevauche l’intervalle, l’appointment repasse automatiquement en `BOOKED` (`receptionActionRequired = false`).

Pourquoi ce choix : une réservation déjà donnée au patient est un engagement distinct de la plage de disponibilité future. Effacer la réservation ferait perdre cet engagement et pourrait permettre une nouvelle réservation sur la même heure. Le coût est que la réception doit consulter et traiter la liste des suivis.

Cette différence est documentée dans docs/design-note.md et dans le code. Il faut la présenter au professeur comme une décision défendue du projet, et non dire que le projet refuse toujours la suppression de la plage.

### 4.7 Horloge et temps local

ClinicConfig fournit la zone Africa/Tunis, une Clock, now() et le timeout de verrou. Les services appellent cette Clock plutôt que de disperser LocalDateTime.now(). Dans un test, une horloge fixe rend les règles de temps répétables.

Le modèle emploie LocalDateTime interprété dans la zone locale de la clinique; il ne mélange pas ce choix avec une conversion UTC. ConsultationMinutes appartient au médecin. Le cutoff patient est calculé, non stocké.

## 5. Étape 4 — parcours Web

### 5.1 Les parcours et routes

| Servlet / méthode | Route HTTP | Entrées lues | Appel et sortie |
|---|---|---|---|
| `DoctorListServlet.doGet()` | `GET /doctors` | Aucune donnée obligatoire. | Appelle `DoctorService.findPublicDoctors()`; pose les résumés/CSRF puis `forward` vers `doctors.jsp`. |
| `SlotListServlet.doGet()` | `GET /slots` | `doctorId`, `date`. | Valide l’ID/date; appelle `DoctorService` et `SlotService.findOpenSlots()`; `forward` vers `slots.jsp` avec créneaux/erreurs. |
| `BookingServlet.doGet()` | `GET /book` | `doctorId`, `date`, `start`. | Recalcule les créneaux; redirige vers `/slots` si l’heure n’est plus ouverte, sinon remplit `BookingDraft` et `forward` vers `book.jsp`. |
| `BookingServlet.doPost()` | `POST /book` | `_csrf`, `patientName`, `patientPhone`, `patientEmail`; la sélection vient du brouillon de session. | Valide puis appelle `AppointmentService.book(actor, request)`. Erreur : garde les valeurs et `forward`; succès : vide le brouillon, stocke un flash et redirige vers `/book/done`. |
| `BookingDoneServlet.doGet()` | `GET /book/done` | Confirmation flash de la session. | Consomme la confirmation une fois; `forward` vers `book-done.jsp`; sans flash, redirige vers `/doctors`. |
| `CancelServlet.doGet()` | `GET /cancel`, `GET /reception/cancel` | Code optionnel et chemin courant. | Prépare le formulaire adapté et le token CSRF; `forward` vers `cancel.jsp`. |
| `CancelServlet.doPost()` | `POST /cancel`, `POST /reception/cancel` | `_csrf`, `code`. | Appelle `AppointmentService.cancel()` ou `cancelForReception()` selon la route; succès par redirect, erreur par `forward`. |
| `CancelDoneServlet.doGet()` | `GET /cancel/done` | Message flash. | Consomme le message une fois puis `forward` vers `cancel-done.jsp`. |
| `AvailabilityServlet.doGet()` | `GET /doctor/availability`, `GET /reception/availability` | `date`, `doctorId` pour réception. | Appelle `AvailabilityService.periodsFor()`; prépare la liste de médecins pour réception; `forward` vers `doctor/availability.jsp`. |
| `AvailabilityServlet.doPost()` | `POST /doctor/availability`, `POST /reception/availability` | `_csrf`, `operation=add/remove`, heures ou `slotId`, médecin/date. | Appelle `addPeriod()` ou `removePeriod()`; succès redirect/GET; erreur `forward` avec les erreurs. |
| `ScheduleServlet.doGet()` | `GET /doctor/schedule`, `GET /reception/schedule` | `date`, `doctorId` facultatif pour réception. | Appelle `AppointmentService.scheduleFor(actor, ...)`; le service revalide rôle/propriété; `forward` vers `doctor/schedule.jsp`. |
| `ReceptionHomeServlet.doGet()` | `GET /reception/home` | Aucune donnée obligatoire. | Appelle `receptionDashboard()`, `listStaff()`, `receptionFollowUps()` et `receptionAppointments()` ; `forward` vers `reception/home.jsp`. |
| `ReceptionBookingServlet.doGet/doPost()` | `GET/POST /reception/book` | `specialtyId`, `doctorId`, `date`, `start`, champs patient. | Workflow guichet en 5 étapes réutilisant `BookingDraft` et `AppointmentService.book(actor, ...)` avec `bookedBy`. |
| `ReceptionRescheduleServlet.doGet/doPost()` | `GET/POST /reception/reschedule` | `id`, `doctorId`, `date`, `startTime`. | GET charge le détail et les créneaux ; POST exécute `rescheduleForReception()` (`RESCHEDULED` + nouveau `BOOKED`) et redirige PRG vers `/reception/appointment?id=<newId>`. |
| `UserAdminServlet.doGet/doPost()` | `GET/POST /reception/users` | POST : `_csrf`, `operation=createDoctor|createReception|create|edit|active`. | GET charge `doctorStaff` et `receptionStaff` ; POST valide avec clés d’erreur dédiées par formulaire et redirige PRG. |
| `LoginServlet.doGet/doPost()` | `GET/POST /login` | POST : `_csrf`, email, mot de passe. | GET montre `login.jsp`; POST appelle `AuthService.authenticate()`, renouvelle session et crée `Actor`; erreur `forward`, succès redirect. |
| `LogoutServlet.doPost()` | `POST /logout` | `_csrf`, session courante. | Invalide la session entière puis redirige vers `/login`. |
| `PingServlet.doGet()` | `GET /ping` | Aucune. | Répond `Clinic application is running` (`200 text/plain`) pour vérifier le contexte déployé. |

La réception dispose de sa propre interface complète (`/reception/book`, `/reception/reschedule`, `/reception/doctors`, `/reception/users`) tout en partageant la logique transactionnelle centrale d’`AppointmentService` (aucune duplication des règles métier).

### 5.2 forward(), sendRedirect() et PRG

**forward()** est une redirection interne au serveur vers une JSP. Le navigateur ne fait pas de nouvelle requête et garde l’URL de la Servlet. Les attributs posés sur la requête restent disponibles. Il convient pour afficher un GET ou réafficher un formulaire invalide avec ses erreurs.

**sendRedirect()** renvoie une réponse au navigateur lui demandant de faire une nouvelle requête GET à une URL. Après un POST réussi, le projet utilise **Post/Redirect/Get (PRG)** : si l’utilisateur rafraîchit, son navigateur recharge le GET de résultat et ne répète pas la réservation.

La confirmation est mise temporairement dans Flash avant le redirect, puis BookingDoneServlet la consomme. Elle n’est pas réutilisée au refresh.

### 5.3 JSP, EL et JSTL

Les JSP sont des modèles HTML placés sous WEB-INF/views. WEB-INF empêche un appel direct du navigateur à ces fichiers; on passe par la Servlet qui fournit les données.

- **EL** lit les attributs de requête/session dans la page. Les records qui doivent être lus par les JSP exposent des accesseurs JavaBean get…() compatibles avec cette expression.
- Une expression de la forme &#36;{slot.startTime} demande à EL de lire la propriété startTime de l’objet slot fourni par la Servlet.
- **JSTL** fournit des balises de présentation comme c:if et c:forEach pour les conditions et les listes.
- Exemple de liste : c:forEach parcourt la collection slots; c:out affiche la propriété startTime en l’échappant.
- **c:out** échappe le texte affiché dans HTML; cela réduit le risque d’injection de balises/script (XSS).
- Les JSP ne contiennent pas de scriptlets Java. Les directives JSP (page, taglib, include) ne sont pas des scriptlets.

#### Chaque vue : qui lui donne les données et où part le formulaire ?

| Vue | Données posées par la Servlet | Actions HTML et suite du flux |
|---|---|---|
| `login.jsp` | `csrfToken`, `demoVisible`, `error`. | POST `/login` avec `_csrf`, `email`, `password`; la Servlet transmet les valeurs à `AuthService`. |
| `doctors.jsp` | `doctors` : résumés publics de médecins actifs. | Lien de navigation vers `/slots`; le patient choisit médecin/date sur la page suivante. |
| `slots.jsp` | `doctors`, `doctorId`, `date`, `slots`, `errors`, `csrfToken`. | Formulaire GET `/slots` avec médecin/date; chaque bouton/lien de créneau ouvre GET `/book` avec médecin/date/début. |
| `book.jsp` | `doctor`, `draft`, `errors`, `error`, `csrfToken`. | POST `/book` avec `_csrf`, nom patient, téléphone/email optionnels; sélection du créneau conservée dans `BookingDraft`. |
| `book-done.jsp` | `confirmation` consommée depuis `Flash`. | Affiche le code secret une fois et donne un lien vers le formulaire `/cancel?code=...`. |
| `cancel.jsp` | `code`, `receptionAction`, `error`, `csrfToken`. | Patient envoie le code visible; réception confirme le code caché; POST vers `/cancel` ou `/reception/cancel`. |
| `cancel-done.jsp` | Message de résultat consommé depuis `Flash`. | Confirme l’annulation; aucun POST n’est répété lors du refresh. |
| `doctor/availability.jsp` | `date`, `doctorId`, `periods`, `doctors` pour réception, `errors`, `csrfToken`. | GET filtre la liste; POST `operation=add` avec début/fin ou `operation=remove` avec `slotId`. |
| `doctor/schedule.jsp` | `date`, `doctorId`, `entries`, `doctors` pour réception, `error`, `csrfToken`. | GET demande le jour; réception choisit un médecin, le médecin ne choisit pas l’identifiant d’un autre profil. |
| `reception/home.jsp` | `stats`, `registeredStaffCount`, `followUps`, `todayAppointments`, `csrfToken`. | Tableau de bord clinique temps réel ; liens `/reception/reschedule?id=...` et formulaire `/reception/cancel` pour chaque conflit `RECEPTION_ACTION_REQUIRED`. |
| `reception/reschedule.jsp` | `detail`, `doctors`, `date`, `slotBoard`, `selectedStart`, `errors`, `csrfToken`. | Sélection guidée médecin/date/créneau ouvert et confirmation atomique de replanification vers `POST /reception/reschedule`. |
| `reception/users.jsp` | `doctorStaff`, `receptionStaff`, `specialties`, `roleFilter`, `editUser`, `errors`, `csrfToken`. | Deux formulaires dédiés (`Create Doctor Account` et `Create Reception Account`) et deux listes correspondantes (`Doctor Accounts` et `Reception Accounts`) + édition/activation. |
| `layout/header.jspf`, `footer.jspf` | `sessionScope.actor`, `sessionScope.role`, `activeNav`, `csrfToken`. | Isolation stricte des menus après connexion : un compte `DOCTOR` ou `RECEPTION` ne voit aucun lien patient externe (`Home`, `Find a Doctor`, `Specialties`, `Cancel Appointment`, `Book an Appointment`, `Staff Login`), uniquement les menus et actions de son rôle. |
| `error/403.jsp`, `404.jsp`, `500.jsp` | Page générique et message non sensible préparé par le conteneur. | Affichage de l’erreur sans exposer exception, SQL ou stack trace. |

Chaque valeur saisie et chaque sortie utilisateur sont affichées avec `c:out` dans les vues concernées. Les règles d’accès ne reposent pas sur le fait que la navigation cache un lien : les filtres/services contrôlent aussi la requête serveur.

## 6. Étape 5 — authentification et sécurité

### 6.1 Connexion, session et déconnexion

Connexion :

login.jsp → POST /login → CsrfFilter → LoginServlet → AuthService → UserRepository + PasswordHasher/BCrypt

Si l’email, le mot de passe ou le statut du compte ne conviennent pas, LoginServlet réaffiche une erreur générique. Si tout convient, il change l’identifiant de session, renouvelle le token CSRF, place un Actor minimal en session et redirige.

Actor contient userId, email et rôle; il ne contient ni mot de passe ni hash. SecurityFilter revalide aussi que le compte est encore actif. LogoutServlet appelle session.invalidate(), ce qui supprime Actor, BookingDraft, données flash et token de cette session.

### 6.2 Rôles et propriété d’une fiche

| Acteur | Accès prévu par le code |
|---|---|
| Patient anonyme | Liste de médecins actifs, créneaux, réservation et annulation avec code. Il n’a pas de ligne User ni de rôle patient stocké. |
| DOCTOR | Gère ses propres disponibilités et consulte sa propre fiche de planning. |
| RECEPTION | Réserve au nom d’un patient, gère disponibilités/plannings, suit des réservations signalées et gère les comptes du personnel. |

SecurityFilter protège les préfixes Web /doctor/* et /reception/*. AuthorizationService et les services répètent les contrôles importants. Le filtre protège l’entrée HTTP; le service empêche qu’un autre appelant ou une erreur de routage contourne la règle.

Exemple : le médecin B ne peut pas ajouter l’identifiant du médecin A dans l’URL. Le filtre voit que B a le rôle médecin, mais AppointmentService.scheduleFor() et AvailabilityService vérifient en plus que la fiche appartient à B. Sinon le service lève ForbiddenOperationException.

### 6.3 CSRF : le token du formulaire et celui de la session

CSRF est une requête forgée : un autre site essaie d’utiliser le navigateur où le personnel est connecté pour envoyer un POST sans que la personne le demande.

1. CsrfTokens.ensureToken() crée un secret aléatoire pour la session.
2. La Servlet met ce token dans la requête.
3. La JSP place une copie dans un champ caché nommé _csrf.
4. À chaque POST, CsrfFilter compare la valeur du formulaire à celle de la session avec MessageDigest.isEqual.
5. Si absent ou différent, le filtre renvoie 403 avant le Servlet.

La valeur cachée du formulaire est une copie de vérification; le token stocké en session est le secret de référence. Les deux doivent correspondre. Le renouvellement au login évite de garder le même token d’avant authentification. CSRF ne remplace ni le rôle ni le contrôle de propriété.

### 6.4 Sécurité Web et sécurité REST

| Chemin | Première barrière | Contrôle métier partagé |
|---|---|---|
| Web actuel | EncodingFilter → SecurityFilter → CsrfFilter → Servlet | AppointmentService, AvailabilityService, UserService et AuthorizationService. |
| REST | RestSecurityFilter JAX-RS → DoctorResource | Le filtre fournit l’Actor de session; AppointmentService.scheduleFor revérifie le rôle et la propriété. Les ressources de réservation réutilisent les mêmes services métier que le Web. |

Une API est une autre entrée que le formulaire Web; un filtre Servlet ne remplace pas un filtre JAX-RS. Dans ce dépôt, RestSecurityFilter protège le planning en vérifiant qu’une session de personnel active existe, puis expose son Actor au SecurityContext JAX-RS. Le service vérifie ensuite le rôle et la propriété. Le test unitaire du filtre est complété par un smoke test HTTP WildFly/RESTEasy : la route rend 401 sans session, 200 pour le planning autorisé et 403 si le médecin demande le planning d’un autre.

### 6.5 Autres protections et limites

Les formulaires utilisent des valeurs échappées avec JSTL; les dépôts lient les valeurs JPQL à des paramètres nommés; web.xml limite une session inactive à 30 minutes et marque le cookie HttpOnly. HttpOnly empêche JavaScript de lire le cookie, mais ne remplace pas CSRF.

Le cookie Secure est filtré à true dans le profil prod et false dans dev; HTTPS doit encore être configuré et observé sur le serveur. SameSite, la limitation des tentatives de connexion et une limitation du débit pour l’annulation sont encore à renforcer avant une vraie production. Le profil prod masque les identifiants démo; cela ne signifie pas que la base PostgreSQL de production est déjà configurée.

## 7. Annotations et syntaxes utilisées

Une annotation Java commence généralement par @. Elle donne une information au conteneur ou à l’outil qui exécute le code; ce n’est pas un appel de fonction ordinaire.

| Syntaxe | Définition simple | Où et pourquoi dans ce projet |
|---|---|---|
| @Stateless | Bean EJB sans état de conversation propre à un utilisateur entre ses appels. | AuthService, DoctorService et SlotService. Le conteneur les gère; ils ne gardent pas de formulaire dans leurs champs. Satisfait la partie EJB Stateless de R3. |
| @SessionScoped | Bean CDI propre à une session utilisateur; l’objet doit être sérialisable. | BookingDraft conserve le médecin, la date, le début et les coordonnées pendant le formulaire multi-page. Il est vidé après réussite. |
| @Stateful | Bean EJB qui peut garder un état de conversation géré par le conteneur. | Pas utilisé. Le besoin local de brouillon est couvert par BookingDraft @SessionScoped. |
| @Singleton | Bean EJB partagé au niveau de l’application. | ClinicConfig garde une configuration immuable; DataSeeder est l’initialiseur partagé. Ne pas y mettre des données propres à un patient. |
| @Startup | Demande au conteneur de créer le singleton au démarrage. | DataSeeder prépare les données de démonstration au démarrage en profil dev. |
| @ApplicationScoped | Bean CDI partagé pendant la vie de l’application. | Services sans état conversationnel, dépôts, CodeGenerator et AuthorizationService. Partagé ne signifie pas qu’on y stocke des données utilisateur dans des champs. |
| @Inject | Demande à CDI de fournir un composant géré. | Lie les Servlets aux services, les services aux dépôts et les services entre eux. Peut injecter les beans EJB/CDI présents. |
| @Transactional | Encadre la méthode par une transaction gérée par Jakarta Transactions. | book(), cancel(), gestion des disponibilités et comptes. Si l’opération échoue avec une exception non vérifiée, les écritures sont annulées. |
| @TransactionAttribute(REQUIRED) | Attribut transactionnel EJB : rejoindre la transaction existante ou en démarrer une si nécessaire. | Présent sur le seeder. Ce n’est pas l’annotation utilisée pour les frontières des opérations des services métier; celles-ci utilisent @Transactional. |
| @Entity | Déclare une classe persistée par JPA. | User, Specialty, Doctor, AvailabilitySlot et Appointment. |
| @OneToMany / @ManyToOne | Décrivent respectivement une collection enfant et le lien enfant vers son parent. | Doctor → plusieurs appointments/availabilitySlots; chaque enfant pointe vers son doctor. |
| @Enumerated(EnumType.STRING) | Stocke le nom lisible de la valeur enum. | Rôle du compte et état du rendez-vous. |
| @PersistenceContext | Demande à Jakarta Persistence un EntityManager géré. | Les dépôts reçoivent leur EntityManager; les Servlets et services ne font pas de JPQL directement. |
| @WebServlet | Associe une URL à une Servlet. | Exemple : /book à BookingServlet. |
| @WebFilter ou configuration web.xml | Associe un filtre au chemin Web. | Les filtres du projet sont déclarés dans web.xml afin de rendre leur ordre explicite. |
| @Provider / @Priority | Déclare un composant JAX-RS et son ordre de filtre. | RestSecurityFilter s’exécute au niveau authentification avant la ressource de planning. |
| @Valid | Déclenche la validation Bean Validation d’un objet annoté. | Pas utilisé ici : la validation actuelle est faite dans Forms/Servlets et dans les services. |
| @ApplicationPath | Déclare la racine d’une application JAX-RS. | RestApplication expose les ressources sous `/api`. |
| @EJB | Injection de référence EJB. | Pas employée directement ici; le code utilise @Inject. |

### Lire la syntaxe d’une méthode du projet

Dans AppointmentService, le patron est de cette forme :

    @Inject
    private DoctorRepository doctorRepository;

    @Transactional
    public BookingConfirmation book(Actor actor, AppointmentRequest request) {
        // les vérifications, le verrou et l'enregistrement sont dans la méthode
    }

La première annotation demande au conteneur de fournir le repository. La seconde déclare une transaction autour de l’opération métier. Les paramètres sont les données nécessaires à une réservation; le type de retour indique ce que le Servlet peut ensuite afficher. Le Servlet ne construit pas lui-même DoctorRepository.

Dans un repository, les paramètres JPQL sont liés sans concaténer une valeur reçue du navigateur :

    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    SELECT COUNT(a) FROM Appointment a
    WHERE a.doctor.id = :doctorId
      AND a.startTime < :requestedEnd
      AND a.endTime > :requestedStart

    query.setParameter("doctorId", doctorId);
    query.setParameter("requestedEnd", requestedEnd);
    query.setParameter("requestedStart", requestedStart);

Le deux-points nomme un paramètre de requête. setParameter associe ce nom à une valeur typée. Cela évite de fabriquer le texte de la requête en collant directement l’entrée utilisateur.

Pour renvoyer le formulaire au navigateur, la Servlet utilise deux appels différents :

    request.getRequestDispatcher("/WEB-INF/views/book.jsp").forward(request, response);
    response.sendRedirect(request.getContextPath() + "/book/done");

Le premier garde la même requête et transmet ses attributs à la JSP. Le deuxième demande au navigateur une nouvelle requête à l’URL indiquée. Le premier convient à l’affichage/erreur; le deuxième clôt un POST réussi.

Un formulaire POST inclut un champ caché vérifié par CsrfFilter :

    <input type="hidden" name="_csrf" value="valeur-fournie-par-la-servlet">

La valeur réelle est générée par CsrfTokens; la JSP ne crée pas elle-même le secret.

### Pourquoi AppointmentService est CDI et non @Stateless

AppointmentService est actuellement @ApplicationScoped CDI, avec ses frontières de transaction déclarées sur les méthodes via Jakarta Transactions @Transactional. Ce choix garde ce service dans le modèle CDI choisi pour les opérations métier. Ce n’est pas parce qu’un EJB ne pourrait pas participer à une transaction.

R3 demande aussi au moins un service EJB @Stateless; cette exigence est déjà remplie par AuthService, DoctorService et SlotService. Le choix de portée et l’annotation réellement présente doivent être expliqués tels quels au professeur.

## 8. Carte des dossiers et inventaire des fichiers

Dans les tables ci-dessous, les chemins des packages de production sont relatifs à src/main/java/tn/clinic; les chemins de vues sont relatifs à src/main/webapp; les chemins de ressources de production sont relatifs à src/main/resources; les chemins de tests Java sont relatifs à src/test/java. Les chemins de configuration de test précisent src/test/resources; docs et fichiers racine sont relatifs au dépôt.

### 8.1 Dossiers principaux

| Dossier | Mission générale |
|---|---|
| src/main/java/tn/clinic/domain | Objets valeur et records qui transportent des données métier; pas d’EntityManager. |
| src/main/java/tn/clinic/model | Entités JPA et enums persistés. |
| src/main/java/tn/clinic/repository | Lecture/écriture JPA, EntityManager et requêtes JPQL. |
| src/main/java/tn/clinic/service | Règles métier, autorisation réutilisable et opérations transactionnelles. |
| src/main/java/tn/clinic/service/exception | Erreurs métier typées produites par les services. |
| src/main/java/tn/clinic/security | Actor de session et outils de mot de passe. |
| src/main/java/tn/clinic/web/filter | Contrôles qui précèdent le traitement d’une requête. |
| src/main/java/tn/clinic/web/servlet | Adaptation HTTP vers les services et choix des JSP/redirects. |
| src/main/java/tn/clinic/web/util | Petits outils Web partagés par plusieurs Servlets. |
| src/main/webapp/WEB-INF | Configuration Web; ses vues ne sont pas appelables directement par URL. |
| src/main/webapp/WEB-INF/views | Pages JSP; sous-dossiers layout, doctor, reception et error. |
| src/main/resources | Réglages de l’application et configuration de persistance du WAR. |
| src/test/java et src/test/resources | Tests automatisés et unité de persistance H2 isolée des ressources WildFly. |
| docs | README complémentaires : conception, ERD, sécurité et explications. |
| target | Résultat généré par Maven (classes, rapports et WAR); ne pas modifier à la main ni commiter. |

### 8.2 Objets métier et données

| Fichier | Mission |
|---|---|
| domain/TimeRange.java | Vérifie la validité d’un intervalle; calcule overlap, contenance et durée. |
| domain/AppointmentRequest.java | Transporte au service la demande de réservation et les coordonnées patient. |
| domain/AvailableSlot.java | Résumé d’un créneau calculé et proposé à l’écran. |
| domain/AvailabilityPeriod.java | Résumé d’une période de disponibilité à présenter. |
| domain/BookingConfirmation.java | Valeurs à montrer après réservation, dont code d’annulation. |
| domain/DoctorSummary.java | Données publiques non sensibles d’un médecin. |
| domain/ReceptionFollowUp.java | Ligne de tableau pour un rendez-vous nécessitant une action de réception. |
| domain/ScheduleEntry.java | Ligne de planning construite avant la fin de la transaction. |
| domain/StaffUserSummary.java | Résumé de compte sans hash de mot de passe. |
| model/User.java | Compte staff : email, hash, nom, rôle et activation. Le patient anonyme n’est pas un User. |
| model/Specialty.java | Spécialité médicale, réutilisée par des médecins. |
| model/Doctor.java | Profil du médecin lié à son compte, sa spécialité et la durée de consultation. |
| model/AvailabilitySlot.java | Période pendant laquelle un médecin prend de nouveaux rendez-vous. |
| model/Appointment.java | Rendez-vous, coordonnées du patient, code secret, statut et flag réception. |
| model/Role.java | Enum des rôles DOCTOR et RECEPTION. |
| model/AppointmentStatus.java | Enum à 4 états : `BOOKED`, `RECEPTION_ACTION_REQUIRED`, `RESCHEDULED`, `CANCELLED`. Seuls les `BOOKED` bloquent un horaire et figurent au planning actif. |

Les classes entités ont aussi les constructeurs et accesseurs nécessaires à JPA et aux services. Les commentaires au-dessus de leurs propriétés/méthodes indiquent le sens des relations et des valeurs; les accesseurs JavaBean n’embarquent pas la logique métier.

### 8.3 Dépôts d’accès aux données

| Fichier | Mission principale |
|---|---|
| repository/DoctorRepository.java | Trouver les médecins, lier profil et compte, sélectionner les médecins actifs et prendre le verrou Doctor. |
| repository/AppointmentRepository.java | Persister et trouver un rendez-vous, compter les overlaps BOOKED, charger planning/follow-ups. |
| repository/AvailabilitySlotRepository.java | Ajouter/supprimer/lire les périodes, vérifier chevauchement et couverture complète. |
| repository/UserRepository.java | Rechercher un compte par email/ID, enregistrer un compte et lister le staff. |
| repository/SpecialtyRepository.java | Rechercher, créer et lister les spécialités. |

#### Méthode par méthode : qui appelle le repository et ce qu’il reçoit

| Repository / méthode | Accès aux données | Appelant principal | Résultat et raison |
|---|---|---|---|
| `DoctorRepository.save(doctor)` | `EntityManager.persist(doctor)`. | `UserService.createDoctor()`, `DataSeeder`. | Enregistre le nouveau profil après la création du compte. |
| `DoctorRepository.findById(id)` | Recherche JPA par clé primaire; aucune chaîne JPQL. | `AppointmentService`, `AvailabilityService`, `SlotService`, `DoctorService`. | Entité gérée ou `null`; permet ensuite une validation métier ou un résumé. |
| `DoctorRepository.findByUserId(userId)` | JPQL `d.user.id = :userId`. | `AvailabilityService`, `AppointmentService`, `UserService`. | Profil lié au compte connecté; sert au contrôle de propriété et à l’administration. |
| `DoctorRepository.findByIdForUpdate(id, timeout)` | `EntityManager.find(..., PESSIMISTIC_WRITE, ...)`, délai via hint JPA. | `AppointmentService.book()`, changements de disponibilités, désactivation du compte médecin. | Entité Doctor verrouillée jusqu’à la fin de la transaction; sérialise les écritures liées à ce médecin. |
| `DoctorRepository.findAll()` | JPQL avec `JOIN FETCH` du compte et de la spécialité, tri par nom. | `DoctorService.findAll()`. | Liste de profils avec leurs associations d’affichage déjà chargées. |
| `DoctorRepository.findAllActive()` | Même projection, avec condition `d.user.active = true`. | `DoctorService.findPublicDoctors()`. | Seulement les médecins actifs proposés aux patients et à la réception. |
| `AppointmentRepository.save(appointment)` | `EntityManager.persist(appointment)`. | `AppointmentService.book()`. | Enregistre une nouvelle réservation après validation, verrou et contrôle d’overlap. |
| `AppointmentRepository.findById(id)` | Recherche JPA par clé primaire. | Disponible comme primitive du dépôt et pour les tests; le flux patient utilise plutôt le code secret. | Entité gérée ou `null`. |
| `AppointmentRepository.findByCode(code)` | JPQL `a.code = :code`. | `AppointmentService.cancel()`, `nextUnusedCode()`. | Retrouve une annulation par secret ou vérifie que le code créé n’existe pas déjà. |
| `AppointmentRepository.countOverlapping(doctorId, start, end)` | JPQL `BOOKED` avec `a.startTime < :requestedEnd` et `a.endTime > :requestedStart`. | `AppointmentService.book()`. | Nombre de rendez-vous qui occupent une partie de l’intervalle; un nombre supérieur à zéro provoque `OverlapException`. |
| `AppointmentRepository.findActiveByDoctorAndDay(...)` | JPQL `BOOKED` et chevauchement avec la journée demandée, tri par début. | `SlotService.findOpenSlots()`, `AppointmentService.scheduleFor()`. | Rendez-vous actifs pour exclure les créneaux occupés ou préparer le planning. |
| `AppointmentRepository.findFutureForAvailabilityCheck(id, now)` | JPQL sur `BOOKED` et `RECEPTION_ACTION_REQUIRED` futurs, `JOIN FETCH` du médecin et de son compte. | `AvailabilityService.recalculateFutureFlags()`. | Rendez-vous à basculer vers `RECEPTION_ACTION_REQUIRED` ou restaurer vers `BOOKED` après changement de disponibilité. |
| `AppointmentRepository.findReceptionFollowUps(now)` | JPQL `status = RECEPTION_ACTION_REQUIRED`, début futur; charge médecin/compte/spécialité. | `AppointmentService.receptionFollowUps()`. | Liste des conflits affichée au tableau de suivi de la réception. |
| `AvailabilitySlotRepository.save(slot)` | `EntityManager.persist(slot)`. | `AvailabilityService.addPeriod()`, `DataSeeder`. | Enregistre la plage après contrôles; le seeder évite aussi les doublons. |
| `AvailabilitySlotRepository.findById(id)` | Recherche JPA par clé primaire. | `AvailabilityService.removePeriod()`. | Période à vérifier puis à supprimer dans la transaction. |
| `AvailabilitySlotRepository.delete(slot)` | `EntityManager.remove(slot)` sur une entité gérée. | `AvailabilityService.removePeriod()`. | Supprime la plage choisie; le service recalcule ensuite les suivis. |
| `AvailabilitySlotRepository.findByDoctorAndInterval(...)` | JPQL de chevauchement de plages avec paramètres `:doctorId`, `:intervalStart`, `:intervalEnd`. | `AvailabilityService`, `SlotService`. | Plages qui touchent l’intervalle/journée demandée, triées par heure. |
| `AvailabilitySlotRepository.existsCoveringInterval(...)` | JPQL compte une période qui commence avant/à `:requestedStart` et finit après/à `:requestedEnd`. | `AppointmentService.book()`, recalcul des flags. | Booléen : le rendez-vous entier tient-il dans une plage d’ouverture du médecin ? |
| `AvailabilitySlotRepository.existsExactForDoctor(...)` | JPQL compte médecin + début + fin identiques. | `DataSeeder.seedSlot()`. | Booléen de dédoublonnage pour rendre le seed répétable. |
| `UserRepository.save(user)` | `EntityManager.persist(user)`. | `UserService`, `DataSeeder`. | Enregistre un nouveau compte de personnel. |
| `UserRepository.findById(id)` | Recherche JPA par clé primaire. | `AppointmentService.book()`, `UserService`. | Compte géré, utilisé pour vérifier rôle/activation ou afficher des opérations staff. |
| `UserRepository.findAll()` | JPQL trié par rôle puis nom. | `UserService.listStaff()`. | Comptes convertis en résumés sans hash pour l’écran de réception. |
| `UserRepository.findByEmail(email)` | JPQL `u.email = :email`. | `AuthService`, `UserService`, `DataSeeder`. | Compte correspondant ou `null`; sert à login, unicité et seed idempotent. |
| `SpecialtyRepository.save(specialty)` | `EntityManager.persist(specialty)`. | `DataSeeder.ensureSpecialty()`. | Enregistre une spécialité de démonstration lorsque le seed ne la trouve pas. |
| `SpecialtyRepository.findById(id)` | Recherche JPA par clé primaire. | `UserService.createDoctor()`. | Spécialité à rattacher au profil du nouveau médecin. |
| `SpecialtyRepository.findAll()` | JPQL trié par `name`. | `UserService.listSpecialties()`. | Choix à afficher dans le formulaire de création médecin. |
| `SpecialtyRepository.findByName(name)` | JPQL `s.name = :name`. | `DataSeeder.ensureSpecialty()`. | Retrouve une spécialité du seed ou renvoie `null` pour la créer. |

Toutes les requêtes métier JPQL utilisent des paramètres nommés; aucune valeur reçue d’un formulaire n’est collée au texte JPQL. Les repositories connaissent `EntityManager` et les entités; les règles d’autorisation, le cutoff patient, le choix de statut et le message d’erreur restent dans les services.

### 8.4 Services et exceptions

| Fichier | Mission et fonctions utilisées |
|---|---|
| service/AppointmentService.java | book() valide, verrouille, vérifie disponibilité/overlap et enregistre; cancel() applique le cutoff patient; cancelForReception() autorise la réception; scheduleFor() vérifie la propriété; receptionFollowUps() prépare les suivis. |
| service/AvailabilityService.java | periodsFor() lit les périodes autorisées; addPeriod()/removePeriod() appliquent la règle de changement; refreshFutureFlagsForDoctor() recalcule les suivis après désactivation. |
| service/SlotService.java | findOpenSlots() fabrique la liste des candidats libres pour une date. |
| service/AuthService.java | Cherche un compte actif, normalise l’email et vérifie BCrypt. |
| service/DoctorService.java | Fournit les données de médecin; findPublicDoctors() renvoie seulement les profils actifs sous forme de résumés. |
| service/UserService.java | Liste, crée et active/désactive les comptes staff; garde les contrôles de rôle dans le service. |
| service/AuthorizationService.java | Centralise authentification requise, rôle requis, propriétaire et sélection du médecin. |
| service/BookingDraft.java | Brouillon temporaire du parcours de réservation, une instance par session Web. |
| service/ClinicConfig.java | Zone Africa/Tunis, Clock courante et délai du verrou. |
| service/CodeGenerator.java | Produit un code secret de 20 caractères avec SecureRandom; ce n’est pas la clé primaire. |
| service/DataSeeder.java | @Singleton/@Startup qui prépare les données démo si clinic.seed.enabled est vrai. |
| service/exception/BusinessException.java | Classe mère des erreurs attendues que la couche Web traduit sans exposer une trace interne. |
| service/exception/AuthenticationRequiredException.java | Appel protégé sans Actor. |
| service/exception/ForbiddenOperationException.java | Rôle insuffisant ou fiche appartenant à quelqu’un d’autre. |
| service/exception/ResourceNotFoundException.java | Médecin, compte, période ou rendez-vous absent. |
| service/exception/InvalidTimeRangeException.java | Heure ou intervalle invalide. |
| service/exception/OverlapException.java | Un rendez-vous actif croise la période demandée. |
| service/exception/OutsideAvailabilityException.java | Le rendez-vous complet ne tient pas dans une période de disponibilité. |
| service/exception/AvailabilityConflictException.java | Deux périodes déclarées se chevauchent. |
| service/exception/LockTimeoutException.java | Le verrou n’a pas pu être obtenu dans le délai prévu. |
| service/exception/CancellationWindowClosedException.java | La limite d’annulation en ligne du patient est passée. |
| service/exception/UserConflictException.java | Email déjà présent ou invariant de compte en conflit. |

### 8.5 Identité et sécurité

| Fichier | Mission |
|---|---|
| security/Actor.java | Identité minimale et immuable stockée en session : userId, email, rôle. |
| security/PasswordHasher.java | Hash et vérification BCrypt; le mot de passe clair n’est pas stocké. |
| web/filter/EncodingFilter.java | Fixe UTF-8 pour que formulaires et réponses interprètent correctement les caractères. |
| web/filter/SecurityFilter.java | Première barrière Web pour /doctor/* et /reception/*; vérifie Actor actif et rôle. |
| web/filter/CsrfFilter.java | Refuse les POST dont _csrf ne correspond pas au secret session. |
| web/filter/RestSecurityFilter.java | Barrière JAX-RS : vérifie l’acteur de session actif, le transmet au service pour les appels authentifiés et exige cette identité pour les plannings protégés. Vérifié par tests et smoke test HTTP WildFly/RESTEasy. |
| docs/security.md | Situe contrôles présents, responsabilités et limites sécurité. |

### 8.6 API REST et DTO JSON

| Fichier | Mission |
|---|---|
| rest/RestApplication.java | Monte JAX-RS sous `/api` et enregistre explicitement ressources, filtre et mapper d’erreurs. |
| rest/DoctorResource.java | Routes publiques médecins/créneaux et route de planning protégée; délègue à DoctorService, SlotService et AppointmentService. Constructeur public sans argument + injection de champs : RESTEasy peut créer la ressource, puis CDI injecte les services. |
| rest/AppointmentResource.java | Reçoit le JSON de réservation, récupère l’acteur facultatif du SecurityContext et appelle AppointmentService; DELETE annule par code. Utilise le même constructeur sans argument/injection pour respecter la création JAX-RS par WildFly. |
| rest/CsrfResource.java | Crée ou retourne un jeton CSRF lié à la session pour les clients JSON. |
| rest/ApiExceptionMapper.java | Convertit erreurs de validation, sécurité, métier et serveur en réponses JSON et HTTP contrôlées. |
| rest/dto/AppointmentRequestDto.java | Vérifie les champs JSON puis les convertit en AppointmentRequest; il ne contient pas de logique JPA. |
| rest/dto/AppointmentResponseDto.java | Reçu sûr après réservation, qui ne révèle que le code, le médecin, l’heure et l’état. |
| rest/dto/DoctorDto.java et SlotDto.java | Projections publiques limitées aux informations nécessaires aux clients. |
| rest/dto/ScheduleItemDto.java | Projection du planning du personnel, construite à partir d’un ScheduleEntry autorisé. |
| rest/dto/ErrorResponseDto.java et CsrfTokenDto.java | Formes JSON communes des erreurs et du jeton de session. |
| rest/security/ActorPrincipal.java | Adapte l’Actor métier au type `Principal` attendu par JAX-RS. |
| test/java/tn/clinic/rest/RestApiHttpIntegrationTest.java | Envoie des requêtes HTTP réelles sur Jersey/Grizzly local, avec les services remplacés pour isoler la couche HTTP. |
| test/java/tn/clinic/rest/AppointmentResourceTest.java | Vérifie qu’un acteur réception est transmis à AppointmentService depuis le resource. |

Les requêtes REST et Web convergent vers AppointmentService/SlotService/DoctorService. Elles partagent donc la validation et les règles de réservation. Voir [le contrat REST complet](../docs/api.md).

### 8.7 Servlets et outils Web

| Fichier | Mission |
|---|---|
| web/servlet/DoctorListServlet.java | Route /doctors, charge et affiche les résumés médecins publics. |
| web/servlet/SlotListServlet.java | Route /slots, valide médecin/date et montre AvailableSlot. |
| web/servlet/BookingServlet.java | Route /book, initialise le brouillon au GET, appelle book() au POST et applique PRG. |
| web/servlet/BookingDoneServlet.java | Route /book/done, consomme le flash de confirmation. |
| web/servlet/CancelServlet.java | Routes /cancel et /reception/cancel; appelle le bon cas d’annulation. |
| web/servlet/CancelDoneServlet.java | Route /cancel/done, consomme le flash de résultat. |
| web/servlet/AvailabilityServlet.java | Routes médecin/réception pour consulter ou modifier une disponibilité. |
| web/servlet/ScheduleServlet.java | Routes médecin/réception pour lire le planning autorisé. |
| web/servlet/ReceptionHomeServlet.java | Affiche les rendez-vous future à traiter par la réception. |
| web/servlet/UserAdminServlet.java | Création et activation/désactivation des comptes staff. |
| web/servlet/LoginServlet.java | GET du formulaire puis POST authentification, nouvelle session et redirect. |
| web/servlet/LogoutServlet.java | Invalide toute la session via session.invalidate(). |
| web/servlet/PingServlet.java | Réponse texte de liveness pour vérifier le contexte déployé. |
| web/util/CsrfTokens.java | Crée, renouvelle et compare les secrets CSRF. |
| web/util/Flash.java | Transporte une donnée une seule fois entre POST et GET. |
| web/util/Forms.java | Lit des champs et convertit les erreurs de format en messages de formulaire. |
| web/util/WebErrors.java | Traduit des exceptions en status HTTP et message sûr. |
| web/util/DemoSettings.java | Lit la propriété filtrée qui décide si l’écran login montre les comptes de démonstration. |

### 8.8 Vues, configuration, tests et documentation

| Fichier ou groupe | Mission |
|---|---|
| WEB-INF/views/login.jsp | Formulaire de connexion; comptes démo visibles uniquement si la propriété dev le permet. |
| WEB-INF/views/doctors.jsp | Annuaire public des médecins. |
| WEB-INF/views/slots.jsp | Créneaux calculés pour un médecin/date. |
| WEB-INF/views/book.jsp et book-done.jsp | Saisie et confirmation de réservation. |
| WEB-INF/views/cancel.jsp et cancel-done.jsp | Saisie du code et résultat d’annulation. |
| WEB-INF/views/doctor/availability.jsp | Formulaire et liste des périodes médecin/réception. |
| WEB-INF/views/doctor/schedule.jsp | Planning autorisé médecin/réception. |
| WEB-INF/views/reception/home.jsp, reschedule.jsp | Tableau de bord des conflits `RECEPTION_ACTION_REQUIRED` et workflow atomique de replanification. |
| WEB-INF/views/reception/users.jsp | Formulaires dédiés `Create Doctor Account` / `Create Reception Account`, listes séparées et activation. |
| WEB-INF/views/layout/header.jspf, footer.jspf | Navigation isolée par rôle (aucun menu patient affiché aux rôles `DOCTOR`/`RECEPTION`) et formulaire `/logout` CSRF. |
| WEB-INF/views/error/403.jsp, 404.jsp, 500.jsp | Pages d’erreur contrôlées sans stack trace publique. |
| WEB-INF/web.xml | Ordre des filtres, timeout et cookies de session, page d’accueil et pages d’erreur. |
| WEB-INF/beans.xml | Active la découverte CDI dans l’application WAR. |
| resources/META-INF/persistence.xml | Configure l’unité de persistance du WAR et sa datasource JNDI. |
| resources/clinic.properties | Propriétés filtrées pour profils dev/prod, seed et affichage démo. |
| src/test/resources/META-INF/persistence.xml | Unité JPA de test locale H2, distincte de WildFly ExampleDS. |
| tn/clinic/domain/TimeRangeTest.java | Cas limites d’intervalle. |
| tn/clinic/repository/AppointmentRepositoryIntegrationTest.java | Exécute les requêtes et contraintes JPA des rendez-vous sur H2. |
| tn/clinic/repository/AvailabilitySlotRepositoryIntegrationTest.java | Vérifie les requêtes des périodes de disponibilité sur H2. |
| tn/clinic/repository/DoctorRepositoryIntegrationTest.java | Vérifie les recherches et le verrou du médecin sur H2. |
| tn/clinic/repository/OverlapQueryTest.java | Vérifie la requête JPQL de chevauchement sur H2. |
| tn/clinic/repository/UserAndSpecialtyRepositoryIntegrationTest.java | Vérifie les opérations des repositories compte/spécialité sur H2. |
| tn/clinic/repository/ConcurrentBookingTest.java | Vérifie deux transactions de réservation concurrentes avec le verrou. |
| tn/clinic/repository/JpaRepositoryIntegrationTestSupport.java | Prépare EntityManager et transactions communes aux tests de dépôts. |
| tn/clinic/service/AppointmentServiceTest.java | Mockito isole les dépendances du service de réservation. |
| tn/clinic/service/SlotServiceTest.java | Mockito vérifie les créneaux passés et occupés. |
| tn/clinic/service/AvailabilityServiceTest.java | Vérifie conflit de plages et conservation/flag d’un rendez-vous BOOKED. |
| tn/clinic/rest/RestApiHttpIntegrationTest.java | Envoie de vraies requêtes HTTP locales aux ressources JAX-RS; les services sont simulés. Onze cas vérifient routes, erreurs, validation, JSON et délégation. |
| tn/clinic/rest/AppointmentResourceTest.java | Vérifie le passage de l’acteur réception à la couche métier par le resource de réservation. |
| tn/clinic/web/filter/RestSecurityFilterTest.java | Vérifie le refus 401 et le transfert de l’Actor au SecurityContext JAX-RS. |
| tn/clinic/web/filter/CsrfFilterTest.java | Vérifie token de session, header REST, paramètre formulaire et refus des écritures sans token. |
| tn/clinic/service/AuthorizationServiceTest.java | Vérifie rôle, acteur et propriété médecin. |
| tn/clinic/service/UserServiceTest.java | Mockito isole la création de compte, normalisation d’email, désactivation et garde-fous du rôle réception. |
| tn/clinic/service/AuthServiceTest.java | Vérifie les règles d’authentification. |
| tn/clinic/service/DataSeederIntegrationTest.java | Vérifie la préparation répétable des données H2. |
| tn/clinic/security/PasswordHasherTest.java | Vérifie hash BCrypt et correspondance du mot de passe. |
| docs/ETAPES_1_2.md | Explication des fondations, avec statuts historiques clairement indiqués et le contexte préparatoire local 0. |
| docs/ETAPES_3_4_5.md | Présent document : explication des étapes 3–5 et Q/R. |
| .gitignore | Exclut sorties Maven, fichiers IDE, bases locales, logs et secrets du dépôt. |
| docs/erd.md | Schéma et relations persistées. |
| docs/design-note.md | Décisions de conception, dont le suivi des rendez-vous affectés. |
| docs/security.md | Carte des contrôles de sécurité présents et des vérifications runtime restantes. |
| docs/api.md | Routes, JSON, CSRF, erreurs, flux et limites de vérification REST. |
| docs/dev-logging.cli | Configuration de logs bind JPQL à activer en développement seulement. |
| README.md, PRODUCTION_CHECKLIST.md, AI_USAGE.md | Instructions d’usage, éléments restant à vérifier et déclaration d’assistance IA. |
| pom.xml | Dépendances, compilateur Java release 21, packaging WAR et profils Maven. |

Depuis l’écriture historique de cette section, `src/main/resources/db/schema-postgres.sql`, les tests PostgreSQL de schéma/JPQL et de concurrence ont été ajoutés. Les deux tests passent sur PostgreSQL 17.9 jetable; le pilote, `ClinicDS`, Hibernate `validate` et la WAR `prod` ont aussi fonctionné dans un WildFly 42 isolé. La base cible durable, ses secrets et le serveur de production restent à configurer.

## 9. Technologies et outils

| Outil / terme | Mission ici |
|---|---|
| Java 21 (release) | Version de langage ciblée par la compilation. |
| Jakarta EE 11 | Fournit les API standard CDI, EJB, transactions, Servlet, JPA et JAX-RS. L’API est en portée provided; WildFly fournit son implémentation au runtime. |
| Maven | Compile, filtre les propriétés dev/prod, exécute les tests et construit le WAR. |
| WildFly / Undertow | Serveur qui héberge le WAR, reçoit HTTP, démarre CDI/EJB/JPA et fournit les ressources JNDI. |
| CDI | Création/injection des beans et gestion de scopes comme ApplicationScoped/SessionScoped. |
| EJB | Conteneur des beans Stateless et Singleton présents; gère cycle de vie et services EJB. |
| Jakarta Transactions | Transaction métier explicite avec @Transactional ou attribut EJB approprié. |
| JPA | Contrat de persistance objet-relationnel : entités, EntityManager, relations et requêtes. |
| Hibernate | Fournisseur JPA configuré dans ce projet. |
| JPQL | Requête sur classes/propriétés d’entités; paramètres nommés plutôt que concaténation de texte utilisateur. |
| H2 | Base mémoire des tests d’intégration; ne représente pas le datasource du serveur ni PostgreSQL. |
| JUnit 5 | Organisation et assertions des tests Java. |
| Mockito | Remplacement de dépendances par des simulations dans AppointmentServiceTest. |
| BCrypt / jBCrypt | Hash de mot de passe et vérification du hash. Le projet utilise un coût 12, supérieur au minimum 10 demandé par le guide. |
| Servlet / JSP | Traitement HTTP Java et rendu HTML côté serveur. |
| JAX-RS | API Jakarta qui déclare les routes REST, transforme JSON et construit les réponses HTTP. |
| DTO REST | Objet de transport JSON limité aux champs prévus; l’API ne sérialise pas les entités JPA. |
| Jersey / Grizzly | Implémentation JAX-RS et serveur HTTP local utilisés uniquement par le test d’intégration; WildFly fournit RESTEasy au déploiement. |
| JSTL / EL | Balises et expressions de présentation sans scriptlets Java. |
| SecureRandom | Génération du code d’annulation difficile à deviner. |
| Clock | Source de temps injectable pour les décisions futures/passées reproductibles. |
| MessageDigest.isEqual | Comparaison du token CSRF sans comparaison simple caractère par caractère. |
| IntelliJ / éditeur | Ouvre le projet; ne remplace pas le serveur Jakarta EE pour exécuter les classes Web. |

## 10. État des critères R1 à R12 du professeur

R1–R12 sont les critères d’évaluation du sujet du professeur; ce ne sont pas les étapes locales.

| Critère | État réel de ce dépôt | Preuve et limite |
|---|---|---|
| **R1 — Plateforme/build** | Packaging et smoke runtime local vérifiés; checkout propre final à refaire. | Au contrôle Step 9, `mvn clean package` (`dev`) et `mvn -Pprod clean package` ont passé avec 90 tests chacun lorsque les deux tests PostgreSQL étaient activés; la WAR `prod` a démarré sous WildFly 42/JDK 25. Le niveau de langage est release 21. |
| **R2 — Web** | Implémenté; le parcours patient Web de réservation/annulation et des routes staff sont vérifiés en HTTP; parcours visuel complet à faire. | Le client HTTP a lu les pages médecins/créneaux, envoyé le formulaire JSP avec son token CSRF, récupéré le code de confirmation et annulé la réservation. Servlets, JSP sous WEB-INF, JSTL/EL, filtres et redirects après POST sont présents. Tous les écrans n'ont pas été parcourus visuellement. |
| **R3 — EJB/CDI/transactions** | Implémenté. | Beans Stateless, BookingDraft SessionScoped, ClinicConfig/DataSeeder Singleton, injections et méthodes service Transactional sont décrits au §7. |
| **R4 — Persistance** | Implémenté et testé sur H2 et PostgreSQL. | Cinq entités, relations, EntityManager dans les repositories, JPQL à paramètres nommés. `PostgreSqlSchemaIntegrationTest` passe 1/1 sur PostgreSQL 17.9; la WAR `prod` démarre également avec Hibernate `validate` sur ce schéma. |
| **R5 — REST** | Implémenté et vérifié par Jersey/Grizzly et WildFly RESTEasy. | JAX-RS resources, application `/api`, DTOs, docs/api.md, réponses JSON et tests HTTP. Smoke WildFly sur PostgreSQL : lecture publique 200, CSRF 200/403, login compte absent 401 et slot médecin absent 404. Login valide/logout, booking et cancellation ne sont pas tous exercés sur la WAR prod faute de compte staff. |
| **R6 — Sécurité** | Implémenté; contrôles API/session/CSRF et rôles smoke-testés sur WildFly. | Médecin voit son planning mais reçoit 403 pour un autre médecin; rôle médecin ne peut pas réserver; requête sans CSRF est refusée; patient et réception peuvent réserver selon leurs règles. Le parcours visuel complet reste à vérifier. |
| **R7 — Validation/erreurs** | Implémenté en code; tests HTTP ajoutés. | DTO vérifie les champs, le mapper rend des enveloppes JSON, les pages Web traitent les erreurs; cas principaux couverts localement. |
| **R8 — Tests** | Vérifié en local; environnement JDK final non vérifié. | `mvn clean test`, `mvn clean package` et `mvn -Pprod clean package` ont passé chacun avec 90 tests, 0 échec/erreur/skip quand la base PostgreSQL opt-in était activée. Sans URL PostgreSQL, 2 tests sont ignorés. La suite comprend Mockito, H2, concurrence H2/PostgreSQL, REST HTTP, sécurité et CSRF. |
| **R9 — Configuration** | Profil et intégration locale vérifiés; préparation de production durable partielle. | `dev` utilise H2 `ExampleDS`; `prod` pointe vers `ClinicDS`/`validate`. Un driver et datasource ont été configurés puis testés dans WildFly isolé; les secrets et paramètres du serveur cible restent externes. |
| **R10 — Déploiement** | WAR `prod` déployée localement sur WildFly/PostgreSQL, pas sur le serveur de production durable. | WildFly 42/JDK 25 a démarré la WAR prod avec PostgreSQL 17.9 et `ClinicDS`; XNIO/NIO et JPA ont démarré. HTTPS et environnement permanent ne sont pas vérifiés. |
| **R11 — Git** | Partiel : règles d’exclusion correctes, mais le workspace contient encore les modifications de cette session non commitées. | `.gitignore` exclut build/IDE/secrets et `target/` n’est pas suivi par Git. Les changements source/docs sont staged, modifiés ou nouveaux; aucun commit n’a été créé afin de préserver l’index et l’historique existants. |
| **R12 — Documentation** | Partiel : les guides techniques et l’état des preuves sont alignés; le devoir de conception demande encore une révision personnelle. | README, ERD, sécurité, checklist, AI_USAGE, explications 0–2/3–5 et docs/api.md décrivent l’implémentation; la note de conception d’une page doit être condensée/validée dans les mots de l’étudiante. |

### Classification des étapes locales

| Étape locale | Résultat | Preuve actuelle | Point à finir ou à signaler au professeur |
|---|---|---|---|
| **Étape 3 — règles métier** | **Vérifié sur H2 et runtime WildFly `dev`.** | `AppointmentService` applique la transaction, le verrou pessimiste, la disponibilité, la détection d’overlap et `rescheduleForReception()`; `AvailabilityService.recalculateFutureFlags()` bascule immédiatement les réservations découvertes de `BOOKED` vers `RECEPTION_ACTION_REQUIRED`; `ConcurrentBookingTest` et `PostgreSqlConcurrentBookingTest` (opt-in) prouvent la protection concurrente. | En cas de suppression d’une disponibilité, le rendez-vous affecté passe en `RECEPTION_ACTION_REQUIRED` (et quitte les plannings/créneaux actifs) jusqu’à annulation ou replanification (`RESCHEDULED` + nouveau `BOOKED`) par la réception. La base PostgreSQL durable du serveur final reste externe (`CLINIC_PG_URL`). |
| **Étape 4 — Web** | **PARTIAL : le parcours patient fonctionne par HTTP; la vérification visuelle exhaustive manque.** | Sur WildFly, le client avec cookie a suivi médecins → créneaux → formulaire → POST CSRF → code → formulaire d’annulation → résultat. Les redirects et pages JSP ont répondu correctement. | Inspecter visuellement les vues dans un navigateur et parcourir aussi les formulaires de disponibilités, comptes et erreurs. Le flux patient testé couvre le parcours critique, mais ne remplace pas ce contrôle d’interface. |
| **Étape 5 — sécurité** | **PASS pour les contrôles applicatifs testés; PARTIAL pour la préparation production.** | Login/session, rôles/propriété, 401/403, refus CSRF et formulaires Web ont été testés; la WAR prod vérifie aussi les réponses REST 403 et 401 sur WildFly/PostgreSQL. BCrypt est utilisé; `AuthResourceTest` vérifie l’invalidation au logout. | HTTPS/TLS, cookie `Secure` depuis un vrai client HTTPS, secrets externes, limitation des tentatives, login valide/logout REST HTTP et vérification visuelle restent à vérifier. |

## 11. Tests : ce qui est démontré et ce qui ne l’est pas

| Vérification | Résultat obtenu | Ce que cela prouve | Ce que cela ne prouve pas |
|---|---|---|---|
| `mvn clean package` | BUILD SUCCESS; 90 tests exécutés, 0 échec/erreur/skip avec PostgreSQL opt-in; WAR créée. | Compilation release 21 et packaging de la configuration dev. | Les tests PostgreSQL sont ignorés si `CLINIC_PG_URL` n’est pas fourni. |
| `mvn -Pprod clean package` | BUILD SUCCESS; 90 tests exécutés, 0 échec/erreur/skip avec PostgreSQL opt-in; WAR créée. | Le profil filtre `ClinicDS`, désactive le seed et active le cookie `Secure`; cela valide le packaging du profil. | Ce build seul ne prouve ni le serveur permanent ni HTTPS. |
| WildFly 42 HTTP smoke — dev précédent | WAR dev démarrée sous JDK 25; parcours Web patient/staff ciblés réussis. | Vérifie H2/JPA, RESTEasy, session/CSRF sur les routes exercées. | Inspection visuelle et JDK 21. |
| WildFly 42 HTTP smoke — prod courant | WAR prod démarrée sous JDK 25 sur PostgreSQL 17.9; JNDI/`validate` réussis; docteurs et CSRF 200, login sans CSRF 403, compte inconnu 401 et médecin absent 404. | Vérifie l’intégration réelle RESTEasy/JTA/JPA/PostgreSQL pour ces routes. | Compte actif absent : login valide/logout, booking/cancel prod, TLS, serveur permanent et concurrence PostgreSQL. |
| Patient Web booking smoke | `GET /doctors` → `GET /slots` → `GET /book` → POST avec `_csrf` → `/book/done` → `GET /cancel` → POST avec `_csrf` → `/cancel/done`; tout le flux a répondu 200 après les redirects. | Vérifie le rendu des JSP, la conservation du cookie de session, la liaison du token formulaire, le code secret, l'enregistrement et l'annulation via le même service. | La mise en page visuelle, tous les états d'erreur, les autres formulaires et le comportement multi-navigateur. |
| TimeRangeTest | 10 tests réussis. | Bornes, intervalle invalide, overlap et contenance. | JPA, transactions ou Web. |
| AppointmentServiceTest | Tests Mockito de règles service. | Décisions métier isolées des repositories simulés. | JPQL réellement exécuté. |
| RestApiHttpIntegrationTest | Requêtes HTTP locales vers les ressources JSON. | Routage, DTO, validation, statuts et délégation de ressource. | Auth/session dans WildFly, RESTEasy, JPA réel pour ces ressources, navigateur ou PostgreSQL. |
| RestSecurityFilterTest et CsrfFilterTest | Tests unitaires du filtre et token; complétés par HTTP WildFly. | Les tests vérifient les décisions isolées; WildFly smoke vérifie l'intégration runtime pour les routes/sessions ciblées. | Parcours visuel complet, routes non exercées, production ou PostgreSQL. |
| Tests de dépôts et OverlapQueryTest | Réussis sur H2; `PostgreSqlSchemaIntegrationTest` passe 1/1 sur PostgreSQL 17.9. | Hibernate a exécuté des requêtes réelles sur les deux moteurs et validé le schéma PostgreSQL ciblé. | La concurrence PostgreSQL ou un serveur durable. |
| ConcurrentBookingTest | Réussi avec le verrou; échec attendu quand le verrou a été temporairement retiré; succès après restauration. | Le verrou corrige le scénario concurrent testé sur H2. | Les différences de verrouillage PostgreSQL/WildFly. |
| Tests d’authentification/autorisation/BCrypt/seeder | Réussis dans leur périmètre. | Règles unitaires et opérations H2 testées. | Tests HTTP des filtres, des JSP et d’un serveur déployé. |

JDK 25 a affiché un avertissement Mockito au chargement dynamique de son agent; les tests se sont terminés sans échec. La suite Maven et le démarrage/déploiement WildFly sont des vérifications distinctes.

## 12. Questions et réponses pour comprendre et préparer le viva

Les questions répétées dans le texte fourni ont été fusionnées. La réponse indique le fait à retenir et renvoie à la section détaillée.

| Question | Réponse claire |
|---|---|
| Pourquoi AppointmentService.java n’est-il pas lançable avec le bouton Run ? | C’est un composant du WAR, pas une application avec main(). Construis le WAR avec Maven, démarre WildFly et déploie le WAR. Voir §2. |
| Pourquoi TimeRange est-il indépendant de JPA et de HTTP ? | Son calcul est une règle mathématique pure; il n’a besoin ni d’une base ni d’une requête Web. Il se teste rapidement et se réutilise dans service et SlotService. |
| Étape 3 signifie-t-elle que tout le projet est indépendant de la base ? | Non. AppointmentService appelle des repositories JPA. Seul TimeRange est volontairement isolé; l’étape 3 construit aussi des règles au-dessus de la persistance. |
| C’est quoi HTTP ? | Le protocole de requêtes/réponses du navigateur et du serveur. GET demande une page/donnée; POST envoie un formulaire qui peut modifier l’état. |
| C’est quoi JPA ? | L’API Java qui relie objets persistés, EntityManager, relations et requêtes à la base. Hibernate l’implémente ici. |
| Qu’est-ce qu’un overlap ? | Un chevauchement : deux intervalles partagent au moins une partie du temps. La condition stricte du §4.1 distingue chevauchement et simple jonction. |
| Pourquoi le premier rendez-vous finit-il exactement quand le suivant commence et cela reste autorisé ? | Avec les intervalles [start,end), la fin n’est pas incluse; la formule d’overlap utilise < et > stricts. |
| Pourquoi faire à la fois Model et DTO/record ? | Le model représente les lignes persistées; le DTO/record transporte seulement ce dont la page a besoin et évite d’exposer une entité JPA. |
| Un Servlet, une JSP et JPA, est-ce la même chose ? | Non. Servlet reçoit HTTP; JSP rend HTML; JPA persiste les objets. Le service coordonne leurs règles. |
| Quelle est la mission d’un Repository ? | Accéder aux données avec EntityManager/JPQL et renvoyer les résultats; il ne décide pas seul si la réservation est autorisée. |
| Pourquoi EntityManager est-il dans le Repository ? | Pour garder l’accès JPA à une seule couche et éviter requêtes et persistance dans les Servlets/JSP. |
| Pourquoi AppointmentRepository et AvailabilitySlotRepository sont séparés ? | Ils lisent deux types de données et portent des requêtes propres : réservations d’un côté, plages de disponibilité de l’autre. |
| Que fait AppointmentService.book() ? | Il valide, verrouille le médecin, vérifie disponibilité et chevauchement, crée le rendez-vous et renvoie une confirmation. Voir §4.2. |
| Que fait scheduleFor() ? | Il prépare les rendez-vous d’une journée seulement après contrôle du rôle et du médecin propriétaire; les résultats deviennent ScheduleEntry. |
| SlotService réserve-t-il lui-même le créneau ? | Non. Il calcule les candidats à afficher. book() refait les vérifications et seul lui enregistre sous transaction. |
| La durée du pas signifie-t-elle les heures où la clinique est fermée ? | Non. Elle correspond ici à consultationMinutes du médecin. Les plages AvailabilitySlot indiquent ses heures de disponibilité. |
| Que contient ClinicConfig ? | Zone Africa/Tunis, Clock et délai de verrou de 5 secondes; pas la durée de consultation. |
| C’est quoi Clock ? | Une source d’heure que le service peut recevoir/fixer en test, au lieu de dépendre directement de l’horloge réelle. |
| C’est quoi une transaction ? | Un groupe d’écritures traité comme une seule opération : tout est validé ensemble ou annulé ensemble si l’opération échoue. |
| Une transaction permet-elle à deux personnes de prendre le même rendez-vous ? | Non à elle seule. Le verrou médecin plus transaction sérialise les vérifications et écritures concurrentes. |
| Pourquoi book() et cancel() sont-ils transactionnels ? | Book doit garder verrou, lecture, contrôle et insertion ensemble; cancel doit modifier le statut de manière cohérente. |
| Qui démarre et termine la transaction ? | Le conteneur Jakarta Transactions à l’entrée/sortie de la méthode marquée @Transactional; le service ne fait pas manuellement begin/commit. |
| Que fait un rollback ? | Le gestionnaire annule les écritures non validées de cette transaction. Une erreur après un changement ne laisse donc pas une réservation à moitié créée. |
| La réservation se crée-t-elle automatiquement à l’affichage d’un créneau ? | Non. Le GET affiche une option. La réservation n’existe qu’après POST, revalidation et persist dans book(). |
| Quel est le verrou et quelle donnée protège-t-il ? | PESSIMISTIC_WRITE verrouille la ligne du médecin, ressource commune à tous les créneaux de ce médecin, jusqu’à la fin de la transaction. |
| Pourquoi verrouiller Doctor plutôt qu’un Appointment inexistant ? | Le rendez-vous n’existe pas encore; verrouiller sa ligne ne peut donc pas empêcher deux insertions. Le médecin fournit la ligne stable à sérialiser. |
| Que signifie findByIdForUpdate(id, timeout) ? | Charge le médecin par ID et demande à la base un verrou d’écriture avec une attente maximale. Ce n’est pas un UPDATE des propriétés du médecin. |
| À quoi sert le délai du verrou ? | À éviter une attente infinie; après 5 secondes sans verrou, l’application répond avec une erreur de conflit réessayable. |
| Pourquoi le test de concurrence est-il important ? | Une vérification seule peut réussir pour deux demandes simultanées. Le test prouve sur H2 qu’avec ce verrou une seule passe dans le scénario essayé. |
| Pourquoi cancel() est-il idempotent ? | Répéter une annulation déjà faite ne crée pas une nouvelle modification; le service la traite comme aucun changement. |
| À quoi sert BookingDraft ? | À retenir la sélection médecin/date/début et les champs patient entre plusieurs requêtes du même formulaire. Le brouillon n’est pas la réservation enregistrée. |
| Pourquoi BookingDraft est-il @SessionScoped et Serializable ? | Il doit être propre à un navigateur/session et conservable par le conteneur; Serializable est requis pour ce scope CDI passivé. |
| Quelle différence entre @Stateless et @Stateful ? | Stateless ne conserve pas une conversation utilisateur dans l’instance; Stateful peut conserver un état de conversation géré. Ce projet utilise Stateless et BookingDraft SessionScoped, pas Stateful. |
| Pourquoi avoir @Singleton ? | Une configuration partagée et l’initialiseur doivent être uniques au niveau application. ClinicConfig est immuable; DataSeeder démarre une fois. |
| Que fait @Startup ? | Il demande au conteneur de créer le singleton DataSeeder pendant le démarrage plutôt qu’au premier usage. |
| Pourquoi ne pas faire new AppointmentService() ? | Cela contournerait l’injection des repositories/config, les proxys CDI et les intercepteurs transactionnels. |
| Que signifie @Inject ? | Le conteneur fournit une instance gérée au lieu que le code fasse lui-même new et assemble les dépendances. |
| Quelle différence entre @Transactional et @TransactionAttribute(REQUIRED) ? | @Transactional est l’intercepteur Jakarta Transactions utilisé par les services; TransactionAttribute est l’annotation EJB et précise la propagation REQUIRED ici. |
| Pourquoi AppointmentService n’est-il pas @Stateless ? | Le choix actuel est CDI @ApplicationScoped avec Jakarta @Transactional; les Stateless requis par R3 existent dans AuthService, DoctorService et SlotService. Ce n’est pas une impossibilité technique des EJB. |
| Pourquoi ne pas uniquement cacher les liens dans la JSP ? | L’URL peut être appelée directement. Le serveur doit vérifier le rôle et la propriété dans les filtres et les services. |
| Quel est le travail du SecurityFilter ? | Première barrière des routes Web staff : cherche Actor actif et rôle requis, puis laisse le Servlet continuer ou redirige/refuse. |
| Quel est le travail d’AuthorizationService ? | Une règle réutilisable pour les rôles et le propriétaire de la fiche, appelée dans les services métier. |
| Que se passe-t-il si le médecin B demande l’ID du médecin A ? | Le service compare l’identité de l’acteur à la fiche et lance ForbiddenOperationException; la demande n’est pas autorisée. |
| Quand intervient la sécurité pendant le login ? | CSRF filtre le POST login; LoginServlet appelle AuthService/BCrypt; après succès il renouvelle session/token et crée Actor. Au prochain chemin staff, SecurityFilter contrôle l’accès. |
| CSRF, c’est quoi ? | Une demande forgée par un autre site qui tente d’utiliser la session active du navigateur pour faire un POST. |
| Quelle différence entre token de formulaire et token de session ? | Celui du formulaire est la copie envoyée dans le POST; celui de session est la référence secrète. CsrfFilter exige qu’ils correspondent. |
| CsrfTokens et CsrfFilter, font-ils la même chose ? | Non. CsrfTokens crée/renouvelle/compare le token; CsrfFilter l’exige pour les méthodes qui modifient l’état, y compris les POST Web et DELETE REST. |
| Pourquoi Web et REST ont-ils des filtres différents ? | Le navigateur Servlet et les ressources JAX-RS passent par des pipelines différents. Il faut une barrière sur chaque entrée. |
| Comment le planning REST est-il protégé ? | RestSecurityFilter valide l’Actor de session et le rend disponible dans SecurityContext; AppointmentService vérifie ensuite le rôle et le médecin propriétaire. Les tests unitaires et le smoke test HTTP WildFly ont confirmé le cas du médecin propriétaire (200) et le refus d’un autre médecin (403). |
| Pourquoi une API renvoie-t-elle des DTO plutôt que les entités JPA ? | Un DTO expose seulement les champs prévus, évite de divulguer les relations internes et empêche que le JSON dépende de proxies/lazy loading Hibernate. |
| Comment un patient annule-t-il via REST ? | Il envoie DELETE avec le code secret de confirmation et le token CSRF lié à sa session; AppointmentService applique le délai d’une heure. |
| Pourquoi la réservation peut-elle répondre 409 après un GET des créneaux ? | Un autre patient peut prendre l’intervalle entre le GET et le POST; book() reverifie après le verrou et renvoie conflit au lieu d’accepter un doublon. |
| Que teste Jersey/Grizzly ici ? | De vraies requêtes HTTP locales et le JSON des ressources avec services simulés. Ce n’est pas une preuve que WildFly/RESTEasy ou PostgreSQL démarrent. |
| Quand utiliser forward() ? | Quand le serveur doit rendre la JSP dans la même requête, par exemple afficher un formulaire ou réafficher ses erreurs. |
| Quand utiliser sendRedirect() ? | Après un POST réussi, pour demander au navigateur un nouveau GET. C’est PRG et cela évite le renvoi du formulaire au refresh. |
| Pourquoi utiliser Flash entre POST et GET ? | Pour faire survivre une confirmation à la redirection puis la consommer une seule fois. |
| Pourquoi mettre les JSP sous WEB-INF ? | Pour empêcher qu’un utilisateur les appelle directement sans passer par la Servlet qui prépare les attributs et contrôles. |
| Que font EL et JSTL ? | EL lit les données fournies par la Servlet; JSTL fait des boucles/conditions de présentation sans scriptlets. |
| Pourquoi éviter les scriptlets ? | Ils mélangent le Java métier à l’HTML et rendent les pages difficiles à tester/maintenir; les règles restent dans services/Servlets. |
| Que contient resources/META-INF/persistence.xml ? | La configuration JPA du WAR, dont l’unité de persistance et la datasource JNDI. Le test H2 a son propre fichier de persistance. |
| Que contient target ? | Résultats générés par Maven : classes, rapports de tests et WAR. On le recrée; on ne l’édite pas comme source. |
| H2 prouve-t-il la production PostgreSQL ? | Non. H2 vérifie les requêtes/mappings visés; le driver, datasource, schéma et verrouillage PostgreSQL exigent une vérification séparée. |
| Qu’est-ce qui reste après les étapes 3 à 5 ? | Builds et smoke WildFly/PostgreSQL réussis pour les cas listés au §11. Il reste la concurrence PostgreSQL, le parcours visuel, un compte actif pour login/logout REST, puis TLS, secrets et sauvegarde/restauration sur le serveur cible. Voir §§10–13 et docs/api.md. |

## 13. Suite conseillée

1. Réviser cette explication et le code pour pouvoir raconter le flux sans réciter le texte.
2. Faire un parcours visuel du patient (médecins → créneaux → réservation → code → annulation) et du personnel (connexion → planning/disponibilité) dans le navigateur.
3. Rejouer le schéma, le pilote et `ClinicDS` sur le serveur cible, créer un compte staff jetable et tester login/logout, planning, réservation et annulation; répéter le scénario concurrent sur PostgreSQL.
4. Terminer HTTPS, secrets externes, sauvegarde/restauration et contrôles opérationnels avant de qualifier la configuration de production.
5. Relire la note de conception pour respecter la consigne du cours de l’écrire en une page avec tes propres mots.

Phrase courte pour le viva : **Étape 3 construit les règles; étape 4 les expose au navigateur; étape 5 contrôle qui peut utiliser chaque parcours. Les services gardent les règles communes, les repositories parlent à la base, et les vues affichent les résultats.**

## 14. Présenter les étapes 3 à 5 au professeur

Ces formulations sont des supports de révision à adapter avec ses propres mots. Elles décrivent le code et les vérifications consignées dans ce dépôt; il faut également savoir montrer les fichiers concernés et préciser les limites indiquées au §11.

### Étape 3 — cœur métier et concurrence

> « À l’étape 3, j’ai placé les règles de réservation dans `AppointmentService`, pour qu’elles soient appliquées de la même façon depuis un formulaire Web ou l’API. `book()` valide le médecin, la date et l’heure, ouvre une transaction, verrouille le médecin, confirme que l’horaire appartient à une disponibilité et vérifie qu’aucun rendez-vous ne se chevauche avant de persister le nouveau rendez-vous. Le verrou est important : sans lui, deux demandes peuvent vérifier en même temps qu’un créneau est libre. Le test de concurrence H2 vérifie que les deux demandes concurrentes n’obtiennent pas le même créneau. Les tests PostgreSQL et WildFly sont des preuves distinctes; je précise séparément ce qui a été vérifié dans chaque environnement. »

### Étape 4 — parcours Web

> « À l’étape 4, j’ai relié les règles métier à des parcours accessibles dans le navigateur. Une Servlet reçoit la requête HTTP, valide les paramètres de formulaire et appelle le service approprié; le service applique les règles et utilise les repositories pour les données. La Servlet place ensuite les résultats dans la requête et transmet vers une JSP sous `WEB-INF`, qui affiche la page avec EL et JSTL. Après un POST réussi, l’application redirige vers un GET : ce modèle Post/Redirect/Get évite de soumettre à nouveau la réservation quand on actualise la page. Les JSP affichent les erreurs métier sans déplacer les règles dans la présentation. »

### Étape 5 — authentification et autorisation

> « À l’étape 5, j’ai séparé l’authentification, qui répond à “qui est connecté ?”, de l’autorisation, qui répond à “cette personne a-t-elle le droit de faire cette action ?”. `AuthService` vérifie le compte et le mot de passe haché; les filtres protègent les routes et les services contrôlent aussi le rôle et, pour un médecin, la propriété de sa fiche ou de son planning. Les formulaires POST utilisent un jeton CSRF lié à la session pour rejeter une requête forgée. La session ne contient qu’un acteur minimal et est renouvelée à la connexion. Les contrôles sont côté serveur, car masquer un bouton dans une page ne bloque pas un appel HTTP construit directement. »
