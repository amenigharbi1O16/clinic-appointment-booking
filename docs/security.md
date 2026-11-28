# Sécurité — Clinic Appointment Booking

Ce document localise les contrôles présents dans le code. La sécurité n’est pas uniquement un bouton masqué dans une JSP : le serveur vérifie aussi les rôles et la propriété dans les services.

## Identité et session

| Contrôle | Fichier | Ce qu’il protège |
|---|---|---|
| Vérifier email, compte actif et mot de passe BCrypt | `AuthService`, `PasswordHasher`, `UserRepository` | Une connexion staff n’est créée qu’après authentification; aucun mot de passe clair n’est stocké. |
| Renouveler l’identifiant de session au login | `LoginServlet` et `AuthResource` → `StaffSessions.establish()` → `request.changeSessionId()` | Les deux entrées Web/JSON ont la même rotation, ce qui réduit le risque de fixation de session. |
| Stocker une identité minimale | `Actor` dans la session | `userId`, email, rôle; aucun mot de passe ni hash. |
| Revalider le compte lors d’une route staff | `SecurityFilter` → `UserService.isActiveActor()` | Un compte désactivé ne garde pas le droit d’utiliser une session déjà ouverte. |
| Fermer la session serveur | `LogoutServlet` et `AuthResource` → `StaffSessions.invalidate()` | Retire Actor, brouillon de réservation, flash et CSRF token. |

## Rôles et propriété

| URL/opération | Première barrière | Contrôle d’autorité dans le service |
|---|---|---|
| `/doctor`, `/doctor/*` (`/doctor/dashboard`, `/doctor/profile`, `/doctor/availability`, `/doctor/schedule`, `/doctor/appointments`, `/doctor/appointment`) | `SecurityFilter` normalise `servletPath + pathInfo` (bloque `;jsessionid=...`) et exige `DOCTOR`. | `DoctorService.findOwnProfile`, `AvailabilityService`, et `AppointmentService` résolvent la fiche par `Actor.userId()`, rejettent un `doctorId` étranger (`403` via `requireDoctorSelection`), vérifient `requireDoctorOwnerOrReception` sur le détail, et masquent le `code` d’annulation patient au rôle `DOCTOR`. |
| `/reception`, `/reception/*` (`/reception/home`, `/reception/appointments`, `/reception/appointment`, `/reception/reschedule`, `/reception/book`, `/reception/doctors`, `/reception/availability`, `/reception/schedule`, `/reception/users`, `/reception/cancel`) | `SecurityFilter` exige `RECEPTION`. | `AppointmentService`, `AvailabilityService`, `DoctorService.findAllDoctorsForReception` et `UserService` appellent `AuthorizationService.requireRole`. |
| `/home`, `/doctors`, `/specialties`, `/doctor-profile`, `/slots`, `/book`, `/cancel` | Flux patient publics. | Les réservations staff passent un `Actor` (`DOCTOR` refusé `403`); réservation patient anonyme passe `null`; l’aperçu public `GET /cancel?code=...` masque le nom (`A***`) et omet téléphone/email; annulation patient exige le secret code et la règle `>= 1h`. |
| `GET /api/doctors/{id}/schedule` | `RestSecurityFilter` exige une session staff active et installe un `ActorPrincipal` dans le JAX-RS `SecurityContext`. | `AppointmentService.scheduleFor` refait le contrôle rôle/propriété. Les tests et le smoke test HTTP WildFly couvrent une session réelle, l’accès du médecin à son planning et le refus d’un autre médecin. |
| `POST /api/appointments` | Public pour le patient; si une session active est présente, le filtre transmet l’acteur à la ressource. | `AppointmentService.book` accepte un patient anonyme ou la réception; il refuse le rôle médecin et mémorise `bookedBy` pour une réservation réception. |
| `POST /api/auth/login`, `POST /api/auth/logout` | Login passe par `CsrfFilter`; `AuthResource` utilise la session servlet. | `AuthService` reste l’unique authentificateur; `StaffSessions` partage création/rotation/invalidation avec les Servlets. Login/logout n’ajoutent pas un deuxième système d’identités. |
| Routes publiques `GET /api/doctors`, doctor detail/slots | `RestApplication` et les ressources JAX-RS les publient. | Les services renvoient des DTOs publics; les entités JPA et les informations de compte ne sont pas exposées. |

Le filtre réduit les erreurs de routage; le service reste la source de vérité. Une page JSP ne peut pas autoriser l’opération. En complément UX, `header.jspf`, `footer.jspf` et `doctor/profile.jsp` suppriment les menus publics patient (`Home`, `Find a Doctor`, `Specialties`, `Cancel Appointment`, `Book an Appointment`, `Staff Login`) dès qu’un compte `DOCTOR` ou `RECEPTION` est connecté afin d’isoler strictement chaque espace de travail. La réception peut gérer n’importe quel médecin actif; un médecin connecté ne peut gérer ou lire que sa propre fiche.

## CSRF, encodage et affichage

`web.xml` déclare dans l’ordre `EncodingFilter`, `SecurityFilter`, `CsrfFilter` :

1. `EncodingFilter` fixe UTF-8 pour les paramètres et la réponse.
2. `SecurityFilter` vérifie l’acteur actif et le rôle de l’URL staff.
3. `CsrfFilter` refuse toute méthode qui change l’état (POST, PUT, PATCH, DELETE, etc.) si le token ne correspond pas au secret en session. Les requêtes REST utilisent `X-CSRF-Token`; les formulaires Web utilisent `_csrf`.

`CsrfTokens` génère 32 octets avec `SecureRandom`, encode en Base64 URL-safe, utilise `MessageDigest.isEqual` pour comparaison, et renouvelle le token après login. Chaque formulaire Web envoie un champ caché `_csrf`. Une application JSON appelle `GET /api/csrf`, garde le cookie de session et transmet le token reçu dans `X-CSRF-Token`. Après `POST /api/auth/login`, elle remplace le token par celui tourné que renvoie `StaffSessionDto`; elle réutilise ensuite la session pour planning, réservation et logout. Le token ne remplace pas les contrôles de rôle. Voir [docs/api.md](api.md), [docs/request-path.md](request-path.md), [le guide sécurité (étape 5)](../docs_explanations/step-5-security.md) et [le guide étapes 6–9](../docs_explanations/step-1-walking-skeleton.md).

Les JSP sont sous `WEB-INF/views` et ne peuvent pas être demandées directement. Les valeurs affichées sont passées par `c:out`, qui échappe le texte HTML pour limiter le XSS. La couche JSP ne contient pas de scriptlets métier.

## Paramètres de session et mots de passe

`web.xml` fixe un timeout d’inactivité de 30 minutes et `HttpOnly=true`. `HttpOnly` empêche JavaScript de lire le cookie de session; ce n’est pas une protection contre CSRF. Maven filtre le drapeau cookie `Secure`: désactivé dans `dev` pour HTTP local, activé dans `prod` pour HTTPS. Le profil prod seul ne fournit pas TLS : le serveur doit réellement terminer HTTPS. SameSite, limitation de tentatives login et limitation de débit pour le code d’annulation restent des améliorations avant une mise en production.

Le profil Maven `dev` active le seed et l’affichage des comptes de démonstration; `prod` les désactive. `DemoSettings` lit la valeur filtrée de `clinic.properties`, afin que `login.jsp` ne rende pas les identifiants démo avec le profil prod. Les secrets réels ne doivent pas être commités.

## Réponses d’erreur

`WebErrors` traduit les exceptions attendues vers des statuts Web : 400 entrée invalide, 401 acteur absent côté service, 403 rôle/propriété refusé, 404 ressource absente et 409 conflit/chevauchement/timeout. Les pages générales 403, 404 et 500 sont déclarées dans `web.xml`. Une erreur inattendue reçoit un message générique côté navigateur; les détails techniques restent aux journaux serveur.

## État et vérifications restantes

- Implémenté en code : session `Actor`, rotation d’ID (`changeSessionId`), logout complet, normalisation de chemin dans `SecurityFilter` contre paramètres matriciels, revalidation d’acteur actif, contrôles de rôle/propriété dans les services (avec masquage du code d’annulation pour `DOCTOR`), isolation stricte des menus post-login `DOCTOR`/`RECEPTION` (`header.jspf`, `footer.jspf`, `doctor/profile.jsp`), CSRF sur les méthodes non sûres, UTF-8, `HttpOnly`, comptes démo masqués en `prod`, JSP protégées sous `WEB-INF`, routes REST et réponses d’erreur JSON/HTML sans stack trace.
- Tests locaux : `SecurityFilterTest`, `CsrfFilterTest`, `RestSecurityFilterTest`, `AuthorizationServiceTest`, `AuthServiceTest`, `UserServiceTest`, `PasswordHasherTest`, `WebErrorsTest`, `ApiExceptionMapperTest`, et `RestApiHttpIntegrationTest`.
- Vérifié en runtime sur WildFly 42 (`dev`, H2 `ExampleDS`, JDK 25) le 28 novembre 2026 : 69 vérifications HTTP/REST réussies (`0` erreur applicative sur `22,235` lignes `server.log`) + capture/audit visuel Edge headless CDP (`1440x900` et `390x844`) — blocage anonyme `/doctor/dashboard`, `/reception/home` et `/reception/book`, blocage matriciel `/doctor/;jsessionid=evil/profile`, aperçu `/cancel?code=...` masquant le nom complet et omettant les coordonnées, login/rotation `JSESSIONID` et CSRF pour `DOCTOR` et `RECEPTION`, absence de menus publics patient dans les portails `DOCTOR`/`RECEPTION`, contrôles IDOR `403` Web (`/doctor/profile?doctorId=2`, `/doctor/availability?doctorId=2`, `/doctor/schedule?doctorId=2`, `/doctor/appointments?doctorId=2`, `/doctor/appointment?id=<autre>`) et REST (`GET /api/doctors/2/schedule`), suppression du code d’annulation sur `/doctor/appointment`, ajout/édition/suppression de disponibilité avec passage en `RECEPTION_ACTION_REQUIRED` et replanification `/reception/reschedule`, création dédiée Doctor et Reception sur `/reception/users`, réservation guichet `/reception/book`, rejet sans CSRF `403`, et invalidation effective après `/logout`.
- Non vérifié à ce jour : inspection interactive manuelle dans Chrome (`DevToolsActivePort` absent sur cet hôte), déploiement `prod` sur PostgreSQL/`ClinicDS` cible dans WildFly (le module driver PostgreSQL et `ClinicDS` ne sont pas configurés dans cette installation WildFly, et les identifiants du service PostgreSQL 17 ne sont pas fournis), comparaison sous JDK 21 (absent localement), TLS/HTTPS et cookie `Secure`.

