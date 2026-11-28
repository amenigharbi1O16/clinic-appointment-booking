# Clinic Appointment Booking

**Statut du 28 novembre 2026 :** l’application complète (parcours public et recherche rapide sans compte patient, portail Médecin avec planning chronologique, portail Réception incluant réservation guichet `/reception/book`, replanification atomique `/reception/reschedule` sur conflit `RECEPTION_ACTION_REQUIRED`, création dédiée Doctor/Reception `/reception/users` avec listes séparées, isolation stricte des menus après login, sécurité/IDOR, API REST, UI SaaS médicale unifiée sans scriptlets, gestion d’erreurs EJB/HTTP) est implémentée sur la branche unique `main` et vérifiée par tests Maven (126 détectés : 124 réussis, 2 opt-in PostgreSQL ignorés), par exécution réelle sur WildFly 42 en profil `dev` (69 vérifications HTTP/REST passées, 0 erreur applicative sur 22 235 lignes dans `server.log`) et par inspection visuelle Edge headless CDP (desktop `1440x900` et mobile `390x844`, aucun débordement horizontal). L’inspection interactive Chrome (`DevToolsActivePort` absent sur cet hôte), le runtime WildFly `prod` sur PostgreSQL/`ClinicDS` cible, la comparaison sous JDK 21 (absent localement), TLS/HTTPS et le tag Git final `final-submission` restent à vérifier sur l’environnement cible et sont marqués en conséquence dans `PRODUCTION_CHECKLIST.md`.

## Ce que fait l’application

Clinic Appointment Booking est une application web Jakarta EE 11 entièrement dynamique et pilotée par base de données (aucune donnée factice codée en dur hormis les comptes de démonstration en `dev` lorsque `clinic.seed.enabled=true`). Un patient anonyme peut consulter les médecins actifs, voir les créneaux disponibles, réserver sans créer de compte et annuler avec un code de confirmation. Un médecin connecté accède uniquement à son espace interne (aucun menu patient affiché) pour gérer ses disponibilités et consulter son propre planning. Si une modification ou suppression de disponibilité découvre un rendez-vous futur, celui-ci passe immédiatement en statut `RECEPTION_ACTION_REQUIRED` et disparaît des créneaux/plannings actifs `BOOKED`. Le personnel de réception accède uniquement à son espace interne pour réserver pour un patient, annuler ou replanifier atomiquement un conflit (`RESCHEDULED` + nouveau `BOOKED`), et créer/gérer des comptes Médecin et Réception via des formulaires et listes dédiés. Une API REST JSON expose les mêmes règles métier que le site.

## État vérifié et limites connues

| Domaine | État actuel | Preuve ou limite |
|---|---|---|
| Plateforme et WAR | Jakarta EE 11, Maven et packaging WAR configurés (`maven-dependency-plugin` + `byte-buddy-agent` pour Surefire). | `mvn clean test` et `mvn clean package` passent en local sous JDK 25 (`--release 21`); un vrai checkout Git propre reste à vérifier après commit. |
| Modèle et persistance | Cinq entités JPA, cycle à 4 statuts (`BOOKED`, `RECEPTION_ACTION_REQUIRED`, `RESCHEDULED`, `CANCELLED`), lien optionnel `rescheduledTo`, requêtes JPQL nommées et Criteria paramétrés. | `src/main/java/tn/clinic/model`, repositories et [ERD](docs/erd.md). |
| Réservation, conflits et replanification | Validation, vérification des disponibilités, intervalles semi-ouverts, verrou du médecin, transition automatique vers `RECEPTION_ACTION_REQUIRED` si disponibilité retirée, et replanification atomique `rescheduleForReception`. Seuls les `BOOKED` occupent le planning/les créneaux. | `AppointmentService`, `AvailabilityService`, `TimeRange`, tests H2 (`ConcurrentBookingTest`) et vérification HTTP/REST sur WildFly 42 (`dev`); les deux tests PostgreSQL opt-in sont ignorés sans `CLINIC_PG_URL`. |
| Web et sécurité | Servlets/JSP/JSTL sans scriptlets, UI partagée (`style.css`, `app.js`, 4 layouts JSPF), isolation des menus post-login (aucun menu patient en mode `DOCTOR`/`RECEPTION`), `/reception/book`, `/reception/reschedule`, formulaires dédiés et listes séparées sur `/reception/users`, normalisation d’URL dans `SecurityFilter`, masquage du code d’annulation pour `DOCTOR` et du nom patient sur `/cancel?code=...`, CSRF et BCrypt. | Tests unitaires/filtres + 69 vérifications HTTP/REST sur WildFly 42 (`dev`) + inspection visuelle Edge headless desktop/mobile (`1440x900`, `390x844`); Chrome interactif non connecté (`DevToolsActivePort` absent). |
| API REST | Routes JAX-RS, DTO JSON, sessions, CSRF et erreurs HTTP documentées. | [Contrat API](docs/api.md), [chemins de requête](docs/request-path.md), tests Jersey/Grizzly et vérification live sur WildFly 42 (`dev`, login/schedule/IDOR/booking/409/cancel/logout). |
| PostgreSQL / WildFly | Déploiement `dev` (H2 `ExampleDS`) actif et vérifié sur WildFly 42 sous JDK 25 (`server.log` sans erreur). | Cette instance WildFly locale n’a ni le module driver PostgreSQL ni `ClinicDS` configurés, et les identifiants PostgreSQL 17 ne sont pas fournis : le runtime `prod` WildFly/PostgreSQL reste **NON VÉRIFIÉ** dans cette passe. |
| Livraison | Documentation complète (`architecture.md`, `request-path.md`, `step-5-security.md`, checklist, `AI_USAGE.md`) et `output/pdf/README.pdf` régénéré. | Modifications consolidées et poussées sur la branche unique `main` (branche temporaire supprimée); le tag `final-submission` et la remise LMS restent à exécuter après vérifications sur le serveur cible PostgreSQL/JDK 21/HTTPS. |

Les vérifications runtime actuelles (69 contrôles Web + REST) ont été exécutées sur WildFly 42.0.0.Final en profil `dev` (`ExampleDS`) sous JDK 25. Aucun contrôle n’a pu comparer l’exécution sur JDK 21 ni valider le serveur cible PostgreSQL/HTTPS. Voir les preuves et limites exactes dans [la checklist](PRODUCTION_CHECKLIST.md).

## Rôles

| Rôle | Mission dans l’application | Contrôle principal |
|---|---|---|
| Patient (visiteur) | Consulter les créneaux, réserver et annuler avec le code reçu. | Parcours public; il n’a pas de compte `User`. |
| `DOCTOR` | Gérer ses disponibilités et afficher son planning. | Filtre de route, contrôle du rôle et vérification que le médecin demandé appartient au compte connecté. |
| `RECEPTION` | Réserver pour un patient, gérer les comptes du personnel et traiter les rendez-vous à vérifier. | Filtre de route et vérification métier dans les services. |

Les comptes et mots de passe ci-dessous ne sont que des exemples locaux créés par le seeder du profil `dev`. Ils ne sont pas pour la production : `-Pprod` désactive le seeder et l’affichage des identifiants de démonstration.

| Email de démonstration | Mot de passe local | Rôle |
|---|---|---|
| `doctor@clinic.test` | `doctor123` | `DOCTOR` |
| `reception@clinic.test` | `reception123` | `RECEPTION` |
| `sara@clinic.test` | `doctor123` | `DOCTOR` |
| `youssef@clinic.test` | `doctor123` | `DOCTOR` |

## Architecture et circulation des données

```mermaid
flowchart LR
    Browser["Navigateur"] --> Filter["Filtres HTTP"] --> Servlet["Servlet"] --> Service["Service métier"]
    Client["Client API"] --> Rest["Resource JAX-RS"] --> Service
    Service --> Repository["Repository"] --> EM["EntityManager / JPA"] --> DB["H2 ou PostgreSQL"]
    Service --> Servlet --> JSP["JSP + JSTL"] --> Browser
    Service --> Rest --> DTO["DTO JSON"] --> Client
```

Les filtres contrôlent la requête avant qu’elle atteigne le parcours protégé. Une Servlet traduit le formulaire HTTP en appel de service et choisit la JSP de réponse; une resource REST fait le même travail pour JSON. Le service applique les règles métier, puis appelle un repository pour lire ou écrire les entités. Le repository utilise `EntityManager`; il ne décide pas si l’action est permise. Les JSP n’exposent pas directement les entités JPA et les réponses REST utilisent des DTO.

### CDI, EJB et transactions réellement employés

| Annotation / classe | Pourquoi elle est utilisée ici |
|---|---|
| `@Stateless` — `AuthService`, `DoctorService`, `SlotService` | Beans EJB sans état métier de conversation entre deux appels. Le conteneur peut les réutiliser et gérer leurs dépendances; ces services répondent aussi au minimum demandé pour le bean stateless. |
| `@SessionScoped` — `BookingDraft` | Garde temporairement les choix du formulaire de réservation entre plusieurs requêtes du même navigateur. C’est un brouillon de session, pas un rendez-vous enregistré; le bean implémente `Serializable` pour respecter le contrat du scope. |
| `@Singleton` — `ClinicConfig`, `DataSeeder` | `ClinicConfig` expose une configuration commune et stable; le seeder est une instance unique déclenchée au démarrage et ne peuple les données qu’en `dev`. |
| `@Transactional` — méthodes d’écriture de `AppointmentService`, `AvailabilityService`, `UserService` | Le conteneur ouvre/termine la transaction autour de l’opération métier. Pour `book()`, le verrou, les contrôles et l’insertion restent dans la même transaction; un échec annule l’écriture partielle. |
| `@TransactionAttribute(REQUIRED)` — `DataSeeder.seed()` | Transaction EJB à l’initialisation; les opérations du seeder participent à une transaction déjà active ou en démarrent une. Ce n’est pas la transaction de réservation. |
| `@Inject` | Relie un service à ses repositories, validateurs ou autres services sans construire ces objets avec `new`; le conteneur gère leurs cycles de vie. |

Le projet emploie aussi des services CDI `@ApplicationScoped` pour les collaborations partagées. `AppointmentService` est volontairement CDI `@ApplicationScoped` et utilise Jakarta Transactions `@Transactional`; il n’est pas annoté `@Stateless`. Le critère officiel R3 demande la présence des scopes et des transactions, et cette architecture y répond avec plusieurs beans réels. Le guide du projet peut proposer un placement différent; cette proposition n’est pas à confondre avec le texte normatif du devoir.

## La règle métier difficile : disponibilité et chevauchement

Un créneau est représenté par l’intervalle **`[début, fin)`** : le début est inclus et la fin exclue. Deux rendez-vous se chevauchent si `existing.start < requested.end AND existing.end > requested.start`. Les comparaisons strictes autorisent donc deux rendez-vous adjacents, par exemple 09:00–09:30 et 09:30–10:00.

Lors d’une réservation, `AppointmentService.book()` valide la requête, prend un verrou pessimiste sur la ligne stable du médecin, vérifie que l’intervalle appartient à sa disponibilité et qu’aucun rendez-vous actif ne le chevauche, puis enregistre le rendez-vous. Le verrou et les contrôles partagent la transaction. `ConcurrentBookingTest` vérifie le scénario à deux transactions sur H2, et `PostgreSqlConcurrentBookingTest` le vérifie aussi sur une base PostgreSQL 17.9 jetable : une seule réservation simultanée réussit. Cette preuve locale ne remplace pas une vérification sur l’instance PostgreSQL durable de la remise.

Les heures sont traitées en heure locale de `Africa/Tunis`; `Clock` permet aux tests de fixer l’heure courante. La durée d’un rendez-vous vient de la durée de consultation du médecin. Les créneaux affichés sont des candidats; le service revalide toujours un POST au moment de réserver.

## Prérequis et lancement en développement

Prérequis : JDK 21 (cible de compilation du cours), Maven et WildFly 42 avec son profil Web. Le dernier contrôle local de runtime a utilisé JDK 25 parce que c’était le JDK disponible; la compilation avec `--release 21` ne prouve pas que le serveur a été lancé sous JDK 21.

À la racine du projet, construire et lancer les tests :

```powershell
mvn clean test
mvn clean package
```

Le profil `dev` est actif par défaut. Il sélectionne H2 `ExampleDS`, recrée le schéma au démarrage, active les logs SQL et ajoute les données/comptes de démonstration. Démarrer WildFly depuis un terminal avec le JDK choisi, puis copier le WAR produit vers le dossier `standalone/deployments` de ce serveur :

```powershell
$env:WILDFLY_HOME = 'C:\path\to\wildfly'
& "$env:WILDFLY_HOME\bin\standalone.bat" -c standalone.xml
```

Dans un second terminal PowerShell :

```powershell
Copy-Item .\target\clinic-booking.war `
  "$env:WILDFLY_HOME\standalone\deployments\clinic-booking.war"
```

Ouvrir `http://localhost:8080/clinic-booking/` (`/home`, `/doctors`, `/specialties`, `/slots`, `/login`). Les pages JSP sont sous `WEB-INF/views` et passent exclusivement par les Servlets.

## Profils de base de données et production

`mvn -Pdev ...` utilise la configuration H2 d’exemple. `mvn -Pprod clean package` produit le WAR avec `ClinicDS`, Hibernate `validate`, SQL désactivé, seeder désactivé, comptes démo masqués et cookie configuré `Secure`. Le WAR de production n’embarque pas le pilote PostgreSQL : le serveur doit fournir le driver et une datasource JNDI `java:/jboss/datasources/ClinicDS` configurée avec des secrets externes. `schema-postgres.sql` prépare le schéma avant le déploiement.

Avant un vrai déploiement, l’administrateur doit configurer la base, le driver, les identifiants hors dépôt et HTTPS sur le serveur cible. Le `prod` WAR a été démarré une fois dans un WildFly local jetable, mais il n’y a pas encore de procédure de sauvegarde/restauration testée, ni de compte staff initial documenté pour une base de production vide. Voir [PRODUCTION_CHECKLIST.md](PRODUCTION_CHECKLIST.md); ne pas interpréter un packaging réussi comme une production opérationnelle.

## API REST

L’API est montée sous `/api`. Elle fournit les médecins, les créneaux, la réservation et l’annulation publiques, les opérations de session du personnel, le jeton CSRF et un planning protégé. Les requêtes d’écriture doivent transmettre le cookie de session et le jeton `X-CSRF-Token` courant. Le détail des méthodes, DTO, rôles, réponses et codes HTTP est dans [docs/api.md](docs/api.md); des appels reproductibles se trouvent dans [`http/clinic.http`](http/clinic.http).

## Tests : mission de chaque classe

Exécuter `mvn clean test` pour la suite standard. Le 27 novembre 2026, la suite complète comprend 28 classes de test (126 tests détectés) : sans `CLINIC_PG_URL`, 124 tests H2/Mockito/HTTP/Filtres réussissent (0 échec, 0 erreur) et les 2 tests opt-in PostgreSQL sont ignorés ; ce résultat ne doit donc pas être présenté comme une preuve PostgreSQL. Les preuves détaillées restent dans [la checklist](PRODUCTION_CHECKLIST.md).

| Classe de test | Ce qu’elle vérifie |
|---|---|
| `TimeRangeTest` | Les bornes de temps, la validation `start < end` et les cas adjacents/chevauchants. |
| `AppointmentRepositoryIntegrationTest` | L’enregistrement, le code unique, le planning journalier et les requêtes de rendez-vous sur H2/JPA. |
| `AvailabilitySlotRepositoryIntegrationTest` | Les requêtes de disponibilité par recouvrement, couverture et intervalle exact sur H2/JPA. |
| `ConcurrentBookingTest` | Deux threads/transactions essaient le même intervalle et un seul peut obtenir le rendez-vous. |
| `DoctorRepositoryIntegrationTest` | Le chargement des médecins, le filtre des profils inactifs, les relations inverses et le verrou JPA. |
| `OverlapQueryTest` | La formule de chevauchement ignore les intervalles annulés, replanifiés (`RESCHEDULED`) ou en conflit (`RECEPTION_ACTION_REQUIRED`) et accepte les intervalles adjacents. |
| `PostgreSqlSchemaIntegrationTest` | Le schéma et les requêtes JPQL réelles fonctionnent avec PostgreSQL quand le test opt-in est configuré. |
| `PostgreSqlConcurrentBookingTest` | Deux transactions indépendantes réservent le même intervalle sur PostgreSQL; une seule doit réussir. Le test crée et nettoie ses propres données. |
| `UserAndSpecialtyRepositoryIntegrationTest` | La recherche d’utilisateur par email et les requêtes de spécialités sont persistées dans H2. |
| `ApiExceptionMapperTest` | Une erreur métier enveloppée par EJB devient un statut HTTP 404 contrôlé. |
| `AppointmentResourceTest` | La resource REST transmet au service l’acteur de réception et la requête validée. |
| `AuthResourceTest` | Le login REST, les erreurs génériques, les champs manquants et l’invalidation de session au logout. |
| `CsrfResourceTest` | L’API CSRF crée un jeton aléatoire et réutilise celui de la même session. |
| `RestApiHttpIntegrationTest` | Les routes REST répondent réellement par HTTP avec DTO JSON, validations, statuts et appels métier. |
| `PasswordHasherTest` | BCrypt produit un hash vérifiable sans restituer le mot de passe en clair. |
| `AppointmentServiceTest` | Les règles de réservation, chevauchement, disponibilité, annulation, replanification atomique (`rescheduleForReception`), droits et erreurs métier isolées par Mockito. |
| `AuthorizationServiceTest` | Les règles de connexion, rôle et propriété de profil médecin. |
| `AuthServiceTest` | Le contrôle des identifiants, utilisateurs inactifs, email nettoyé et mot de passe haché. |
| `AvailabilityServiceTest` | Les règles d’ajout/suppression de disponibilité, transition vers `RECEPTION_ACTION_REQUIRED` et restauration automatique lorsque le créneau redevient libre. |
| `DataSeederIntegrationTest` | Le seeder fournit les données de développement une fois et respecte le profil Maven sélectionné. |
| `SlotServiceTest` | Les créneaux passés/réservés sont masqués et les médecins inconnus ou inactifs rejetés. |
| `UserServiceTest` | L’email est normalisé/validé et les règles de création, désactivation, auto-désactivation et dernier compte réception sont respectées. |
| `CsrfFilterTest` | Les méthodes Web non sûres sont rejetées sans jeton CSRF valide et acceptées avec le bon jeton. |
| `RestSecurityFilterTest` | Les routes REST vérifient la session, le rôle, la propriété des ressources et CSRF sur les mutations. |
| `SecurityFilterTest` | Les filtres bloquent l’accès anonyme, normalisent les paramètres matriciels (`;jsessionid=...`), contrôlent le rôle et déconnectent les acteurs désactivés. |
| `WebErrorsTest` | Les exceptions métier et enveloppes `EJBException` (ex. `ResourceNotFoundException`) sont dépliées en statuts HTTP 400/401/403/404/409 contrôlés. |

Les tests Mockito isolent des services; les tests H2 utilisent un vrai provider JPA et une vraie base temporaire; les tests HTTP passent par Jersey/Grizzly; les deux tests PostgreSQL utilisent un moteur distinct pour les requêtes et le verrouillage concurrent. Aucun de ces niveaux, pris seul, ne prouve le fonctionnement d’un serveur permanent.

## Documentation et références

- [Architecture](docs/architecture.md) — couches, scopes CDI/EJB, transactions, concurrence, portails UI et déploiement.
- [Chemins de requête (Request Path)](docs/request-path.md) — traçage bout-en-bout Web (Servlets/JSP) et REST (JAX-RS/DTO).
- [API REST](docs/api.md), [ERD](docs/erd.md), [Sécurité](docs/security.md), [Décisions de conception](docs/design-note.md), [Checklist finale](PRODUCTION_CHECKLIST.md), [Journal d’usage IA](AI_USAGE.md).
- Guides détaillés par étapes : [design (étape 0)](docs_explanations/step-0-design.md), [walking skeleton (étape 1)](docs_explanations/step-1-walking-skeleton.md), [référence complète JPA/cœur/Web (étapes 2–5)](docs_explanations/step-2-jpa.md), [cœur métier (étape 3)](docs_explanations/step-3-business-core.md), [flux Web (étape 4)](docs_explanations/step-4-web.md), [sécurité (étape 5)](docs_explanations/step-5-security.md), [REST (étape 6)](docs_explanations/step-6-rest.md), [tests (étape 7)](docs_explanations/step-7-tests.md), [production (étape 8)](docs_explanations/step-8-production.md), [finalisation & viva (étape 9)](docs_explanations/step-9-finalization-viva.md), [déploiement](docs_explanations/deployment.md).

Les critères `R1–R12` du devoir officiel priment. Le guide spécifique Clinic aide à expliquer les choix et les étapes, mais une recommandation du guide n’est pas automatiquement une exigence obligatoire du sujet officiel. La checklist distingue la conformité vérifiée en local des preuves cibles qui restent ouvertes.

## Limites à terminer avant une livraison finale

- Ouvrir manuellement l’application dans Google Chrome (le débogage distant `DevToolsActivePort` était inactif localement, bien que l’audit visuel automatisé sous Microsoft Edge headless `1440x900` / `390x844` ait confirmé le rendu et l’alignement).
- Configurer le module PostgreSQL et `java:/jboss/datasources/ClinicDS` sur le WildFly cible, exécuter `schema-postgres.sql` et valider le WAR `-Pprod` avec de vrais identifiants hors dépôt et terminaison HTTPS.
- Répéter `mvn clean package` sur le serveur cible doté de JDK 21 (absent localement) et créer le tag `final-submission` uniquement après validation complète avant la remise LMS / viva (`output/pdf/README.pdf` a été régénéré depuis ce `README.md` et l’ensemble du travail est commité sur la branche unique `main` synchronisée avec `origin/main`).

L’utilisation de l’IA est consignée dans [AI_USAGE.md](AI_USAGE.md). L’étudiant doit relire le code, comprendre les décisions et pouvoir démontrer le fonctionnement pendant le viva.
