# Étapes 6 à 9 — API REST, tests, production et finalisation

**Projet :** Clinic Appointment Booking — Jakarta EE 11  
**Dernière mise à jour :** 27 novembre 2026  
**Rôle de ce fichier :** documentation principale et autonome des étapes locales 6, 7, 8 et 9. Les fichiers `api.md`, `PRODUCTION_CHECKLIST.md` et `README.md` apportent des références complémentaires; ils ne remplacent pas les explications de ce guide.

Les fondations sont détaillées dans [le guide des étapes 1–2](step-0-design.md), qui conserve aussi le contexte préparatoire de l’étape locale 0. Les règles métier, les formulaires Web et la sécurité Web sont expliqués dans [le guide des étapes 3–5](step-2-jpa.md). Le code et les vérifications de ce dépôt font foi : les scénarios non exécutés sont indiqués comme tels.

## 1. Vue générale

| Étape | Besoin | Résultat dans ce dépôt | Preuve et limite |
|---|---|---|---|
| **6 — API REST** | Permettre à un client HTTP/JSON d’utiliser les mêmes fonctions métier que le site Web. | Ressources JAX-RS médecins, créneaux, planning, réservation, annulation, CSRF, connexion et déconnexion. | Tests Jersey/Grizzly et smoke WildFly 42/RESTEasy sur la WAR `prod`; lectures, CSRF, refus sans CSRF, refus d’identifiants inconnus et réponse 404 contrôlée vérifiés. Aucun compte de test n’étant présent dans la base de smoke, le succès d’un login valide/logout REST n’a pas été testé par HTTP; les tests `AuthResourceTest` vérifient ces branches isolément. |
| **7 — tests** | Prouver les règles métier, les requêtes de base, les réponses HTTP, les droits et le scénario concurrent. | JUnit 5, Mockito, tests H2/JPA, tests HTTP locaux, contrôles CSRF/autorisation, test concurrent et tests PostgreSQL opt-in. | Les exécutions complètes avec `CLINIC_PG_URL` passent 90 tests, 0 échec/erreur/skip. Sans cette variable, Maven détecte 90 tests et en ignore 2. Le scénario concurrent PostgreSQL a réussi sur PostgreSQL 17.9 jetable. |
| **8 — production** | Préparer et vérifier une base PostgreSQL, le datasource JNDI WildFly et un WAR configuré pour valider le schéma existant. | Profil Maven `prod`, script `schema-postgres.sql`, test de schéma JPA optionnel et checklist de déploiement. | Schéma appliqué et test JPA/JPQL réussi sur PostgreSQL jetable 17.9; driver pgJDBC chargé, `ClinicDS` connecté et WAR `prod` démarrée avec Hibernate `validate` dans WildFly 42 isolé sous JDK 25. Cela vérifie une intégration locale; secrets, TLS, sauvegardes et serveur cible permanent restent à préparer. |
| **9 — audit et livraison** | Réunir les preuves des étapes précédentes, repérer les écarts, préparer le README/PDF, le tag, la remise et le viva. | Audit du code et des documents, `PRODUCTION_CHECKLIST.md`, `AI_USAGE.md`, README et PDF, Git. | Les builds actuels et le WAR ont été vérifiés; le PDF README est prêt. Le véritable checkout propre, le commit/tag, le serveur cible, la remise LMS et la réservation/répétition du viva restent à faire. |

## 2. Évolution du projet

```text
Étapes 0–2 : modèle JPA, pages de base, dépôts
       ↓
Étapes 3–5 : règles de réservation, transactions, écrans Web et sécurité
       ↓
Étape 6 : mêmes services exposés au format HTTP/JSON
       ↓
Étape 7 : tests isolés, tests JPA réels, tests HTTP, droits et concurrence
       ↓
Étape 8 : schéma PostgreSQL, driver et datasource WildFly, WAR prod, smoke test
       ↓
Étape 9 : audit final, checklist, README/PDF, tag vérifié et préparation du viva
```

L’ordre est intentionnel. L’API doit appeler des services métier déjà établis; les tests vérifient ensuite le contrat de l’API et les risques métier; le déploiement de production vient après, car il dépend des mêmes mappings JPA, services et tests.

## 3. Ce qui existait avant ces étapes

Le projet possédait déjà cinq entités JPA, leurs dépôts, le calcul de créneaux, `AppointmentService`, les parcours JSP/Servlet, une connexion staff par session, la validation CSRF et les contrôles de rôle. Le site et l’API ne doivent pas avoir deux implémentations de la réservation : les deux entrées appellent le même `AppointmentService`.

Le profil `dev` utilise la datasource WildFly `ExampleDS`, H2, la création du schéma et les données d’essai. Le profil `prod` sélectionne `java:/jboss/datasources/ClinicDS`, `hibernate.hbm2ddl.auto=validate`, désactive le seed et cache les identifiants de démonstration. Un nom JNDI dans le POM ne crée pas de datasource dans WildFly; le driver, le datasource, les identifiants et le schéma sont des éléments externes à configurer.

## 4. Pourquoi ces étapes arrivent maintenant

- Le navigateur du site utilise HTML et formulaires. Un autre client peut vouloir recevoir des objets JSON et appeler l’application sans afficher une JSP.
- Des tests isolés ne prouvent pas une requête JPQL réelle; un test repository/H2 ne prouve pas le contrat HTTP; un build Maven ne prouve pas un démarrage WildFly.
- H2 simplifie le développement, mais ne prouve pas la compatibilité PostgreSQL, l’installation du driver ou la résolution du datasource JNDI.
- Chaque étape apporte une preuve différente et ne doit pas être présentée comme une preuve supérieure à ce qu’elle vérifie.

## 5. Vue des étapes 6 → 7 → 8 → 9

| État avant | Travail | Nouvel état | Dépendance / étape suivante |
|---|---|---|---|
| Services accessibles aux Servlets. | Ajouter des Resources JAX-RS et DTOs. | Les mêmes services sont accessibles en JSON. | Les tests vérifient que la ressource délègue et que le JSON/statut correspond au contrat. |
| Règles métier déjà testées, couverture API à compléter. | Ajouter tests Resource/HTTP/auth et garder H2 pour JPA/concurrence. | Les couches HTTP et persistance ont des preuves séparées. | Les tests PostgreSQL et le déploiement utilisent les mêmes entités et requêtes. |
| `prod` ne nommait qu’un datasource externe. | Définir un schéma PostgreSQL et décrire le driver/datasource WildFly. | La préparation de déploiement est concrète et rejouable. | La preuve complète exige une connexion authentifiée, une validation Hibernate et un WAR démarré sur un serveur configuré. |
| Les étapes ont des preuves dispersées dans les guides, tests et sorties de build. | Comparer les exigences, le code et les preuves; compléter la checklist et préparer les artefacts. | Les statuts PASS/PARTIAL/non vérifiés sont explicités, et les limites de remise sont visibles. | Le tag et le viva ne viennent qu’après revue de la version réellement committée et déployée. |

# 6. Étape 6 — API REST / JAX-RS

## 6.1 Situation avant l’étape

Les Servlets géraient les formulaires, et `AppointmentService`, `DoctorService` et `SlotService` contenaient les règles communes. Sans API REST, un client non-Web aurait dû simuler des formulaires ou réécrire les règles de réservation, créant deux sources de vérité.

## 6.2 Problème et objectif

L’objectif est d’exposer des ressources HTTP compréhensibles par des clients JSON, tout en gardant validation métier, persistance, transactions et autorisation dans les couches déjà responsables de ces règles.

Un endpoint est une combinaison d’une méthode HTTP et d’un chemin. Par exemple, `GET /api/doctors/3/slots?date=2030-05-13` désigne une lecture des créneaux du médecin 3 pour une date. Le chemin sélectionne une opération; les paramètres et le corps donnent les valeurs; la réponse contient un statut HTTP et, généralement, du JSON.

## 6.3 Ce qui a été réalisé et choix techniques

| Choix | Raison appliquée au projet | Alternative et compromis |
|---|---|---|
| JAX-RS fourni par Jakarta EE/WildFly | Le projet est déjà un WAR Jakarta EE et WildFly fournit RESTEasy. | Un framework REST séparé ajouterait un serveur et un cycle de vie concurrents. |
| `Resource → Service → Repository` | La Resource traduit HTTP; le Service applique les règles; le Repository parle à JPA. Les formulaires Web et l’API partagent ainsi le service. | Mettre la réservation dans la Resource mélangerait protocole HTTP et métier; accéder à `EntityManager` depuis la Resource contournerait la couche service. |
| DTOs au lieu d’entités JPA | Les DTOs exposent uniquement les champs du contrat public ou staff autorisé, évitent les graphes LAZY et ne révèlent pas `passwordHash`. | Retourner une entité ferait dépendre le JSON du schéma et pourrait divulguer des colonnes/relations. |
| Session serveur + cookie existants | Authentification API et Web utilisent `AuthService`, `Actor`, le même identifiant de session et le même CSRF token. | Un JWT ou un système de comptes patients créerait un second mécanisme inutile au besoin actuel. |
| JSON d’erreur commun | Les erreurs attendues se traduisent dans `ErrorResponseDto`; l’erreur inattendue ne révèle pas de stack trace. | Chaque Resource fabriquant librement ses erreurs produirait des formats différents. |

## 6.4 Technologies — explication simple et technique

| Technologie | Explication simple | Dans le projet : rôle, entrée, sortie et emplacement |
|---|---|---|
| **REST** | Une façon d’exposer des ressources par des URLs et des méthodes HTTP. | `GET` lit, `POST` crée ou authentifie, `DELETE` annule ou termine une session. Les routes sont dans les classes `*Resource`. |
| **JAX-RS** | Le standard Jakarta qui relie une URL HTTP à une méthode Java. | `@Path`, `@GET`, `@POST`, `@DELETE`, `@Consumes` et `@Produces` configurent les ressources sous `/api`. WildFly les exécute avec RESTEasy. |
| **HTTP** | Le protocole de demande/réponse entre client et serveur. | La requête transporte méthode, chemin, headers, cookie et parfois JSON; la réponse contient un statut, des headers, et un corps si le statut en prévoit un. |
| **JSON / JSON-B** | JSON est le texte échangé; JSON-B convertit ce texte en objets Java et inversement. | `AppointmentRequestDto` reçoit le JSON; les DTOs sont sérialisés en réponse. Le client n’envoie jamais un objet Java sérialisé. |
| **DTO** | Un petit objet de transport qui ne représente pas directement une table. | `DoctorDto`, `SlotDto`, `ScheduleItemDto`, `AppointmentRequestDto`, `AppointmentResponseDto`, `StaffSessionDto`, `CsrfTokenDto` et `ErrorResponseDto`. La Resource les reçoit ou les construit; le Service n’est pas exposé comme JSON. |
| **JPA / Hibernate** | JPA définit l’accès objet-base; Hibernate est le fournisseur qui exécute cette API. | La Resource ne l’utilise pas directement. Elle appelle un Service, qui utilise les dépôts; les dépôts injectent `EntityManager`. |
| **ExceptionMapper** | Un adaptateur qui convertit une exception Java en réponse HTTP. | `ApiExceptionMapper` crée un statut et `ErrorResponseDto`. Les détails inattendus restent dans les logs serveur. |
| **CSRF** | Une défense qui exige un secret détenu par le navigateur légitime lors d’une modification. | `GET /api/csrf` donne un token associé à un cookie de session; `CsrfFilter` exige le même token dans `X-CSRF-Token` sur les méthodes qui modifient l’état. |
| **Bean Validation** | Le standard Jakarta qui vérifie automatiquement des contraintes telles que `@NotBlank` ou `@Email`. | Les DTOs REST actuels valident explicitement les champs et remplissent `ApiValidationException`; le Service revérifie les règles indispensables pour protéger également les formulaires Web. Les annotations Bean Validation ne sont pas utilisées dans cette implémentation. |

La validation d’entrée vérifie forme, présence et longueur. La validation métier vérifie le sens dans le domaine : date future, médecin actif, créneau couvert, absence de chevauchement, règle d’annulation et rôle autorisé. Une entrée valide selon le type peut échouer à une règle métier.

## 6.5 Architecture et communication complète

```mermaid
flowchart TD
    C[Client REST] -->|HTTP: méthode, URL, headers, cookie, JSON| J[JAX-RS / RESTEasy]
    J --> R[Resource]
    R -->|lit / construit| D[DTO]
    R -->|appelle une opération métier| S[Service partagé]
    S -->|requête métier| Repo[Repository]
    Repo -->|EntityManager / JPQL| JPA[JPA / Hibernate]
    JPA -->|JDBC via datasource JNDI| DB[(Base de données)]
    DB --> JPA --> Repo --> S --> R
    R -->|DTO sérialisé JSON + statut HTTP| J --> C
    S -. exception .-> M[ApiExceptionMapper]
    M -->|ErrorResponseDto + statut| J
```

1. **Client → JAX-RS :** il choisit une méthode et une URL, ajoute `Accept: application/json`, puis envoie un body JSON si l’opération en nécessite un. Pour une session, il renvoie aussi le cookie reçu avant.
2. **JAX-RS → Resource :** `@ApplicationPath("/api")` et `@Path`/annotations de méthode associent l’URL à la classe et à la méthode Java. RESTEasy crée la ressource et le conteneur injecte ses dépendances.
3. **Resource → DTO :** JSON-B convertit le body vers un DTO d’entrée. La Resource lit path/query/header et vérifie les formats simples; le DTO transforme les données au format domaine.
4. **Resource → Service :** la Resource délègue la tâche métier. Elle ne crée pas directement de rendez-vous, n’écrit pas de JPQL et ne décide pas seule d’un rôle.
5. **Service → Repository → JPA :** le Service valide l’opération, ouvre sa transaction déclarative et appelle les dépôts; ceux-ci exécutent JPQL avec paramètres nommés par `EntityManager`.
6. **JPA → datasource → base :** Hibernate transforme les requêtes d’entités en SQL; WildFly fournit la datasource JNDI qui fournit les connexions JDBC.
7. **Retour → DTO → JSON → HTTP :** le Service retourne une projection domaine; la Resource fabrique le DTO, JAX-RS/JSON-B le sérialise; la réponse donne aussi un statut et parfois `Location`.
8. **Exception → mapper :** une exception métier remonte jusqu’à `ApiExceptionMapper`, qui fournit le format JSON et le statut convenus sans exposer la trace interne.

## 6.6 Fichiers, classes et méthodes

| Fichier / classe | Mission et données échangées | Appelle / est appelé par |
|---|---|---|
| `src/main/java/tn/clinic/rest/RestApplication.java` | Active JAX-RS sous `/api` et énumère explicitement les Resources, le mapper et le filtre. | Découvert par WildFly/RESTEasy au démarrage. |
| `DoctorResource.java` | `listDoctors`, `getDoctor`, `getSlots`, `getSchedule` lisent les IDs et la date, puis construisent les DTOs publics ou staff. | Client HTTP → Resource → `DoctorService`, `SlotService`, `AppointmentService`. |
| `AppointmentResource.java` | `create` convertit JSON en requête domaine, propage l’acteur réception éventuel et rend `201`/`Location`; `delete` délègue l’annulation et rend `204`. | Client HTTP → Resource → `AppointmentService`. |
| `AuthResource.java` | `login` authentifie un membre du personnel et initialise sa session; `logout` invalide la session existante. | Client HTTP → `AuthService` + `StaffSessions`. |
| `CsrfResource.java` | `token` crée/réutilise une session et renvoie son token CSRF. | Client HTTP → `CsrfTokens`. |
| `rest/dto/AppointmentRequestDto.java` | Champs JSON d’une réservation; vérifie chaque valeur, rapporte les champs invalides et construit `AppointmentRequest`. | JSON-B → Resource → Service. |
| `AppointmentResponseDto.java` | Reçu patient sûr contenant le code, médecin, date/heures et statut. | `BookingConfirmation` → Resource → JSON-B. |
| `DoctorDto.java`, `SlotDto.java` | Projections publiques limitées aux données de médecin/créneau qu’un patient peut voir. | Résultats des Services → Resource → JSON-B. |
| `ScheduleItemDto.java` | Projection de planning contenant les coordonnées patient, uniquement après autorisation staff. | `ScheduleEntry` → `DoctorResource` → JSON-B. |
| `LoginRequestDto.java`, `StaffSessionDto.java` | Reçoivent email/mot de passe; répondent par id, email, nom, rôle et token CSRF renouvelé. Le mot de passe/hash n’est jamais une propriété de la réponse. | `AuthResource` + JSON-B. |
| `CsrfTokenDto.java`, `ErrorResponseDto.java` | Enveloppes JSON stables pour token et erreurs. | `CsrfResource`/`ApiExceptionMapper` → client. |
| `ApiExceptionMapper.java` | Convertit validation, absence de connexion, refus, absence de ressource, conflit et panne inattendue vers JSON/statut. | JAX-RS l’appelle quand une exception atteint la frontière REST. |
| `RestSecurityFilter.java` | Lit l’acteur de session encore actif; le place dans `SecurityContext`; permet au Service de vérifier rôle et propriété. | Avant la Resource dans la chaîne JAX-RS. |
| `CsrfFilter.java`, `CsrfTokens.java` | Refusent toute méthode non sûre sans token qui correspond au secret de session; Web utilise `_csrf`, API utilise `X-CSRF-Token`. | Filtre Servlet avant Resource/Servlet. |
| `StaffSessions.java` | Une seule routine partage session, rotation d’ID et CSRF entre le formulaire de login et l’API. | `LoginServlet` et `AuthResource`; invalidation utilisée par leurs logouts. |
| `AuthService.java`, `AppointmentService.java`, `SlotService.java`, `DoctorService.java` | Authentifient, réservent/annulent/planifient ou lisent médecins/créneaux. Ils appartiennent aux couches métier existantes. | Servlets et Resources partagent les mêmes Services. |

`ApiExceptionMapper` inspecte aussi la cause lorsqu’un conteneur enveloppe une exception métier. Exemple réel : un EJB peut exposer une `EJBException` dont la cause est `ResourceNotFoundException`. Sans remonter à cette cause connue, l’API prendrait l’enveloppe technique pour une panne imprévue et répondrait 500; le mapper traduit maintenant ce cas en 404, testé par `ApiExceptionMapperTest` et observé sur WildFly.

## 6.7 Routes, validation et réponses

Le préfixe final comprend le contexte du WAR : `http://localhost:8080/clinic-booking/api/...` dans l’environnement local. Les dates et heures sont des valeurs locales de la clinique; les dates sont ISO `YYYY-MM-DD`, les heures `HH:mm`.

| Méthode / chemin | But et entrée | Contrôle / service | Succès et erreurs attendus |
|---|---|---|---|
| `GET /doctors` | Catalogue public; aucun body. | `DoctorService.findPublicDoctors()`. | `200` + liste `DoctorDto`; panne inattendue `500`. |
| `GET /doctors/{id}` | Fiche publique; ID positif. | `DoctorService.findPublicDoctor`. | `200`; ID invalide `400`; absent/inactif `404`. |
| `GET /doctors/{id}/slots?date=...` | Créneaux potentiels pour médecin/date. | `SlotService.findOpenSlots`; contrôle médecin/date. | `200` + liste `SlotDto`; valeur mal formée `400`; médecin absent `404`. |
| `GET /doctors/{id}/schedule?date=...` | Planning du médecin; données patient confidentielles. | Filtre session; `AppointmentService.scheduleFor` répète rôle et ownership. | `200`; sans session `401`; mauvais rôle/propriétaire `403`; paramètre invalide `400`. |
| `GET /csrf` | Démarre ou réutilise une session. | `CsrfTokens.ensureToken`. | `200` + `CsrfTokenDto` et cookie session. |
| `POST /auth/login` | JSON `email`, `password`, plus cookie/token anonyme obtenus par `GET /csrf`. | `AuthService.authenticate`; session ID et token sont renouvelés via `StaffSessions`. | `200` + `StaffSessionDto`; champs invalides `400`; identifiants invalides/inactifs `401`; CSRF absent/invalide `403`. |
| `POST /auth/logout` | Aucun body; cookie de personnel et token CSRF courant. | Vérifie Actor de session puis `StaffSessions.invalidate`. | `204`; acteur absent `401`; CSRF absent/invalide `403`. |
| `POST /appointments` | JSON de réservation; patient anonyme ou personnel réception. | `AppointmentRequestDto` → `AppointmentService.book`; le rôle médecin est refusé. | `201 Created`, JSON reçu et header `Location`; entrée invalide `400`; rôle `403`; médecin absent `404`; horaire/conflit `409`. |
| `DELETE /appointments/{code}` | Secret d’annulation + session cookie/CSRF valide. | `AppointmentService.cancel`; la règle d’une heure demeure dans le service. | `204 No Content`; code absent `404`; fenêtre fermée `409`; CSRF invalide `403`. |

### Codes HTTP : signification exacte ici

| Code | Sens HTTP | Pourquoi l’application le renvoie |
|---:|---|---|
| `200 OK` | Lecture ou opération qui renvoie une représentation. | Listes/fiches/plannings, token CSRF et login staff. |
| `201 Created` | Une nouvelle ressource a été créée. | Réservation; `Location` indique `/api/appointments/{code}` et body renvoie un reçu DTO. |
| `204 No Content` | L’opération réussit sans corps de réponse. | Annulation et logout; le client n’attend pas un JSON vide. |
| `400 Bad Request` | Entrée non acceptable. | ID/date/heure/champs absents ou invalides; les erreurs détaillées peuvent figurer dans `fieldErrors`. |
| `401 Unauthorized` | Aucune identité authentifiée valide pour l’opération. | Identifiants staff invalides/inactifs ou accès au planning sans session active. |
| `403 Forbidden` | Identité connue mais opération refusée, ou jeton CSRF incorrect/absent. | Rôle/ownership non autorisé ou contrôle CSRF. |
| `404 Not Found` | Ressource demandée absente. | Médecin/planning/code de réservation introuvable. |
| `409 Conflict` | Requête valide mais état métier incompatible. | Chevauchement, hors disponibilité, verrou en timeout ou délai d’annulation fermé. |
| `500 Internal Server Error` | Panne inattendue côté serveur. | Message générique, sans stack trace ni détails SQL au client. |

`AppointmentRequestDto` effectue une validation de frontière manuelle et produit `ApiValidationException`. Le Service vérifie à nouveau les règles qui doivent s’appliquer à tous les appels, y compris le formulaire Web. Le format est intentionnel : le DTO connaît les champs JSON, le Service connaît le métier.

## 6.8 Flow détaillé — médecin, créneaux, planning

```text
GET /api/doctors/{id}/slots?date=...
 → DoctorResource.getSlots
 → parseDoctorId + parseDate
 → SlotService.findOpenSlots
 → AvailabilitySlotRepository + AppointmentRepository
 → JPA/JPQL → datasource → DB
 → AvailableSlot → SlotDto → JSON 200
```

Chaque flèche représente un changement de responsabilité : HTTP fournit path/query; la Resource convertit en types Java; le Service décide quels créneaux sont ouverts; les dépôts exécutent les requêtes; les DTOs empêchent d’envoyer les entités JPA. Une route planning suit un chemin de sécurité différent : `RestSecurityFilter` doit trouver un `Actor` actif; `DoctorResource.getSchedule()` passe l’acteur au Service; le Service compare rôle et médecin demandé avant de lire les rendez-vous.

## 6.9 Flow détaillé — réservation et annulation

```text
GET /api/csrf → cookie + token anonyme
POST /api/auth/login (cookie + X-CSRF-Token + JSON)
  → CsrfFilter → AuthResource.login → AuthService → BCrypt/UserRepository
  → StaffSessions (rotation de session ID + CSRF) → StaffSessionDto JSON 200
POST /api/appointments (nouveau cookie/token + JSON)
  → CsrfFilter → RestSecurityFilter → AppointmentResource.create
  → AppointmentRequestDto.toDomain → AppointmentService.book
  → verrou médecin → disponibilité → overlap → AppointmentRepository
  → AppointmentResponseDto JSON 201 + Location
DELETE /api/appointments/{code} (cookie/token)
  → CsrfFilter → AppointmentResource.delete → AppointmentService.cancel
  → statut CANCELLED → HTTP 204 sans body
POST /api/auth/logout (cookie/token)
  → CsrfFilter → AuthResource.logout → invalidation session → 204
```

- `GET /csrf` crée le contexte session; le client HTTP doit retenir le cookie ET la valeur JSON.
- Le login API appelle exactement `AuthService.authenticate` déjà utilisé par `LoginServlet`; il ne réimplémente ni recherche de mot de passe ni BCrypt.
- `StaffSessions.establish` renouvelle l’ID contre la fixation de session, place un `Actor` minimal et renouvelle le token. La réponse ne contient pas `passwordHash`.
- Le booking API vérifie le token avant la Resource, puis revalide les champs et les règles dans le Service. La disponibilité peut changer après la lecture des slots : le verrou et la requête d’overlap sont répétés à l’écriture.
- DELETE ne supprime pas la ligne; le Service passe le statut à `CANCELLED` afin de conserver l’historique.
- Le logout invalide la session serveur; le cookie qui reste dans le client ne représente ensuite plus un Actor actif.

## 6.10 Authentification et autorisation

**Authentification** : établir qui appelle. `AuthService` trouve l’utilisateur, vérifie qu’il est actif et compare le mot de passe à son hash BCrypt. **Autorisation** : vérifier ce que cet acteur a le droit de faire. `RestSecurityFilter`, `AuthorizationService` et les Services contrôlent rôle et propriété.

Le planning REST ne se fie pas au fait qu’une page ait caché un lien : un client peut construire n’importe quelle URL. La route planning exige donc une session serveur valide et le Service vérifie à nouveau qu’un médecin ne demande pas le planning d’un autre. La réception peut choisir un médecin actif. Une réservation patient publique accepte un acteur anonyme; si une session staff existe, seule la réception peut réserver pour un patient.

## 6.11 Gestion des erreurs

```text
Exception métier / validation
        ↓
ApiExceptionMapper.toResponse
        ↓
status HTTP + ErrorResponseDto
        ↓
JSON au client
```

`ApiExceptionMapper` traite notamment `ApiValidationException`, `AuthenticationRequiredException`, `ForbiddenOperationException`, `ResourceNotFoundException`, chevauchement/hors-disponibilité/timeout et `WebApplicationException`. Les erreurs inattendues deviennent une réponse 500 générique; la trace reste au journal WildFly pour éviter la fuite d’implémentation et de données.

## 6.12 `http/clinic.http` et `docs/api.md`

- `http/clinic.http` regroupe des appels exécutables par l’extension REST Client de VS Code : docteurs, slots, CSRF, login, planning, réservation, conflit, annulation, refus CSRF et logout.
- `http/http-client.env.json.example` donne un environnement **dev uniquement** avec les identifiants de démonstration connus du `DataSeeder`. Copier vers `http/http-client.env.json`, ignoré par Git, pour travailler localement; ne jamais y mettre un vrai mot de passe de production.
- Le `doctorId` et `appointmentDate` doivent désigner une disponibilité réelle. Les valeurs d’exemple ne promettent pas que la réservation retourne 201 tant que le créneau n’existe pas.
- Pour le scénario planning anonyme, utiliser une session/cookie jar vierge : sinon un client ayant déjà fait login enverrait encore sa session.
- `docs/api.md` est le contrat spécialisé : paramètres, body, réponses et statuts. Cette explication reste ici pour que le lecteur comprenne JAX-RS et les flux sans devoir quitter le dossier principal.

## 6.13 Tests, problèmes rencontrés et résultat

| Vérification | Ce qu’elle démontre | Limite |
|---|---|---|
| `RestApiHttpIntegrationTest` (Jersey + Grizzly) | De vraies requêtes HTTP locales atteignent les Resources, JSON-B, statuts, DTOs et délégations. | Dépendances Service simulées; ce n’est pas WildFly/JPA/PostgreSQL. |
| `AppointmentResourceTest` | L’acteur réception passe jusqu’au Service et `Location` est construit. | Appel Resource direct, pas réseau ni conteneur. |
| `AuthResourceTest` | Login réutilise `AuthService`, rotation ID/CSRF, réponse sans password hash, logout invalide session. | Méthodes Resource avec mocks. Le smoke WildFly a vérifié bootstrap CSRF, refus 403 sans token et 401 avec token mais compte inconnu; login valide/logout HTTP attend un compte actif de test. |
| `RestSecurityFilterTest`, `CsrfResourceTest`, `CsrfFilterTest` | Actor/CSRF suivent les règles visées. | Les tests isolés ne remplacent pas le contrôle de chaque environnement. |
| Smoke HTTP WildFly 42, WAR `prod` + PostgreSQL 17.9 | Driver chargé; JNDI `ClinicDS` testé; Hibernate `validate` et WAR démarrée; `/api/doctors` et `/api/csrf` répondent 200; CSRF absent renvoie 403; compte inconnu renvoie 401; créneaux d’un médecin absent renvoient 404 après le correctif du mapper. | Aucun compte actif n’était présent : succès login/logout, réservation et annulation n’ont pas été testés sur ce serveur. Les tests automatisés couvrent les branches métier/API; HTTPS n’a pas été utilisé. |

Les principaux problèmes déjà corrigés dans l’API sont le constructeur public sans argument pour les Resources JAX-RS et les accès en lecture JPQL écrits pour respecter les règles strictes de fetch join; `RestSecurityFilter` normalise aussi les segments parce que le chemin fourni par le runtime peut contenir le préfixe applicatif. Le test local passe par Jersey/Grizzly; l’archive déployée utilise le RESTEasy fourni par WildFly.

## 6.14 Comment présenter l’étape 6 au professeur

> « Avant l’étape 6, les règles de réservation et les services existaient pour le site Web, mais aucun client JSON ne pouvait les utiliser. J’ai ajouté des ressources JAX-RS sous `/api`. Elles reçoivent HTTP, convertissent les entrées en DTOs, puis délèguent aux mêmes services que les Servlets. Le Service conserve transactions, validation, droits et accès aux dépôts. Les entités JPA ne partent jamais directement dans JSON. J’ai ajouté une enveloppe d’erreur cohérente, CSRF pour les modifications et les routes de login/logout qui réutilisent la session du site. J’ai vérifié Jersey/Grizzly et la WAR `prod` dans WildFly : lectures, refus CSRF/authentification et erreur 404 contrôlée fonctionnent. Le login réussi/logout attend un compte staff de test actif. »

### Questions possibles — étape 6

| Question | Réponse courte | Exemple technique dans ce projet |
|---|---|---|
| Pourquoi une Resource ne fait-elle pas de JPQL ? | Elle traduit HTTP; la requête appartient au Repository et la règle au Service. | `AppointmentResource.create()` appelle `AppointmentService.book()`. |
| Pourquoi des DTOs ? | Contrat réseau limité, stable et sûr. | `StaffSessionDto` ne contient ni User JPA ni hash BCrypt. |
| Pourquoi JSON et RESTEasy ? | Un client peut appeler des ressources sans rendre les JSP; WildFly fournit JAX-RS. | `RestApplication` monte les ressources sous `/api`. |
| Authentification et autorisation, quelle différence ? | Prouver l’identité, puis vérifier le droit. | Session Actor dans le filtre, contrôle rôle/propriété dans `AppointmentService.scheduleFor`. |
| Pourquoi CSRF avec une API REST ? | Le navigateur envoie automatiquement le cookie; le token prouve que le client a aussi lu un secret propre à sa session. | `/api/csrf`, cookie session et header `X-CSRF-Token`. |
| Pourquoi 409 plutôt que 400 pour un chevauchement ? | La forme est valide, mais le créneau entre en conflit avec l’état courant. | `OverlapException` est mappée à 409. |
| Que se passe-t-il si l’API tombe sur une exception interne ? | Le client reçoit un message générique; la stack trace reste côté serveur. | `ApiExceptionMapper` renvoie `INTERNAL_ERROR`. |
| Pourquoi le login renvoie-t-il un nouveau token ? | L’identifiant de session et le token tournent après l’authentification. | `StaffSessions.establish()` → `StaffSessionDto.csrfToken`. |

### Critère de fin — étape 6

Les routes compilent, les tests de Resource/HTTP passent, le contrat JSON est documenté et les écritures passent par les services partagés avec CSRF. Pour annoncer l’étape vérifiée sur le runtime, relancer le smoke WildFly et inclure explicitement `/auth/login` et `/auth/logout`.

# 7. Étape 7 — tests

## 7.1 Pourquoi tester plusieurs couches

Un test unitaire explique une décision métier isolée. Un test repository/H2 exécute une vraie requête JPA. Un test HTTP vérifie méthode, URL, JSON et statut. Un test de concurrence force deux opérations à rivaliser. Aucun ne remplace les autres.

| Type | Ce qu’il remplace ou garde réel | Question à laquelle il répond |
|---|---|---|
| Unitaire | Service réel; dépendances remplacées par Mockito. | « Si le médecin est absent, le Service refuse-t-il sans sauver ? » |
| Mockito | Le Repository/Service externe est une simulation contrôlée. | « La Resource transmet-elle l’acteur au bon Service ? » |
| Intégration JPA/H2 | JPA, Hibernate, mapping, vraie base H2 et vraies requêtes. | « Hibernate exécute-t-il ce JPQL et cette relation ? » |
| HTTP local | Jersey/Grizzly, routage JAX-RS et JSON-B réels; services souvent simulés. | « Le client reçoit-il le statut/JSON attendu ? » |
| Sécurité | Décisions filtre/session/token par test dédié. | « Sans token/acteur ou avec un autre rôle, l’appel est-il refusé ? » |
| Concurrence | Threads et transactions indépendantes partagent le même médecin/créneau. | « Une seule requête gagne-t-elle la course ? » |
| PostgreSQL opt-in | PostgreSQL réel, driver, JPA/Hibernate, schéma et verrou concurrent sur ce moteur. | « Les requêtes et la réservation concurrente fonctionnent-elles avec ce moteur précis ? » |

## 7.2 Outils et fonctionnement

| Outil | Explication simple | Dans ce dépôt |
|---|---|---|
| **JUnit 5** | Lance des méthodes de test et vérifie assertions/erreurs. | `@Test`, `@BeforeEach`, `assertEquals`, `assertThrows`; Maven Surefire découvre les classes. |
| **Mockito** | Remplace une dépendance par un faux contrôlable. | `AppointmentServiceTest` simule dépôts/générateur; `verify` prouve qu’aucun `save` n’a eu lieu après un refus. |
| **H2** | Base relationnelle légère pour tests locaux. | La PUnit `clinicTestPU` et les tests repository créent une base mémoire; ces tests utilisent de vraies entités, JPQL et transactions. |
| **PostgreSQL JDBC** | Driver Java qui parle le protocole PostgreSQL. | Version test `42.7.14`, scope Maven `test` pour les tests PostgreSQL opt-in, donc exclue du WAR. En production, WildFly doit installer/charger le driver. Version actuelle relevée sur le site pgJDBC officiel le 26 novembre 2026 : [téléchargement pgJDBC](https://jdbc.postgresql.org/download/). |
| **Maven Surefire** | Plugin qui lance JUnit pendant `test`/`verify`. | Les rapports textuels sont dans `target/surefire-reports`. |

## 7.3 Carte des tests réels

| Fichier | Teste | Dépendances | Exemple de bug évité / limite |
|---|---|---|---|
| `domain/TimeRangeTest.java` | Avant/après, bord exact, chevauchement partiel/inclusion/identique, intervalles invalides. | JUnit, aucune base. | Empêche qu’une comparaison `<=` au mauvais endroit bloque deux rendez-vous qui se touchent seulement à 10:00. |
| `service/AppointmentServiceTest.java` | Réservation, date passée, email, médecin absent, disponibilité, overlap, rôle, annulation inconnue/fermée/terminée. | Mockito remplace quatre repositories, horloge/générateur/autorisation selon le cas. | Vérifie l’ordre des gardes et qu’une erreur n’écrit pas en base. Mockito ne prouve pas le JPQL. |
| `service/AuthorizationServiceTest.java` | Identité, rôle et sélection du médecin. | JUnit/objets Java. | Vérifie la décision métier sans serveur HTTP. |
| `service/UserServiceTest.java` | Validation d’email, création et désactivation de comptes. | Mockito et AuthorizationService réel. | Vérifie les règles d’administration avant l’écriture en base. |
| `repository/AppointmentRepositoryIntegrationTest.java` | Persistance, recherche par code, annulation et chevauchement. | EntityManager, Hibernate et H2. | Exécute les requêtes réelles; ne prouve pas PostgreSQL. |
| `repository/AvailabilitySlotRepositoryIntegrationTest.java` | Chevauchement et couverture des périodes. | JPA/H2. | Vérifie les limites de disponibilité en requête. |
| `repository/OverlapQueryTest.java` | Frontières de l’intervalle et statut BOOKED/CANCELLED. | Vraie requête JPQL/H2 strict. | Détecte une régression de requête plus tôt qu’un test mocké. |
| `repository/ConcurrentBookingTest.java` | Deux transactions essaient le même intervalle; une seule réserve. | Deux threads, deux EntityManagers, H2, `CountDownLatch`. | Le scénario prouve le verrou sur H2, pas le verrouillage sous PostgreSQL. |
| `rest/RestApiHttpIntegrationTest.java` | HTTP, routage, conversion JSON, statuts, DTOs et délégation. | Jersey/Grizzly local; Services simulés. | Vérifie le contrat HTTP sans appeler WildFly. |
| `rest/AppointmentResourceTest.java` | Acteur réception et header Location. | Mockito. | Prouve le passage de l’identité à la couche métier. |
| `rest/AuthResourceTest.java` | Login/logout REST, rotation session/token, champs sans secret. | Mockito + objets de session simulés. | Teste l’adaptateur; le smoke WildFly doit compléter l’injection/conteneur. |
| `rest/ApiExceptionMapperTest.java` | Une erreur `ResourceNotFoundException` enveloppée par `EJBException` garde son 404. | JUnit 5, exception EJB réelle, `Response` JAX-RS. | Vérifie le mapping de cause sans démarrer le serveur; le smoke WildFly a confirmé la réponse JSON réelle. |
| `rest/CsrfResourceTest.java`, `web/filter/CsrfFilterTest.java` | Création et comparaison CSRF. | Mocks Servlet. | Les tests ne parcourent pas chaque formulaire visuellement. |
| `web/filter/RestSecurityFilterTest.java` | Session Actor vers SecurityContext JAX-RS. | Mockito. | N’exécute pas la vraie datasource. |
| `repository/PostgreSqlSchemaIntegrationTest.java` | Schéma SQL appliqué, validation Hibernate, insertions/relations et JPQL overlap. | PostgreSQL/pgJDBC/JPA. | Désactivé par défaut; nécessite `CLINIC_PG_URL`. Ce contrôle n’est pas WildFly/JTA. |
| `repository/PostgreSqlConcurrentBookingTest.java` | Deux transactions concurrentes passent par le vrai `AppointmentService` et tentent le même créneau. | PostgreSQL 17.9/pgJDBC, deux EntityManagers, synchronisation par latch. | Opt-in via `CLINIC_PG_URL`; réussite observée sur la base jetable locale, à distinguer de la base cible durable. |

## 7.4 Mockito — ce qui est simulé

Dans `AppointmentServiceTest`, le Service testé reste réel. Les repositories sont des mocks : le test choisit le résultat d’une recherche, d’une vérification de période ou d’un compte overlap. Cela contrôle une seule branche sans lancer JPA. `verify(appointments, never()).save(any())` vérifie qu’un refus ne persiste pas.

Les tests repository n’utilisent pas Mockito pour simuler le Repository : ils créent une base H2, injectent un vrai `EntityManager` et exécutent la requête. Les deux types donnent donc des preuves distinctes.

## 7.5 Test de concurrence et `CountDownLatch`

Un **thread** est un chemin d’exécution indépendant. Une **race condition** survient quand le résultat dépend de l’ordre d’opérations concurrentes. Sans sérialisation, Thread A et Thread B peuvent chacun voir « aucun rendez-vous » puis insérer le même intervalle.

`ConcurrentBookingTest` utilise un pool de deux threads, une barrière `ready` pour attendre que les deux tâches soient prêtes, puis `start` pour les libérer ensemble. Chaque thread crée un EntityManager et une transaction distincts. `CountDownLatch` est une barrière de synchronisation : le test contrôle quand les travailleurs démarrent; le latch `overlapReads` aide le scénario à exposer le problème si la lecture d’overlap n’était plus protégée.

Le vrai verrou vient de `AppointmentService.book()` qui, dans une transaction, appelle `DoctorRepository.findByIdForUpdate()` avant disponibilité, overlap et insertion. Un verrou pessimiste sur la ligne du médecin sérialise les réservations de ce médecin; la seconde requête voit ensuite le rendez-vous inséré et reçoit `OverlapException`. Le test H2 a déjà été observé échouer après retrait temporaire du verrou, puis repasser après restauration. `PostgreSqlConcurrentBookingTest` a aussi passé le scénario sur PostgreSQL 17.9 jetable : une réservation réussit et l’autre reçoit `OverlapException`. Cela n’établit pas encore la même preuve sur la base PostgreSQL durable de remise.

## 7.6 Flow d’exécution d’un test

```text
Maven Surefire → JUnit prépare fixture → méthode appelle production code
  → mocks si unitaire OU EntityManager/H2 si intégration
  → assertions sur valeur, exception, appels, état ou HTTP
  → rapport target/surefire-reports
```

JUnit lance la méthode, et la fixture choisit les collaborateurs. Dans un test Mockito, le mock fournit la réponse et enregistre les appels. Dans un test H2, Hibernate transforme la requête JPA en SQL. L’assertion vérifie une promesse précise. Le rapport de build rassemble les résultats mais ne remplace pas l’interprétation de ce que le test isole.

## 7.7 Résultats réellement disponibles

| Commande / test | Résultat de cette passe | Ce que cela prouve / ne prouve pas |
|---|---|---|
| `mvn -Pdev -Dtest=ApiExceptionMapperTest test` | 1 test réussi, 0 échec/erreur. | Confirme qu’un `ResourceNotFoundException` enveloppé dans `EJBException` devient HTTP 404. |
| `mvn clean test` sans `CLINIC_PG_URL` | BUILD SUCCESS; 90 tests détectés, 0 échec/erreur, 2 tests PostgreSQL ignorés. | Ce mode n’exécute pas les tests dépendant de PostgreSQL. |
| `mvn clean test` avec les tests PostgreSQL activés | BUILD SUCCESS; 90 tests, 0 échec, 0 erreur, 0 ignoré. | Tous les tests H2, HTTP et PostgreSQL ont tourné sur cette machine; le runtime WildFly durable reste indépendant. |
| `mvn clean package` avec `CLINIC_PG_URL` | BUILD SUCCESS; 90 tests, 0 échec, 0 erreur, 0 ignoré; WAR créée. | Packaging du profil dev après test; ce n’est pas une installation de production. |
| `mvn -Pprod clean package` avec `CLINIC_PG_URL` | BUILD SUCCESS; 90 tests, 0 échec, 0 erreur, 0 ignoré; WAR `prod` créée. | Prouve le profil Maven et les tests locaux; le smoke de déploiement est enregistré séparément. |
| Tests PostgreSQL avec `CLINIC_PG_URL` | `PostgreSqlSchemaIntegrationTest` et `PostgreSqlConcurrentBookingTest` : 2 réussis sur PostgreSQL 17.9. | Vérifie schéma/JPQL et que le verrou empêche une double réservation sur cette base jetable; ne prouve pas le serveur cible durable. |

Un avertissement Mockito/ByteBuddy indique un chargement dynamique d’agent sous JDK 25; il ne fait pas échouer les assertions. Le projet compile en release 21, mais les tests de cette machine tournent avec JDK 25. Les builds complets ont réussi avec les deux tests PostgreSQL opt-in activés. Quand `CLINIC_PG_URL` n’est pas définie, ces deux tests sont ignorés; il faut alors décrire cette limite et non les compter comme réussis.

## 7.8 Comment présenter l’étape 7 au professeur

> « Je n’ai pas choisi un seul type de test, parce qu’ils ne répondent pas à la même question. Mockito isole `AppointmentService` et me permet d’imposer les résultats d’un Repository. H2 et Hibernate vérifient ensuite les entités et les requêtes réelles. Jersey/Grizzly envoie des requêtes HTTP à l’API. Les tests concurrent H2 et PostgreSQL lancent deux transactions indépendantes; le verrou doit permettre une seule réservation. Un autre test PostgreSQL valide le schéma et JPQL sur ce moteur. Les profils Maven ordonnent ces tests, mais un build vert ne prouve pas une installation WildFly complète. »

### Questions possibles — étape 7

| Question | Réponse courte | Exemple ici |
|---|---|---|
| Pourquoi utiliser Mockito ? | Pour isoler une unité et contrôler les réponses de ses dépendances. | Simuler `AppointmentRepository` dans le Service; vrai H2 dans les tests repository. |
| Pourquoi H2 ne suffit-il pas ? | Sa syntaxe, ses types et verrous peuvent différer de PostgreSQL. | PUnit H2 séparée; test PG utilise le script SQL et driver distincts. |
| Pourquoi deux threads ? | Une réservation séquentielle ne révèle pas une double réservation simultanée. | Deux EntityManagers sur le même médecin/créneau. |
| Que synchronise `CountDownLatch` ? | Il libère/attend les opérations sans remplacer le verrou métier. | `ready` puis `start` démarrent ensemble les deux appels. |
| Un test HTTP local prouve-t-il WildFly ? | Non; il prouve le routage JAX-RS dans Jersey/Grizzly. | WildFly/RESTEasy nécessite un déploiement serveur séparé. |
| Qu’est-ce qui est testé sur PostgreSQL ? | Validation Hibernate du schéma puis vraies requêtes JPQL ciblées. | `PostgreSqlSchemaIntegrationTest`; environnement `CLINIC_PG_URL`. |

### Critère de fin — étape 7

Les builds dev/prod sont relancés après les modifications; les tests ne sont ni désactivés ni maquillés; les tests optionnels ignorés sont signalés comme tels; chaque famille de tests et ses limites sont expliquées.

# 8. Étape 8 — production PostgreSQL / WildFly

## 8.1 Situation, objectif et configuration réellement présente

Le profil `prod` sélectionne le nom JNDI `java:/jboss/datasources/ClinicDS`, Hibernate `validate`, SQL logging désactivé, seed et démo désactivés, et cookie `Secure=true`. `src/main/resources/META-INF/persistence.xml` est filtré par Maven et pointe sur ce nom JNDI. Il ne contient aucun URL ni mot de passe.

Le démarrage réel exige : une base PostgreSQL, un compte doté des privilèges nécessaires, le driver JDBC chargé dans WildFly, le datasource JNDI, le schéma déjà appliqué, des identifiants externes, puis la WAR `prod`. Hibernate `validate` contrôle le mapping contre les tables existantes; il ne crée pas les tables.

## 8.2 DEV et PROD

| Environnement | DB / datasource | Schéma et données | Utilisation et limite |
|---|---|---|---|
| `dev` | WildFly `ExampleDS` avec H2. | `drop-and-create`, SQL affiché, seed démo actif, cookie Secure faux pour localhost HTTP. | Itération/démonstration locale; les données peuvent être supprimées au redémarrage. |
| `prod` | WildFly `ClinicDS`, qui doit se connecter à PostgreSQL. | `validate`, SQL masqué, seed/démo inactifs, cookie Secure vrai. | Les données ne sont ni créées ni détruites par Hibernate; TLS doit réellement être configuré sur le serveur. |
| `clinicTestPU` | JDBC direct d’une base H2 mémoire en tests. | `create-drop` dans le test H2; le test PG remplace URL/driver et utilise `validate`. | Teste le code JPA sans datasource JNDI WildFly. |

## 8.3 Flux database

```text
Application / Repository
   → JPA EntityManager
   → Hibernate (fournisseur JPA du serveur)
   → datasource WildFly (pool de connexions)
   → JNDI java:/jboss/datasources/ClinicDS
   → pgJDBC chargé par WildFly
   → protocole PostgreSQL sur JDBC/TCP
   → PostgreSQL
```

- **Repository → EntityManager :** le dépôt envoie une opération d’entité/JPQL; il ne connaît pas les secrets de connexion.
- **Hibernate → datasource :** Hibernate demande une connexion gérée par serveur; JTA et le pool font partie de l’environnement Jakarta EE.
- **JNDI → datasource :** `persistence.xml` demande le nom configuré; WildFly résout l’objet via le registre JNDI. Si le nom n’existe pas, l’application échoue au démarrage.
- **Datasource → driver :** le driver transforme les appels JDBC en protocole PostgreSQL. Le driver est installé dans WildFly ou déployé comme driver séparé; il n’est pas embarqué dans la WAR produite ici.
- **Driver → PostgreSQL :** l’URL, réseau, base, utilisateur et secret sont configurés côté serveur. La réponse revient à Hibernate sous forme de lignes et colonnes.

## 8.4 Schéma `schema-postgres.sql`

`src/main/resources/db/schema-postgres.sql` est le script d’amorçage pour une base vide. Il suit les cinq entités et ajoute des contraintes utiles.

| Table SQL | Entité et relations | Clés/contraintes principales |
|---|---|---|
| `users` | `User`; comptes staff, rôle enum texte. | identity bigint; email unique; rôle limité à `DOCTOR`/`RECEPTION`; hash stocké sans mot de passe clair. |
| `specialty` | `Specialty`; référencée par Doctor. | identity bigint; nom unique. |
| `doctor` | `Doctor`; User unique + Specialty obligatoire. | FKs, durée positive. |
| `availability_slot` | `AvailabilitySlot`; plusieurs périodes par médecin. | FK doctor, timestamps locaux, `start_time < end_time`, index de recherche. |
| `appointment` | `Appointment`; médecin obligatoire, `booked_by_id` nullable pour un patient public. | code unique, statut enum texte, timestamps, FK, intervalle valide, index overlap BOOKED et suivis réception. |

`LocalDateTime` correspond à `TIMESTAMP WITHOUT TIME ZONE`: l’application stocke une heure locale de la clinique et ne stocke pas un offset. Les enums utilisent `EnumType.STRING`, donc les colonnes sont `VARCHAR` avec valeurs autorisées par une contrainte CHECK. Les noms et tailles `VARCHAR(255)` reflètent les valeurs de `@Column` par défaut dans les entités actuelles. `schema-postgres.sql` est idempotent pour les créations de tables/index avec `IF NOT EXISTS`, mais ne transforme pas une ancienne structure incorrecte; il faut l’appliquer à une base vide ou créer une vraie migration versionnée.

Le script peut être appliqué avec un client qui demande le secret au clavier :

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' `
  -h localhost -p 5432 -U clinic_booking -d clinic_booking `
  -W -v ON_ERROR_STOP=1 -f src/main/resources/db/schema-postgres.sql
```

Ne pas coller un vrai mot de passe dans cette commande, le POM, `persistence.xml`, un fichier `.http` ou Git. L’option `-W` demande le mot de passe de manière interactive.

## 8.5 Driver pgJDBC

La dépendance `org.postgresql:postgresql:42.7.14` a scope `test` pour `PostgreSqlSchemaIntegrationTest`; elle n’entre donc pas dans `WEB-INF/lib` du WAR. La version a été choisie d’après la page officielle qui l’indique comme version actuelle à la date de cette mise à jour : [pgJDBC Download](https://jdbc.postgresql.org/download/). Le serveur de production doit charger une copie du driver en tant que module ou déploiement driver séparé. Le driver est un adaptateur réseau JDBC; PostgreSQL reste le serveur de base.

WildFly 42 peut charger un driver livré comme déploiement JAR. Si déployé ainsi, le `driver-name` référencé par la datasource correspond au nom du déploiement. Il est également possible d’installer le driver en module; le choix et la version doivent être alignés avec l’administrateur et l’environnement. Voir la [référence WildFly 42 datasource](https://docs.wildfly.org/42/feature-pack/doc/reference/subsystem/datasources/index.html) et le [catalogue WildFly 42 du driver PostgreSQL](https://docs.wildfly.org/wildfly-catalog/42.0.0.Final/default/index.html).

## 8.6 Datasource JNDI et credentials

La datasource est une ressource WildFly et non un bean du code. Elle tient un pool de connexions et s’enregistre sous `java:/jboss/datasources/ClinicDS`; JPA obtient une connexion par ce nom.

Configuration à renseigner dans l’environnement serveur : URL `jdbc:postgresql://<host>:<port>/<database>`, driver installé, user de l’application, mot de passe géré par le serveur/gestionnaire de secrets, validation de connexion/pool et JNDI correspondant au POM. Les secrets ne doivent pas se retrouver dans le repository, l’exemple `.http`, le WAR, la commande shell sauvegardée ou le journal.

La liste de preuves attendue côté WildFly est : driver visible dans `installed-drivers`, datasource activée, `test-connection-in-pool` réussi, résolution `ClinicDS`, démarrage de la PUnit avec `validate`, puis requête HTTP qui lit des données PostgreSQL.

## 8.7 WAR, Maven et déploiement

**WAR** signifie Web Application Archive : un ZIP normalisé qui contient classes compilées, dépendances d’application, JSP, ressources et descripteurs. Il contient l’application empaquetée; le serveur fournit l’implémentation Jakarta EE. Maven compile/teste/filtre les profils et crée l’archive; WildFly déploie la WAR sans que l’IDE soit en cours d’exécution.

```text
sources + pom.xml + sélection dev/prod
  → Maven compile Java release 21
  → filtres persistence.xml / clinic.properties / web.xml
  → WAR target/clinic-booking.war
  → WildFly déploie WAR
  → CDI/JAX-RS/Servlet/JPA/JTA démarrent
  → PUnit cherche ClinicDS en JNDI
  → Hibernate valide le schéma PostgreSQL
```

Commandes de construction — elles ne déploient pas la WAR :

```powershell
mvn -Pdev clean verify
mvn -Pprod verify
mvn -Pprod clean package
```

Les profils de filtrage déterminent les valeurs insérées dans les fichiers de configuration. Le deuxième build ne crée pas les drivers, le datasource, les credentials, les tables ou le serveur PostgreSQL.

## 8.8 Test réel et limites actuelles

| Niveau | Résultat constaté | Ce qui reste distinct |
|---|---|---|
| PostgreSQL installé | `C:\Program Files\PostgreSQL\17\bin` contient `psql`, `initdb`, `pg_ctl`; port existant 5432 accepte une connexion TCP. | `psql -w` sans mot de passe a été refusé; aucun secret du service n’a été lu/deviné. |
| PostgreSQL jetable | PostgreSQL 17.9 a tourné sur loopback, port 55432, avec un compte et une base de test jetables. | Le compte `trust` ne concernait que cette base locale temporaire; le service PostgreSQL existant sur 5432 n’a pas été modifié. |
| Script + tests PostgreSQL | `schema-postgres.sql` appliqué avec succès; `PostgreSqlSchemaIntegrationTest` et `PostgreSqlConcurrentBookingTest` ont passé sur PostgreSQL 17.9 via `CLINIC_PG_URL`. | Le premier vérifie schéma/mappings/JPQL; le second vérifie deux réservations concurrentes. Les deux utilisent une base jetable, pas la base de remise. |
| WildFly 42 + WAR `prod` | JDK 25 a démarré WildFly; XNIO/NIO apparaissent dans les logs; pgJDBC a été déployé; `ClinicDS:test-connection-in-pool` a retourné `success`; Hibernate `validate` a démarré le PU sur PostgreSQL 17.9. | Configuration effectuée sur un serveur isolé sous `target`; ce n’est pas le serveur cible permanent, ni HTTPS ou un environnement de production. |
| Smoke HTTP REST | `/api/doctors` et `/api/csrf` répondent 200; POST login sans CSRF répond 403; avec CSRF mais compte absent répond 401; médecin inexistant pour les slots répond 404 JSON après correction. | Aucun compte staff n’était présent : login réussi et logout REST n’ont pas été exercés de bout en bout. |
| Production durable | Le profil Maven `prod` et l’intégration locale sont vérifiés, y compris la concurrence sur PostgreSQL jetable. | Gestion des secrets, TLS, sauvegarde/restauration, compte actif, répétition de la concurrence sur le serveur cible et reproduction sur l’environnement final restent à faire. |

Pour reproduire le test avec une base jetable vide, appliquer `schema-postgres.sql`, puis définir `CLINIC_PG_URL`, `CLINIC_PG_USER`, `CLINIC_PG_PASSWORD` uniquement pour le processus de test et exécuter :

```powershell
mvn -Pdev -Dtest=PostgreSqlSchemaIntegrationTest test
```

Ce test `RESOURCE_LOCAL` a été exécuté et vérifie PostgreSQL/JDBC/Hibernate/JPQL. Le smoke séparé WildFly vérifie aussi JTA/JNDI et le démarrage de la WAR `prod` dans une configuration isolée; l’installation cible permanente reste à reproduire.

## 8.9 Checklist de production

- [x] Profil `prod` choisit `ClinicDS`, `validate`, SQL off, seed/démo off et cookie `Secure`.
- [x] Schéma de référence créé dans `src/main/resources/db/schema-postgres.sql`.
- [x] Test opt-in PostgreSQL créé; driver PG utilisé en scope test.
- [x] Builds propres dev/prod après le correctif : 90 tests réussis lorsque les deux tests PostgreSQL opt-in sont activés; sans la variable, 2 tests sont ignorés.
- [x] Driver déployé et chargé sur WildFly 42 isolé; `ClinicDS` a réussi `test-connection-in-pool`.
- [x] `schema-postgres.sql` appliqué à une base de test; test PostgreSQL opt-in 1/1 réussi et Hibernate `validate` démarré dans WildFly.
- [x] WAR `prod` déployée sur le WildFly isolé et JNDI résolu.
- [ ] API smoke complet avec compte actif : login valide, planning, réservation, annulation et logout. Le smoke anonyme/CSRF et les refus ont été testés; le compte manque.
- [ ] TLS/HTTPS terminé et cookie `Secure` inspecté depuis un vrai client HTTPS.
- [ ] Journaux vérifiés; aucune donnée de patient, secret ou trace interne ne part dans les réponses.
- [ ] Procédure sauvegarde/restauration PostgreSQL écrite et répétée.
- [ ] Parcours visuel des JSP vérifié sur navigateur.

Les détails d’état/evidence se trouvent également dans [PRODUCTION_CHECKLIST.md](../PRODUCTION_CHECKLIST.md); les commandes de lancement globales sont dans [README.md](../README.md). Le présent dossier contient la raison de chaque élément et le flux de production.

## 8.10 Comment présenter l’étape 8 au professeur

> « Le profil dev utilise H2; le profil prod sélectionne `ClinicDS` et demande à Hibernate de valider le schéma. J’ai appliqué le script à une base PostgreSQL 17.9 jetable, et le test JPA/JPQL a réussi. J’ai aussi déployé le driver, configuré `ClinicDS` dans un WildFly 42 isolé, testé la connexion, puis démarré la WAR prod avec `validate`. Les lectures REST, le bootstrap CSRF et les refus attendus ont répondu correctement. Le compte de test n’existait pas, donc je n’annonce pas un login réussi ni un logout REST. Ce test local ne configure pas un serveur de production : secrets, HTTPS, sauvegardes et compte staff doivent encore être fournis et vérifiés. »

### Questions possibles — étape 8

| Question | Réponse courte | Exemple du dépôt |
|---|---|---|
| Pourquoi ne pas laisser Hibernate créer le schéma prod ? | On veut que le déploiement ne modifie pas silencieusement la structure; `validate` signale une différence. | `clinic.schema.action=validate` dans `prod`. |
| Pourquoi PostgreSQL n’est-il pas `provided` dans la WAR ? | Le driver appartient au serveur; éviter un driver concurrent dans le WAR simplifie le module et le cycle WildFly. | POM: pgJDBC est `test`, checklist: installation serveur distincte. |
| Que fait JNDI ? | Donne à l’application un nom logique de ressource configurée par le serveur. | `clinicPU` demande `java:/jboss/datasources/ClinicDS`. |
| Pourquoi ne pas stocker le mot de passe dans le POM ? | Le POM est versionné et diffusé; les secrets doivent être gérés par l’environnement serveur. | La configuration prod n’inclut aucune valeur de secret. |
| WAR ou JAR exécutable ? | WAR est le paquet Web déployé dans un serveur Jakarta EE. | `pom.xml` a `packaging=war`; WildFly héberge le WAR. |
| Un `mvn verify` prouve-t-il le déploiement PG ? | Non; il prouve build/tests/packaging, pas datasource, réseau, schéma ou serveur. | Les tests PG sont opt-in; le test WildFly est indépendant. |

### Critère de fin — étape 8

Ne marquer la production « vérifiée » qu’après connexion authentifiée à PostgreSQL, application du script/migration, driver et `ClinicDS` actifs dans WildFly, démarrage de la WAR prod avec `validate`, puis requêtes HTTP réussies et logs vérifiés. Tant que ces preuves manquent, le statut reste partiel.

## 9. Architecture finale et communications

| Couche | Entrée | Mission | Sortie / destinataire |
|---|---|---|---|
| Client Web ou REST | URL, formulaire/JSON, cookie, token | Demande une lecture ou une opération. | HTTP vers WildFly. |
| WildFly / Undertow / RESTEasy | HTTP | Route vers Servlet ou Resource; instancie composants Jakarta EE. | Invocation Java. |
| Filtres | Requête et session | UTF-8, rôle/session et CSRF selon méthode. | Continue ou refuse avant le contrôleur. |
| Servlet / Resource | Données HTTP | Convertit le transport en appel applicatif; Resource convertit DTO. | Service partagé. |
| Service CDI/EJB | DTO/domaine et Actor | Valide règles métier, autorisation, transaction et orchestration. | Dépôts/objets domaine. |
| Repository | Requête métier / EntityManager | JPQL et opérations JPA paramétrées. | Hibernate/JDBC. |
| WildFly datasource/JNDI | Demande de connexion JPA | Pool et driver configurés côté serveur. | Connexion H2 dev ou PostgreSQL prod. |
| Retour | Résultat domaine | Projection DTO puis JSON, ou attributs Servlet/JSP pour Web. | HTTP response au client. |

## 10. Flows synthétiques de bout en bout

### Flow WEB

`Navigateur → HTTP formulaire → Encoding/Security/CSRF filters → Servlet → Service → Repository → JPA/datasource → modèle → Service → Servlet → attributs request → JSP/JSTL → HTML → navigateur.`

Chaque flèche transporte soit des valeurs de formulaire/session, soit un résultat domaine, puis une représentation HTML. La JSP présente les résultats; elle ne décide pas du chevauchement ou de l’autorisation.

### Flow REST

`Client → HTTP/JSON/cookie/token → RESTEasy → Filter → Resource → DTO → Service partagé → Repository/JPQL → JPA → datasource → PostgreSQL/H2 → DTO → JSON/status → Client.`

Le filtre intercepte l’identité/CSRF selon l’opération; la Resource garde la responsabilité du protocole, le Service celle du métier. Les erreurs suivent `Exception → ApiExceptionMapper → HTTP + ErrorResponseDto`.

### Flow TEST

`Maven → Surefire → JUnit → (Mockito OU vrais JPA/H2 OU HTTP Jersey/Grizzly OU PostgreSQL opt-in) → assertions → rapport.`

Le choix entre mock et vrai composant définit la portée de la preuve. Le résultat ne vaut que pour ces composants, cette configuration et cette base.

### Flow CONCURRENCY

```text
Thread A ─┐
          ├→ verrou médecin → vérifier disponibilité/overlap → insérer ou conflit
Thread B ─┘
```

Le verrou d’une ligne commune sérialise deux réservations du même médecin; après le commit du gagnant, le deuxième contrôle lit le rendez-vous existant. Les tests utilisent deux transactions réelles H2. Le comportement PostgreSQL doit être répété avec le test PG ou le serveur de production avant d’affirmer cette preuve pour la base cible.

### Flow PRODUCTION

`Maven -Pprod → WAR → WildFly → JAX-RS/Servlet/CDI/JTA/JPA → ClinicDS JNDI → pgJDBC → PostgreSQL → réponse HTTP.`

Maven choisit les valeurs; WildFly doit fournir les composants serveur et les connexions. L’application n’inclut pas les secrets. Le script SQL précède la validation JPA et la première requête.

## 11. Décisions et compromis

| Choix | Avantage | Alternative écartée | Limite / preuve manquante |
|---|---|---|---|
| Une couche Service partagée par Web et REST | Une règle de réservation à corriger/tester. | Réécrire les vérifications dans les Resources. | REST doit être revalidé dans le conteneur après ajout de nouvelles ressources. |
| Session + CSRF et non token autonome | Réutilise login/rôles existants, sans stockage JWT côté client. | JWT stateless ou comptes patient. | Les clients API mutables gardent cookie et token CSRF; TLS est indispensable en production. |
| H2 pour les tests rapides | Rapide, isolé et simple à recréer. | Dépendre de PostgreSQL pour chaque test de commit. | Différences SQL/verrouillage; donc test PostgreSQL et WildFly requis pour la prod. |
| SQL bootstrap + Hibernate validate | Schéma observable/reproductible et aucun `drop` en prod. | Auto-create ou nouveau framework de migration non présent dans le cours. | Pour les futures évolutions, un historique versionné de migrations est préférable à modifier le bootstrap. |
| Driver de production chargé par WildFly | Un runtime possède une seule version de driver et la WAR est portable. | Mettre le driver dans la WAR. | L’installation serveur est une étape manuelle et doit apparaître dans la checklist. |

## 12. Tableau de traçabilité

| Élément | Étape | Fichier code/config | Documentation principale | Explication présente |
|---|---:|---|---|---|
| JAX-RS prefix/resources | 6 | `RestApplication.java`, `*Resource.java` | `docs/ETAPES_6_7_8.md` §6 | Oui |
| DTO/validation/errors | 6 | `rest/dto/*.java`, `ApiExceptionMapper.java` | §6.4–6.7, 6.11 | Oui |
| Login/session/CSRF REST | 6 | `AuthResource`, `StaffSessions`, `CsrfFilter` | §6.6, 6.9–6.10 | Oui |
| API client requests | 6 | `http/clinic.http` | §6.12 | Oui |
| API contract | 6 | `docs/api.md` | §6.12 plus contrats dans §6.7 | Oui |
| Valeur de temps / intervalle | 7 | `TimeRangeTest.java` | §7.3 | Oui |
| Service isolé Mockito | 7 | `AppointmentServiceTest.java` | §7.3–7.4 | Oui |
| Repository réel H2 | 7 | `*IntegrationTest`, `OverlapQueryTest` | §7.3 | Oui |
| Concurrence/CountDownLatch | 7 | `ConcurrentBookingTest.java` | §7.5, Flow concurrence | Oui |
| REST/auth/security tests | 7 | `RestApiHttpIntegrationTest`, `AuthResourceTest`, filtres | §7.3 | Oui |
| PostgreSQL schema/query | 7–8 | `PostgreSqlSchemaIntegrationTest.java` | §7.3, §8.8 | Oui; test opt-in |
| JPA/datasource selection | 8 | `persistence.xml`, profils POM | §8.1–8.3 | Oui |
| Schéma PostgreSQL | 8 | `src/main/resources/db/schema-postgres.sql` | §8.4 | Oui |
| Driver et datasource WildFly | 8 | driver scope test + config datasource serveur externe | §8.5–8.6 | Oui localement dans WildFly isolé; serveur cible durable reste à configurer |
| WAR/Maven | 8 | `pom.xml` | §8.7 | Oui |
| Checklist | 8 | `PRODUCTION_CHECKLIST.md` | §8.9 | Oui |

## 13. Tableau des fichiers des étapes 6–9

| Fichier | Étape | Mission | Utilise / dépend de | Utilisé par | Produit |
|---|---:|---|---|---|---|
| `RestApplication.java` | 6 | Monte JAX-RS `/api` et enregistre les ressources/providers. | API Jakarta EE | WildFly/RESTEasy | Routes REST |
| `DoctorResource.java` | 6 | Liste docteurs, détail, slots, planning. | Doctor/Slot/Appointment Services, DTOs | Client REST | JSON médecin/slot/planning |
| `AppointmentResource.java` | 6 | Réserve ou annule. | `AppointmentService`, DTOs, Actor | Client REST | `201` receipt / `204` |
| `AuthResource.java` | 6 | Login/logout JSON. | `AuthService`, `StaffSessions` | Client REST | identité safe/token / `204` |
| `CsrfResource.java` | 6 | Donne token de la session. | `CsrfTokens` | Client REST | `CsrfTokenDto` |
| `ApiExceptionMapper.java` | 6 | Uniformise exception → réponse. | Exceptions métier, `ErrorResponseDto` | JAX-RS | status + JSON erreur |
| `RestSecurityFilter.java` | 6 | Valide/transmet Actor session pour routes protégées. | `UserService`, Actor | Ressources REST | `SecurityContext` |
| `rest/dto/*.java` | 6 | Définit formes JSON d’entrée/sortie. | Domaine/Service | Resources/JSON-B | objets transport sûrs |
| `StaffSessions.java` | 6 | Établit/invalide session staff partagée. | Servlet Request/Session, CSRF, User | Web et REST login/logout | `Actor`, session, token |
| `LoginServlet.java`, `LogoutServlet.java` | 6 | Réutilisent le helper de session après formulaire. | AuthService/StaffSessions | Navigateur | redirection et session |
| `CsrfFilter.java`, `CsrfTokens.java` | 6 | Protègent méthodes qui modifient l’état. | session HTTP + header/field | Servlet et JAX-RS | continuation ou 403 |
| `AppointmentService.java` | 6–7 | Source unique des règles réservation/annulation/planning. | Authorization, repositories, config | Servlet/Resource | résultat domaine ou exception |
| `http/clinic.http` | 6 | Exemples de vrais appels API. | URL env, routes | Étudiante/REST Client | requests/réponses HTTP |
| `http/http-client.env.json.example` | 6 | Exemple **dev** d’environnement REST Client. | Seed dev | `clinic.http` | variables sans secret prod |
| `docs/api.md` | 6 | Contrat route/status/body spécialisé. | API implémentée | clients/développeur | référence API |
| `AuthResourceTest.java` | 7 | Vérifie adaptation login/logout. | JUnit/Mockito | Maven | assertions et rapport |
| `RestApiHttpIntegrationTest.java` | 7 | Teste Routes/JSON par vrai HTTP local. | Jersey/Grizzly, doubles services | Maven | réponses HTTP observées |
| `AppointmentServiceTest.java` | 7 | Teste règles métier sans DB. | JUnit/Mockito | Maven | résultats unitaires |
| `ConcurrentBookingTest.java` | 7 | Teste deux réservations en parallèle sur H2. | JUnit, H2, threads, latches | Maven | un booking + un overlap |
| `PostgreSqlSchemaIntegrationTest.java` | 7–8 | Valide schéma/JPA/JPQL PostgreSQL si env fournie. | pgJDBC, PostgreSQL, Hibernate | Maven opt-in | test réel ou skip explicite |
| `src/test/resources/META-INF/persistence.xml` | 7 | PUnit locale H2; remplacée par env pour le test PG. | Hibernate test | tests d’intégration | EntityManagerFactory |
| `pom.xml` | 8 | Version Java, dépendances, profils, archive. | Maven/JDK | build CI/local | WAR dev ou prod |
| `src/main/resources/META-INF/persistence.xml` | 8 | PUnit JTA et datasource filtrée. | JNDI et propriétés Maven | WildFly/JPA | configuration `clinicPU` |
| `src/main/resources/clinic.properties` | 8 | Options seed/demo filtrées. | profil Maven | `ClinicConfig`/UI | switches env |
| `src/main/resources/db/schema-postgres.sql` | 8 | Crée tables, relations, clés, checks, index PG. | psql/PostgreSQL | Hibernate validate | schéma relationnel |
| WildFly `ClinicDS` | 8 | Pool de connexions JNDI externe au dépôt. | pgJDBC, URL et secret externe | `clinicPU` | connexions JDBC |
| `PRODUCTION_CHECKLIST.md` | 8 | Suit preuves et TODOs de déploiement. | exécutions réelles | étudiante/prof | statut auditable |
| `docs/ETAPES_6_7_8.md` | 6–9 | Explique les quatre étapes locales, les outils et les flux. | code, tests et preuves de finalisation | viva/développeur | récit technique complet |

## 14. Technologies et relations globales

| Technologie | Pourquoi | Où | Communique avec / produit |
|---|---|---|---|
| Jakarta EE 11 | Contrats standards de Servlet, CDI/EJB, JAX-RS, JPA et transactions. | `pom.xml` provided | WildFly implémente les API au runtime. |
| WildFly 42 / RESTEasy / Undertow | Héberge WAR, HTTP, JAX-RS, CDI/JPA/JTA et JNDI. | runtime hors dépôt | Ressources/API, Servlets et datasource. |
| Maven / profiles | Compile, teste, filtre configuration et package. | `pom.xml` | Sources → rapports/tests → WAR dev/prod. |
| JSON-B | Traduit JSON ↔ DTO Java. | Resources/DTOs | Client HTTP et JAX-RS. |
| JUnit 5 / Mockito | Assertions et isolation des collaborateurs. | `src/test/java` | Maven Surefire, rapports. |
| H2 | Base éphémère rapide pour vrais tests JPA. | test scope + PUnit test | Hibernate/JDBC; ne représente pas PostgreSQL. |
| PostgreSQL 17 | Base relationnelle cible de production. | installation séparée | pgJDBC et datasource WildFly. |
| pgJDBC 42.7.14 | Pilote JDBC Java PostgreSQL. | test scope pour test; externe au WAR en prod | Hibernate/datasource ↔ protocole PG. |
| SQL/JPA/JPQL | Modèle objet et requêtes indépendantes du texte SQL direct dans Service. | entities/repositories/schema | Hibernate transforme JPQL en SQL PostgreSQL/H2. |

## 15. Commandes et installation

| Commande / installation | Pourquoi | Preuve attendue |
|---|---|---|
| `mvn -Pdev clean verify` | Recrée proprement classes, tests et WAR dev. | BUILD SUCCESS, tests sans échec; ne prouve pas PostgreSQL. |
| `mvn -Pprod clean verify` | Vérifie et package les propriétés prod à partir d’un `target` propre. | WAR réglée sur ClinicDS/validate; n’installe pas la datasource. |
| `mvn -Pprod clean package` | Produit WAR prod propre. | `target/clinic-booking.war`; inspecter `WEB-INF/classes/META-INF/persistence.xml`. |
| Installer PostgreSQL 17 ou utiliser serveur administré | Fournir le processus/base cible. | `SELECT version()` avec compte autorisé. |
| Installer pgJDBC dans WildFly | Permet JDBC vers PostgreSQL. | Driver apparaît dans `installed-drivers`. |
| Créer datasource WildFly | Fournit pool et nom JNDI à JPA. | `test-connection-in-pool` réussi et binding ClinicDS. |
| Appliquer `schema-postgres.sql` | Créer structures avant `validate`. | `psql` termine sans erreur; tables/contraintes visibles. |
| Déployer WAR | Lancer l’application dans le conteneur. | Logs WildFly avec déploiement réussi, requêtes HTTP et lecture/écriture DB. |

Une installation n’est prouvée que par l’outil réel : Maven répond `mvn -version`, PostgreSQL `psql --version`/`SELECT version()`, WildFly affiche son démarrage et son endpoint HTTP, et le datasource réussit son test de connexion.

## 16. Problèmes et corrections enregistrés

| Problème | Cause constatée | Correction / action | Vérification |
|---|---|---|---|
| Service PG local refuse `psql -w`. | Le serveur demande un mot de passe et aucun identifiant n’est fourni. | Ne pas contourner le compte; préparer un cluster de test séparé. | Message `fe_sendauth: no password supplied`. |
| `pg_ctl` ne démarre pas le cluster jetable sous Windows. | Le lanceur échoue à créer un restricted token dans ce sandbox. | Le même cluster jetable a démarré directement avec `postgres.exe` lié à `127.0.0.1`; le test et le smoke ont été exécutés puis le processus a été arrêté. | PostgreSQL 17.9 a accepté les requêtes; le service installé sur 5432 n’a pas été modifié. |
| Tests PostgreSQL ne s’exécutent pas par défaut. | URL base et compte dépendent de l’environnement externe. | `@EnabledIfEnvironmentVariable`; pas de secret codé. | JUnit indique explicitement 2 tests skipped si URL absente. |
| Driver absent de la WAR | Le scope Maven est `test`; WildFly doit gérer le driver en production. | Driver déployé séparément dans le WildFly isolé; `ClinicDS` configuré via CLI. | `test-connection-in-pool` a répondu `success`; l’installation sur la cible permanente reste à faire. |
| Échec JAX-RS/erreur de statut | Resources initiales sans constructeur/injection compatible, fetch joins incompatibles avec la validation stricte et erreur métier EJB enveloppée rendue 500. | Constructeur no-arg + injection; requêtes strictes; filtre normalisé; mapper qui reconnaît les erreurs métier enveloppées. | WildFly renvoie 404 JSON pour un médecin absent; `ApiExceptionMapperTest` passe et les deux builds complets passent. |

## 17. Checklist finale de cette étape

- [x] Explications complètes des étapes 6–9 dans le fichier principal de leur groupe.
- [x] Aucun DTO REST n’expose directement une entité JPA.
- [x] API REST réutilise services et authentification de l’application.
- [x] Requêtes exemples `clinic.http` et contrat détaillé `api.md` présents.
- [x] Tests Mockito/HTTP/JPA/concurrence existants décrits selon leur vraie portée.
- [x] Schéma SQL PostgreSQL et deux tests opt-in (schéma/JPQL et concurrence) créés; secrets absents du code.
- [x] Builds dev et prod relancés après le correctif; 90 tests réussis par profil avec les deux tests PostgreSQL activés, aucun échec/erreur/skip.
- [x] WildFly 42 a démarré la WAR prod; API smoke a vérifié CSRF, refus d’authentification et 404 JSON.
- [x] Tests PostgreSQL lancés, schéma appliqué, `PostgreSqlSchemaIntegrationTest` et `PostgreSqlConcurrentBookingTest` réussis; Hibernate `validate` démarré.
- [x] Datasource `ClinicDS` testé et WAR prod déployée dans une instance WildFly isolée.
- [ ] Login/logout REST réussi avec un compte actif; réservation/annulation complète sur ce déploiement.
- [ ] TLS, sauvegarde/restauration et parcours visuel vérifiés.

## 18. Explication globale — du début à la fin

> « Avant ces étapes, la clinique avait ses entités, ses requêtes et les parcours métier Web. À l’étape 6, j’ai ajouté une entrée REST tout en gardant les mêmes services que les Servlets. Les DTOs contrôlent le contrat, le filtre/session protège planning et écritures, et le mapper traduit les erreurs. À l’étape 7, les tests distinguent Mockito, H2, Jersey et les courses concurrentes. À l’étape 8, j’ai appliqué le schéma à PostgreSQL 17.9, exécuté les tests JPA/JPQL et de concurrence, puis démarré la WAR prod dans un WildFly isolé avec `ClinicDS` et Hibernate `validate`. Cette intégration locale est vérifiée, mais le build seul ne prouve pas une production durable : secrets, HTTPS, comptes, sauvegardes et environnement final restent distincts. »

## 19. Préparation orale — questions générales

| Question | Réponse orale courte | Détail/exemple |
|---|---|---|
| Comment les trois étapes sont liées ? | API expose, tests prouvent, production exécute avec sa vraie base. | Resource → service commun; tests couches; WAR + ClinicDS. |
| Comment savez-vous que la réservation ne double pas ? | Deux tests de concurrence H2 et PostgreSQL jetable observent exactement une réservation gagnante dans leur scénario. | `findByIdForUpdate` précède la requête overlap; refaire la preuve sur la base cible durable. |
| Pourquoi plusieurs sortes de tests ? | Chaque test isole une question différente. | Mockito règles, H2 JPQL, Jersey HTTP, PG compatibilité moteur. |
| Comment passe-t-on H2 à PostgreSQL ? | On change datasource serveur/JNDI et on applique un schéma compatible; le code passe par JPA. | Profil `prod` utilise `ClinicDS`, driver JDBC et `validate`. |
| Qu’est-ce qui manque pour dire « production vérifiée » ? | Une connexion PG authentifiée, driver/datasource, validate, WAR sur serveur propre, HTTPS et sauvegardes. | Les items non cochés de `PRODUCTION_CHECKLIST.md`. |
| Comment corrige-t-on une panne runtime ? | Lire les logs depuis la première erreur, séparer build, déploiement, JNDI et DB. | Un `mvn verify` vert n’empêche pas une datasource JNDI manquante. |

## 20. Résumé final et statut

L’API REST comprend le login/logout JSON qui réutilisent `AuthService` et `StaffSessions`; les tests unitaires de ces branches et un smoke HTTP partiel sont documentés. Un client `clinic.http`, un exemple d’environnement dev, un schéma PostgreSQL et un test d’intégration PostgreSQL opt-in sont présents. Le driver pgJDBC reste limité au scope test de l’application et a été déployé séparément au serveur WildFly pour le smoke.

Les builds complets passent avec les deux tests PostgreSQL activés : 90 tests réussis par profil et aucune erreur. Sans la variable, Maven ignore les deux tests PostgreSQL. La WAR `prod` a démarré dans WildFly 42 isolé avec JNDI `ClinicDS`, Hibernate `validate` et les routes REST testées. Le test de concurrence PostgreSQL a aussi réussi sur la base jetable. Cela vérifie une intégration locale reproductible, pas une production durable : compte staff valide, parcours login/logout complet, HTTPS, secrets de production, sauvegarde/restauration et revue visuelle restent distincts.

# 21. Étape 9 — audit final, livraison et préparation du viva

## 21.1 À quoi sert l’étape 9 ?

L’étape 9 est la dernière vérification avant de remettre le projet et de le présenter. Elle ne doit pas ajouter une technologie ou une fonctionnalité pour remplir une liste. Elle vérifie que les étapes 1 à 8 forment un ensemble cohérent : la fonctionnalité existe, les couches communiquent, les tests donnent des preuves, le WAR contient la configuration voulue et les limites sont visibles.

Cette vérification arrive après les étapes précédentes, car il faut avoir du code, des tests, des profils et une API à comparer aux exigences. La faire au dernier moment risquerait de révéler qu’un build dépend de fichiers locaux, qu’une configuration de production n’a jamais démarré ou qu’un test documenté ne correspond plus au code.

**Distinction des documents de référence :** le PDF Project Assignments 2026 définit les critères officiels R1–R12, la remise et le viva. Le Guide Projet Jakarta EE Clinic Appointment Booking décrit le découpage local des étapes, dont l’étape 9, et donne des recommandations adaptées au cas Clinic. Si une recommandation du guide suggère un placement de bean différent du minimum R3, le texte du sujet officiel prévaut; les deux choix sont expliqués sans les confondre. La matrice R1–R12 détaillée est maintenue dans [PRODUCTION_CHECKLIST.md](../PRODUCTION_CHECKLIST.md).

## 21.2 Comment l’étape 9 s’appuie sur les étapes précédentes

| Étape | Ce qu’elle a apporté | Pourquoi l’étape 9 en a besoin |
|---|---|---|
| 1 — squelette | WAR, première Servlet/JSP, accès au personnel, médecins et déconnexion. | Confirmer que la structure Web et l’archive se construisent et se déploient. |
| 2 — persistance | Entités, relations, dépôts, JPA/JPQL et première base de test. | Comparer le modèle, le schéma, les requêtes et le WAR réellement produit. |
| 3 — règles métier | Calcul des créneaux, réservation, annulation, transactions, chevauchement et verrou. | Rejouer la partie difficile et vérifier qu’elle n’a pas régressé. |
| 4 — Web | Formulaires, Servlets, JSP/JSTL, erreurs et redirection POST/Redirect/GET. | Contrôler les routes, les réponses, les tokens et la lisibilité des pages. |
| 5 — sécurité | Authentification, session, rôle, propriété, CSRF et échappement. | Relier chaque contrôle à un fichier, un test et une preuve d’exécution disponible. |
| 6 — REST | Ressources JSON et réutilisation des services Web. | Vérifier le contrat API, les DTOs, les statuts, les permissions et les exemples. |
| 7 — tests | Mockito, H2/JPA, HTTP local, sécurité et concurrence. | Lancer les tests propres et expliquer précisément ce que chaque catégorie prouve. |
| 8 — production | Profil PostgreSQL, schéma SQL, driver, datasource JNDI et WAR `prod`. | Inspecter la configuration empaquetée et distinguer intégration temporaire et production durable. |
| 9 — finalisation | Audit des preuves, checklist, README/PDF, Git et préparation orale. | Décider ce qui est livrable aujourd’hui et ce qui exige encore une action ou un environnement externe. |

## 21.3 Fichiers de l’étape 9 et leur mission

| Fichier / outil | Mission et contenu entrant | Résultat fourni / utilisé par |
|---|---|---|
| `README.md` | Explique le but, les rôles, les prérequis, les commandes, l’architecture, les tests, l’API et les limites. | Un autre développeur peut reconstruire le contexte sans devoir demander une explication orale. |
| `output/pdf/README.pdf` | Version PDF du README pour la remise. | Fichier à soumettre; il est généré et ignoré par Git, il ne remplace pas le README du dépôt. |
| `PRODUCTION_CHECKLIST.md` | Enregistre pour R1–R12 et la livraison le statut, la preuve, la limite et l’action suivante. | Sert de liste de contrôle auditable; une case cochée indique une preuve réelle du périmètre décrit. |
| `AI_USAGE.md` | Consigne les demandes d’aide et les contributions assistées, y compris les modifications de code/tests classées Amber. | Permet de relire l’usage IA et d’expliquer les décisions; l’étudiante reste responsable de comprendre et réviser les changements. |
| `docs/ETAPES_1_2.md`, `docs/ETAPES_3_4_5.md`, présent guide | Expliquent chacun le but, les fichiers, le flux, la technologie, les preuves et les limites du groupe d’étapes. | Soutiennent la revue et la préparation du viva; leur contenu doit rester aligné sur les sources. |
| `docs/api.md`, `docs/erd.md`, `docs/security.md` | Contrat API, modèle de données et carte des contrôles de sécurité. | Références ciblées liées au code; elles évitent de surcharger le README. |
| `pom.xml`, `persistence.xml`, `clinic.properties`, `schema-postgres.sql` | Décrivent compilation, tests, profils et schéma. | Maven filtre la configuration, JPA lit la datasource, WildFly fournit JNDI, PostgreSQL héberge les tables. |
| Git / `git status` / `git log` | Montre quels fichiers sont suivis, modifiés, indexés ou absents de l’historique. | Aide à éviter un tag pointant sur une version incomplète et une remise sans fichiers nécessaires. |

Cette étape n’ajoute pas de classe métier. Elle réutilise Maven/Surefire, les tests, les contrôles statiques, Git, le packaging WAR et la génération PDF. Le travail de l’étape 9 consiste à transformer ces sorties en preuves lisibles et à conserver les éléments non vérifiés comme actions ouvertes.

## 21.4 Vérifications de fin : but, méthode, fichiers et preuve

| Vérification | Pourquoi | Comment et fichiers liés | Preuve actuelle / statut |
|---|---|---|---|
| Build et tests | Détecter compilation cassée ou régression des couches. | `mvn clean test`, `mvn clean package`, `mvn -Pprod clean package`; `pom.xml`, rapports Surefire. | Vérifiés avec `CLINIC_PG_URL` : 90 tests, 0 échec/erreur/skip pour les trois commandes. Sans cette variable, `mvn clean test` détecte 90 tests et en ignore 2. Un snapshot temporaire sans `.git`, `target` ni IDE avait aussi passé `mvn clean package`; il ne s’agit pas d’un checkout Git propre. |
| Contenu du WAR | Vérifier ce qui sera réellement remis/déployé et la configuration filtrée. | Inspecter `target/clinic-booking.war`, `WEB-INF/classes/META-INF/persistence.xml`, `clinic.properties`, `web.xml`, JSP, classes et `WEB-INF/lib`. | Vérifié après build `prod` : 3 552 466 octets, 138 entrées, 86 `.class`, 15 JSP/JSPF, 3 JARs; `ClinicDS`, `validate`, SQL/seed/demo désactivés, `Secure`/`HttpOnly` activés; pgJDBC absent du WAR. |
| Déploiement | Le packaging seul ne prouve pas que WildFly peut démarrer l’application. | Copier le WAR hors IDE vers un serveur; inspecter logs, datasource, routes et erreurs. Références : §§8.5–8.8 et `PRODUCTION_CHECKLIST.md`. | Vérification antérieure dans WildFly 42 isolé sous JDK 25 avec PostgreSQL temporaire. Ce n’est pas le serveur durable de l’enseignant; aucune comparaison de runtime JDK 21 n’a été faite. |
| PostgreSQL | Vérifier le moteur réel, le driver, le schéma, les requêtes JPA, la concurrence et le JNDI. | Appliquer `schema-postgres.sql`, lancer les deux tests opt-in avec les variables documentées, configurer driver/`ClinicDS` sur WildFly. | Les tests schéma/JPA/JPQL et concurrence ont réussi 2/2 sur PostgreSQL 17.9; le smoke local a validé `ClinicDS`/Hibernate `validate`. Secrets et serveur de production restent externes. |
| Web | Prouver les formulaires et le flux navigateur. | Parcourir médecins → créneaux → réservation → confirmation → annulation; vérifier les POST, CSRF, erreurs et redirects; fichiers `*Servlet`, vues JSP, filtres. | Des contrôles HTTP précédents ont exercé une réservation/annulation patient; le parcours visuel complet des rôles/pages reste à faire. |
| REST | Vérifier routes, DTO, statuts, auth/CSRF et contrat publié. | Tests Jersey/Grizzly et client `http/clinic.http`; comparer resources avec `docs/api.md`. | Tests HTTP locaux réussis; smoke WildFly précédent a testé lecture, CSRF, refus d’identifiants inconnus et 404. Aucun compte staff actif n’était disponible pour login/logout REST valide dans ce smoke. |
| Sécurité et validation | Vérifier identité, permissions, entrées et réponses d’erreur. | Revoir `SecurityFilter`, `RestSecurityFilter`, `CsrfFilter`, `AuthorizationService`, DTOs, pages d’erreur, tests de filtres/services. | Code et tests présents; parcours target, cookie après logout, HTTPS et faute interne provoquée sur le serveur restent non vérifiés. Voir §21.7 et `docs/security.md`. |
| Chevauchement et concurrence | Empêcher deux réservations incompatibles et confirmer les bornes temporelles. | Revoir `TimeRange`, `AppointmentService.book()`, le verrou `DoctorRepository.findByIdForUpdate()`, `ConcurrentBookingTest` et `PostgreSqlConcurrentBookingTest`. | Les tests H2 et PostgreSQL jetable obtiennent un booking et un conflit; les frontières et scénarios overlap ont des tests. La base durable reste à vérifier. Voir §21.8. |
| Documentation | Éviter les instructions obsolètes et rendre le projet relançable. | Croiser README, API, ERD, security, checklist, AI_USAGE et trois guides d’étapes avec code/tests. | Les liens Markdown locaux ont été vérifiés; les guides expliquent le rôle de chaque groupe. La note de conception doit toujours être relue et condensée avec les mots de l’étudiante si la consigne du guide s’applique. |
| Git et remise | S’assurer que le tag, le WAR et le PDF décrivent le même état. | Revue `git status`/`git log`, commit cohérent, vérification du tag, puis dépôt des artefacts. | `.gitignore` exclut `target`, IDE et `output/pdf`; l’index/worktree contient encore des fichiers staged, modifiés et non suivis. Aucun commit/tag final ni dépôt LMS n’a été fait. |

## 21.5 Technologies réutilisées par l’étape 9

| Technologie / outil | Rôle à cette étape | Ce qu’elle ne prouve pas seule |
|---|---|---|
| Maven | Relance les phases `clean`, `test` et `package`, puis filtre `dev`/`prod` et construit la WAR. | Un build vert ne prouve ni JNDI, ni serveur, ni base de production. |
| Surefire + JUnit 5 | Exécute les classes de tests et produit les rapports. | Un test skipped n’est pas un test passé; les deux tests PostgreSQL opt-in sont une preuve séparée quand ils sont activés. |
| Mockito | Isole des services/dépendances dans les tests qui en ont besoin. | Ne valide pas une requête JPQL réelle ou un runtime WildFly. |
| H2 | Fournit une base locale réelle pour les tests JPA et une première preuve du scénario concurrent. | Ses résultats ne prouvent pas à eux seuls le comportement de PostgreSQL; le test PostgreSQL opt-in ajoute une vérification distincte. |
| PostgreSQL / pgJDBC | Éprouve le schéma, le mapping, le protocole JDBC et l’intégration de production. | La base temporaire n’est pas le serveur cible durable. |
| WildFly | Héberge le WAR et fournit le runtime Jakarta EE, JTA, JPA, JAX-RS et JNDI. | Un serveur isolé ne prouve ni TLS/secrets opérationnels ni le serveur de remise. |
| Git | Donne l’historique et identifie le contenu exact qui sera versionné/tagué. | Le tag n’existe pas tant qu’il n’est pas créé sur le commit vérifié; un worktree sale n’est pas une release. |
| Markdown/HTML, ReportLab et Poppler | Convertit le README actuel en PDF A4, puis rend chaque page en image pour vérifier la lisibilité et les sauts de page. | Le PDF ne prouve ni le build ni le déploiement; c’est seulement un artefact documentaire. |

### Sens des commandes utilisées

`mvn clean test` : `mvn` lance Maven à partir du `pom.xml`; `clean` efface `target` pour ne pas réutiliser les `.class` ou rapports précédents; `test` compile le code et les tests puis exécute Surefire. Le profil par défaut est `dev`, donc cette commande ne configure pas WildFly. Sans `CLINIC_PG_URL`, le résultat observé est BUILD SUCCESS avec 90 tests détectés, 0 échec/erreur et 2 tests PostgreSQL ignorés. Avec les variables temporaires, les 90 tests s’exécutent et passent.

`mvn clean package` : `package` exécute les phases précédentes, dont les tests, puis assemble `target/clinic-booking.war` avec les valeurs `dev` par défaut. Résultat enregistré : build réussi et WAR créée. Cela ne signifie pas « déployée en production ».

`mvn -Pprod clean package` : `-Pprod` active les valeurs production du POM; `clean` efface l’ancien `target`; `package` teste et crée la WAR filtrée avec JNDI `ClinicDS`, schema `validate` et paramètres de production. La sortie réussie prouve compilation/tests/packaging du profil, pas le secret, le datasource ou le serveur durable.

Le JDK observé pour ces commandes était JDK 25 alors que le compilateur cible Java release 21. Les avertissements `Unsafe`/chargement dynamique de l’agent Mockito n’ont pas fait échouer les commandes. Un snapshot source temporaire propre a passé le build; cela ne remplace pas le build d’un véritable checkout final après commit.

## 21.6 Architecture commune : Web et REST

```text
WEB : navigateur → HTTP → Filter → Servlet → Service → Repository → JPA → base
REST : client JSON → HTTP → JAX-RS/Resource → DTO → Service → Repository → JPA → base
```

Dans les deux parcours, la flèche vers le **Service** transmet une action métier; elle ne déplace pas la règle dans la couche d’entrée. Le Service fait les vérifications requises et demande au **Repository** les opérations de persistance. Le Repository transforme la demande en accès JPA. Au retour, la Servlet prépare les attributs pour une JSP; la Resource transforme la projection en DTO JSON. Cette communication unique rend la réservation et ses validations communes, et évite que l’API et le site acceptent des règles différentes. Les flows détaillés restent aux §§6.5–6.9 et 9–10.

## 21.7 Carte de sécurité : contrôle, emplacement et menace

| Contrôle | Où il est appliqué | Risque réduit / preuve disponible |
|---|---|---|
| Mot de passe BCrypt | `PasswordHasher`, `AuthService`, seeder dev. | Évite le stockage du mot de passe en clair; coût 12 et tests hash/match. |
| Session et renouvellement au login | `StaffSessions`, `LoginServlet`, `AuthResource`. | Réduit la fixation de session; le login établit un nouvel identifiant et renouvelle le token CSRF. |
| Logout | `LogoutServlet`, `AuthResource`, `StaffSessions`. | Invalide la session serveur; tests couvrent les branches, mais le cookie périmé doit encore être vérifié sur la cible. |
| Rôle et ownership | `SecurityFilter`, `RestSecurityFilter`, `AuthorizationService`, services. | Refuse un rôle inadapté et l’accès d’un médecin au planning/profil d’un autre (IDOR). Les filtres et services ont des tests. |
| CSRF | `CsrfTokens`, `CsrfFilter`, `CsrfResource`; champs `_csrf` ou header `X-CSRF-Token`. | Rejette les écritures web/API sans secret lié à la session; tests de filtres et ressources présents. |
| XSS / HTML | JSP et JSTL, notamment `<c:out>`. | Échappe les champs qui réapparaissent dans les pages; la revue visuelle complète reste à faire. |
| Injection de requête | Repositories et JPQL statique à paramètres nommés. | Les valeurs d’entrée ne sont pas concaténées dans la requête; le contrôle du code repository n’a trouvé aucune concaténation JPQL. |
| Stack trace / fuite d’erreur | `ApiExceptionMapper`, pages 403/404/500 et `WebErrors`. | Le client reçoit une erreur contrôlée; la panne interne peut rester dans les logs. Un 500 provoqué sur la cible reste à vérifier. |
| Cookie | `web.xml` et profil Maven filtré. | `HttpOnly=true`; `Secure` est vrai dans la WAR prod et faux en dev HTTP. HTTPS et comportement navigateur prod restent à confirmer. |
| Secrets | Ressources de configuration et serveur externe. | Aucun secret de datasource production n’est enregistré dans le dépôt; les comptes visibles dans la doc sont des comptes de démonstration `dev`. La source de secrets et l’initialisation d’un compte réception réel restent à configurer. |

## 21.8 Rappel de la partie difficile : ce que l’audit doit rejouer

La règle utilise des intervalles semi-ouverts `[start, end)`. Le chevauchement est vrai quand `existing.start < requested.end AND existing.end > requested.start`; les comparaisons strictes autorisent donc deux consultations qui se touchent exactement.

Le flux de `AppointmentService.book()` est : entrée et validation des champs/date → transaction métier → verrou pessimiste de la ligne stable du médecin → contrôle médecin/disponibilité → recherche d’overlap parmi les rendez-vous actifs → persistance → commit. Sans verrou, deux threads peuvent chacun faire `check`, constater l’absence de rendez-vous puis tenter `insert`; la transaction seule n’empêche pas nécessairement ce scénario.

`ConcurrentBookingTest` lance deux threads avec deux `EntityManager`/transactions indépendants et synchronise le démarrage; son résultat attendu et observé est un booking et un conflit. `PostgreSqlConcurrentBookingTest` répète la règle de service sur PostgreSQL 17.9 en créant deux transactions séparées; il observe également une réservation et une exception `OverlapException`. Ce test appelle directement le service : il ne lance pas deux requêtes HTTP simultanées dans WildFly. Les ressources et tests REST vérifient séparément que l’erreur de conflit se mappe en 409. Il existe aussi des tests des intervalles adjacents, même créneau, inclusions et overlap. Ces tests ne remplacent pas la vérification sur la base cible durable. Le détail du test H2 est au §7.5 et dans [ConcurrentBookingTest.java](../src/test/java/tn/clinic/repository/ConcurrentBookingTest.java); le test PostgreSQL est dans [PostgreSqlConcurrentBookingTest.java](../src/test/java/tn/clinic/repository/PostgreSqlConcurrentBookingTest.java).

## 21.9 README, Git, livraison et viva

Le README doit permettre à une personne extérieure au projet de savoir installer le JDK/Maven/WildFly, lancer le build, déployer le WAR, ouvrir l’application, exécuter les tests, appeler l’API et comprendre les limites. Le [README actuel](../README.md) contient ces informations; le PDF est son export pour remise. Les chemins vers les autres documents sont utiles lorsque le dépôt est disponible; le PDF seul reste une vue courte de démarrage.

`.gitignore` exclut `target`, les fichiers IDE, les secrets locaux et `output/pdf`. Les commits racontent l’évolution du projet; le tag `final-submission` doit pointer vers le commit contenant exactement le code, les tests et les documents qui ont été vérifiés. À cette date, le dépôt a des changements staged, modifiés et non suivis; aucun commit/tag final n’a été créé afin de ne pas figer une version incomplète. Une copie temporaire du code a passé le build, mais elle ne remplace pas le build d’un véritable checkout tagué. L’upload LMS et la réservation du viva ne sont pas effectués par ce document.

### 30 questions de viva — réponse courte, explication technique et preuve

Les réponses sont des repères pour réviser, pas un texte à réciter. Les tests cités ont été exécutés localement le 26 novembre 2026; un test de service ou une base temporaire ne prouve pas à elle seule une installation cible complète.

| # / Question | Réponse courte | Explication technique | Fichier / preuve à montrer |
|---|---|---|---|
| 1. Que fait l’application ? | Elle aide une clinique à gérer les rendez-vous. | Un patient choisit un médecin et une disponibilité, réserve ou annule; médecin et réception disposent de fonctions selon leur rôle. Web et REST partagent les services. | `README.md`, Servlets, `docs/api.md`. |
| 2. Quels sont les rôles ? | Patient visiteur, médecin et réception. | Le patient n’a pas besoin de compte; les rôles du personnel sont attachés à une session authentifiée et vérifiés avant les routes protégées. | `Role`, `SecurityFilter`, `docs/security.md`. |
| 3. Combien d’entités ? | Cinq entités JPA. | `User`, `Doctor`, `Specialty`, `AvailabilitySlot` et `Appointment` sont persistées; `AppointmentStatus` est une enum, pas une entité. | `model/`, `persistence.xml`, test repository. |
| 4. Comment fonctionne Doctor → Appointment ? | Un médecin a plusieurs rendez-vous. | `Doctor.appointments` est le côté inverse `@OneToMany(mappedBy="doctor")`; `Appointment.doctor` est le côté propriétaire `@ManyToOne` qui porte la clé étrangère. | `Doctor`, `Appointment`, `docs/erd.md`. |
| 5. Pourquoi Repository ? | Il isole l’accès aux données. | Il centralise `EntityManager` et JPQL, tandis que le service exprime les règles métier. Les paramètres nommés transmettent les valeurs séparément du texte JPQL. | `repository/*`, tests d’intégration H2. |
| 6. Quel est le flux d’une réservation Web ? | Le formulaire arrive à un Service qui valide et persiste. | Navigateur → filtre → Servlet → `AppointmentService` → repositories → JPA/base; puis JSP de confirmation après PRG. | `BookingServlet`, `AppointmentService`, `BookingDoneServlet`. |
| 7. Pourquoi `@Stateless` ? | Pour les services qui ne gardent pas un état de conversation. | Le conteneur EJB gère leur cycle de vie et peut les réutiliser entre appels; l’état propre à un patient n’est pas stocké dans ces beans. | `AuthService`, `DoctorService`, `SlotService`. |
| 8. Pourquoi `@SessionScoped` ? | Pour conserver le brouillon pendant la session Web. | `BookingDraft` garde temporairement les choix entre plusieurs requêtes; il est CDI, sérialisable et distinct d’un `Appointment` sauvegardé. | `BookingDraft`, formulaire de réservation. |
| 9. Pourquoi `@Singleton` ? | Pour une configuration partagée et le démarrage unique du seeder. | `ClinicConfig` fournit horloge/paramètres communs; `DataSeeder` initialise les données dev au démarrage et utilise une transaction adaptée. | `ClinicConfig`, `DataSeeder`. |
| 10. Pourquoi `AppointmentService` est CDI ? | Il est actuellement `@ApplicationScoped` et utilise Jakarta Transactions. | Ce service central partagé par Web/REST utilise l’injection CDI et des méthodes `@Transactional`; le R3 officiel est également satisfait par les EJB `@Stateless` présents. | `AppointmentService`, `docs/ETAPES_3_4_5.md`, checklist R3. |
| 11. Pourquoi `@Transactional` ? | Pour que les étapes d’une opération métier réussissent ou échouent ensemble. | Dans `book()`, verrou, vérification de disponibilité, recherche d’overlap et insertion appartiennent à la même transaction; une exception déclenche le rollback requis. | `AppointmentService.book`, tests service et concurrence. |
| 12. Quelle est la règle de chevauchement ? | Deux intervalles se croisent si `existing.start < requested.end` et `existing.end > requested.start`. | Les intervalles sont semi-ouverts `[début, fin)`, donc deux rendez-vous qui se touchent à la frontière sont autorisés. | `TimeRange`, JPQL de `AppointmentRepository`, tests overlap. |
| 13. Pourquoi verrouiller le médecin ? | Pour donner aux demandes concurrentes une même ligne stable à verrouiller. | `findByIdForUpdate()` prend un verrou pessimiste avant le contrôle d’overlap et l’insertion; les opérations d’un médecin sont ainsi sérialisées dans ce flux. | `DoctorRepository.findByIdForUpdate`, `AppointmentService.book`. |
| 14. Que se passe-t-il lors de deux réservations simultanées ? | Une réussit, l’autre rencontre un conflit. | Deux EntityManagers/transactions utilisent le même médecin et créneau; les tests H2 et PostgreSQL 17.9 jetable ont observé un `BOOKED` et un `OVERLAP`. | `ConcurrentBookingTest`, `PostgreSqlConcurrentBookingTest`; rapports Surefire. |
| 15. Pourquoi garder un rendez-vous si sa disponibilité est supprimée ? | Pour éviter d’effacer silencieusement une réservation déjà connue. | Le service conserve le rendez-vous `BOOKED` et pose `receptionActionRequired=true`; la réception doit contacter le patient et annuler ou replanifier. L’alternative simple serait de refuser la suppression, ce qui protège le planning mais empêche la correction immédiate de disponibilité. | `AvailabilityService`, `Appointment.receptionActionRequired`, tests `AvailabilityServiceTest`; choix à expliquer au professeur. |
| 16. Comment le code d’annulation est-il généré ? | Un code opaque permet au patient de retrouver son rendez-vous. | Le générateur produit le code transmis après réservation; le dépôt le recherche ensuite et l’interface ne demande pas un compte patient. Éviter de traiter le code comme une donnée affichable publiquement. | `CodeGenerator`, `AppointmentService`, `BookingDoneServlet`. |
| 17. Quelle est la limite d’annulation ? | Le patient peut annuler jusqu’à une heure avant le début. | Le service calcule l’échéance à partir du début du rendez-vous et de l’horloge injectable; il refuse la demande tardive même si l’interface est contournée. | `AppointmentService`, `ClinicConfig`, tests de service. |
| 18. Comment fonctionne le login ? | Le personnel est authentifié avant de recevoir un acteur de session. | Email normalisé, compte actif et BCrypt vérifiés; au succès le code renouvelle l’identifiant de session et le jeton CSRF. Le login valide n’a pas été fini en HTTP sur la WAR locale faute de compte staff disponible. | `AuthService`, `PasswordHasher`, `LoginServlet`, `AuthResourceTest`. |
| 19. Comment fonctionne le logout ? | La session du personnel est invalidée. | Les handlers retirent l’identité et invalident la session; les tests isolés couvrent les branches, mais l’accès avec l’ancien cookie n’a pas été rejoué sur le serveur cible. | `LogoutServlet`, `AuthResource`, `AuthResourceTest`. |
| 20. Comment fonctionne CSRF ? | Une écriture doit renvoyer le jeton de sa session. | Le jeton aléatoire est lié à la session et comparé par le filtre pour les méthodes qui changent l’état; l’API le transmet dans `X-CSRF-Token`. | `CsrfTokens`, `CsrfFilter`, `RestSecurityFilterTest`, smoke 403 sans jeton. |
| 21. Comment empêcher un médecin d’accéder aux données d’un autre ? | Le rôle et la propriété sont vérifiés avant de retourner la donnée. | Le filtre protège la route; `AuthorizationService` et les services contrôlent que l’identifiant médecin demandé appartient à l’acteur connecté, ce qui réduit l’IDOR. | `AuthorizationService`, `AppointmentService.scheduleFor`, tests d’autorisation. |
| 22. Pourquoi utiliser des DTO ? | Pour maîtriser les champs de l’API. | Un DTO évite d’exposer toutes les colonnes et associations JPA, dont les champs internes ou chargements lazy; la Resource convertit projection/entrée vers DTO. | `rest/dto/*`, `*Resource`, `docs/api.md`. |
| 23. Pourquoi HTTP 201 ? | Une réservation REST qui crée une ressource renvoie `201 Created`. | La réponse signale la création et peut indiquer le nouvel emplacement avec `Location`; elle n’est pas employée pour chaque opération, par exemple une erreur de validation. | `AppointmentResource`, `AppointmentResourceTest`, API REST. |
| 24. Comment le JSON est-il validé ? | La Resource valide la structure, puis le Service valide la règle métier. | Contraintes Jakarta Validation vérifient présence/format/limites; le Service revalide les règles qui doivent rester vraies même si l’appel vient d’une autre interface. | DTO de requête, Resource, `AppointmentServiceTest`, tests HTTP. |
| 25. Comment les exceptions deviennent-elles des réponses JSON ? | Un mapper traduit une erreur connue en statut et corps contrôlés. | Les exceptions métier comme not found ou overlap sont mappées, y compris si le conteneur les enveloppe; une erreur inconnue ne doit pas révéler sa stack trace au client. | `ApiExceptionMapper`, `ApiExceptionMapperTest`, `RestApiHttpIntegrationTest`. |
| 26. Pourquoi H2 ? | Il permet des tests JPA locaux rapides et reproductibles. | Hibernate crée une base mémoire où les tests exécutent les entités et JPQL réelles; contrairement à Mockito, il teste la persistance, mais H2 ne remplace pas PostgreSQL. | `clinicTestPU`, tests `repository/*IntegrationTest`. |
| 27. Pourquoi PostgreSQL ? | C’est le moteur cible de production du projet. | Le driver, le schéma, les requêtes et une réservation concurrente ont été vérifiés sur PostgreSQL 17.9 temporaire; cela ne prouve pas le serveur durable de remise. | `schema-postgres.sql`, deux `PostgreSql*Test`, checklist. |
| 28. Que prouvent les tests ? | Chaque famille répond à une question différente. | Mockito isole une décision; H2 exécute JPA; Jersey/Grizzly teste l’HTTP local; PostgreSQL vérifie le moteur. Trois commandes Maven complètes ont exécuté 90 tests sans échec quand la base opt-in était configurée. | §7.3, rapports `target/surefire-reports`, checklist R8. |
| 29. JDK 25 a-t-il causé XNIO ? | La causalité n’est pas établie. | `XNIO001001` n’a pas été reproduit lors du smoke sous JDK 25; le projet compile en release 21, mais aucun JDK 21 n’est disponible sur cette machine pour comparer. | Checklist R1, logs du smoke antérieur, `mvn -version`. |
| 30. Que reste-t-il avant la remise ? | Nettoyer et valider un commit final dans l’environnement exigé. | Il faut JDK 21, checkout propre, parcours Web/REST/authentifiés, secrets/TLS et base durables vérifiés, revue Git, commit/tag, puis dépôt et répétition du viva; aucune preuve manquante ne doit être inventée. | `PRODUCTION_CHECKLIST.md`, `README.md`, état Git courant. |

Ces formulations sont des pistes de compréhension. Pour le viva, l’étudiante doit savoir ouvrir le fichier, expliquer la méthode et répondre sans lire ce texte; l’aide IA n’est pas utilisée pendant l’épreuve.

### Expliquer les décisions « comme au professeur »

| Décision | Problème et option alternative | Choix, conséquence et preuve |
|---|---|---|
| Services partagés | Éviter une réservation codée deux fois dans Servlet et Resource. Alternative : recopier les contrôles à chaque entrée. | Web/REST délèguent à `AppointmentService`; une correction du métier s’applique aux deux interfaces. |
| CDI `@ApplicationScoped` pour `AppointmentService` | Le guide peut proposer un EJB stateless pour un service; le CDI permet ici d’utiliser la transaction Jakarta Transactions sur une classe CDI. | Le R3 officiel est couvert par les autres beans EJB `@Stateless` et par le service annoté `@Transactional`; `docs/ETAPES_3_4_5.md` explique ce choix. |
| `BookingDraft @SessionScoped` | Une requête HTTP ne conserve pas automatiquement les sélections du formulaire. Alternative : mettre tout l’état dans des paramètres cachés. | Le brouillon vit le temps de la session et n’est pas persisté avant confirmation; preuve dans `BookingDraft`. |
| DTO plutôt qu’entité JSON | Une entité peut contenir des champs sensibles et des relations lazy. | Contrat de champs explicite dans `rest/dto`; conversion au bord REST. |
| Paramètres JPQL nommés | Concaténer le texte d’entrée peut modifier la requête. | Requêtes constantes et `.setParameter`; les valeurs utilisateur restent des données. |
| H2 + PostgreSQL opt-in | Un seul type de test ne donne pas les deux preuves. | H2 rend les tests courants rapides; PostgreSQL vérifie les différences moteur, mais exige un environnement dédié. |
| `validate` en prod | `update` pourrait changer le schéma au démarrage sans migration contrôlée. | Le schéma se prépare séparément; l’application valide et s’arrête si le mapping ne correspond pas. |
| Pas de tag dans un worktree incomplet | Un tag sur un ancien HEAD omettrait les changements non commités. | Attendre le commit vérifié est l’action sûre; aucun tag n’est déclaré actuellement. |

## 21.10 Ce qui est terminé et ce qui reste ouvert

- [x] Explications des étapes 6–9 réunies dans ce guide sans retirer les détails antérieurs.
- [x] Étape 9 expliquée : but, dépendances, fichiers, vérifications, technologies, architecture, sécurité, README, Git et viva.
- [x] README documente chaque classe de test; le présent guide renvoie à la carte détaillée des tests du §7.3.
- [x] `mvn clean test`, `mvn clean package` et `mvn -Pprod clean package` ont réussi avec les deux tests PostgreSQL opt-in activés : 90 tests, aucun échec/erreur/skip. Sans PostgreSQL, 2 tests sont ignorés.
- [x] WAR prod inspectée et README PDF généré/rendu.
- [ ] Refaire le build depuis le vrai checkout Git final et l’environnement JDK/serveur exigé.
- [ ] Parcourir visuellement le site complet; exercer login/logout REST valide et l’API complète avec un compte autorisé.
- [x] Tester la concurrence sur PostgreSQL jetable; [ ] rejouer sur PostgreSQL durable, vérifier HTTPS/cookies, configurer les secrets et le premier compte réception, documenter/tester backup/restore.
- [ ] Nettoyer/revoir l’historique final, committer l’état vérifié, créer `final-submission`, puis déposer le WAR/PDF et préparer le viva.

Ne pas confondre la liste ci-dessus avec un feu vert de remise : la checklist globale et la matrice R1–R12 de [PRODUCTION_CHECKLIST.md](../PRODUCTION_CHECKLIST.md) restent l’endroit où les preuves officielles et les éléments externes sont suivis.

## 21.11 Matrice finale de l’étape 9

Les statuts ci-dessous décrivent l’étape 9 au 26 novembre 2026; `COMPLET` s’applique seulement à la preuve indiquée, pas à une mise en production générale.

| Exigence de finalisation | Implémentation / fichier | Test ou preuve | Documentation | Statut |
|---|---|---|---|---|
| Build et tests du code actuel | Maven `pom.xml` et sources | 90 tests; builds dev/prod réussis avec tests PostgreSQL activés; la suite sans PostgreSQL ignore 2 tests | README et §21.4 | COMPLET |
| Rebuild d’un vrai checkout Git final | Commit et tag vérifiés | Non exécuté car le worktree est encore modifié | Checklist et §21.9 | NON VÉRIFIÉ |
| Inspecter la WAR production | `target/clinic-booking.war` | Archive, classes, JSP, bibliothèques et propriétés prod inspectées | Checklist et §21.4 | COMPLET |
| Déployer sur le serveur cible | WildFly/PostgreSQL externes | Smoke antérieur sur instance isolée; pas de serveur durable | `PRODUCTION_CHECKLIST.md` | PARTIEL |
| Vérifier sécurité et parcours complets | Filtres, services, resources et vues | Tests présents; comptes/runtime/HTTPS/visuel incomplets | `docs/security.md`, §§6 et 21.7 | PARTIEL |
| Vérifier le cœur concurrence | `AppointmentService`, repository et verrou médecin | H2 et PostgreSQL jetable : deux transactions concurrentes, une réussite; base cible durable à vérifier | §§7.5 et 21.8 | PARTIEL |
| Préparer les documents | README, guides, API, ERD, AI_USAGE, checklist et PDF | Liens locaux contrôlés; PDF A4 de quatre pages rendu/inspecté | README et checklist | COMPLET |
| Finaliser Git et la remise | Git, tag, LMS, réservation viva | Worktree contient changements; aucun tag/dépôt LMS/réservation établi | Checklist et §21.9 | NON FAIT |
