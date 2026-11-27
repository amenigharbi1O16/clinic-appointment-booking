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
| `/doctor/*` | `SecurityFilter` exige `DOCTOR`. | `AvailabilityService` vérifie la fiche détenue; `AppointmentService.scheduleFor` vérifie le médecin propriétaire et refuse une sélection explicite différente. |
| `/reception/*` | `SecurityFilter` exige `RECEPTION`. | `AppointmentService`, `AvailabilityService` et `UserService` appellent `AuthorizationService.requireRole`. |
| `/doctors`, `/slots`, `/book`, `/cancel` | Flux patient publics. | Les réservations staff passent un `Actor`; réservation patient anonyme passe `null`; annulation patient exige le secret code. |
| `GET /api/doctors/{id}/schedule` | `RestSecurityFilter` exige une session staff active et installe un `ActorPrincipal` dans le JAX-RS `SecurityContext`. | `AppointmentService.scheduleFor` refait le contrôle rôle/propriété. Les tests et le smoke test HTTP WildFly couvrent une session réelle, l’accès du médecin à son planning et le refus d’un autre médecin. |
| `POST /api/appointments` | Public pour le patient; si une session active est présente, le filtre transmet l’acteur à la ressource. | `AppointmentService.book` accepte un patient anonyme ou la réception; il refuse le rôle médecin et mémorise `bookedBy` pour une réservation réception. |
| `POST /api/auth/login`, `POST /api/auth/logout` | Login passe par `CsrfFilter`; `AuthResource` utilise la session servlet. | `AuthService` reste l’unique authentificateur; `StaffSessions` partage création/rotation/invalidation avec les Servlets. Login/logout n’ajoutent pas un deuxième système d’identités. |
| Routes publiques `GET /api/doctors`, doctor detail/slots | `RestApplication` et les ressources JAX-RS les publient. | Les services renvoient des DTOs publics; les entités JPA et les informations de compte ne sont pas exposées. |

Le filtre réduit les erreurs de routage; le service reste la source de vérité. Une page JSP ne peut pas autoriser l’opération. La réception peut gérer n’importe quel médecin actif; un médecin connecté ne peut gérer ou lire que sa propre fiche.

## CSRF, encodage et affichage

`web.xml` déclare dans l’ordre `EncodingFilter`, `SecurityFilter`, `CsrfFilter` :

1. `EncodingFilter` fixe UTF-8 pour les paramètres et la réponse.
2. `SecurityFilter` vérifie l’acteur actif et le rôle de l’URL staff.
3. `CsrfFilter` refuse toute méthode qui change l’état (POST, PUT, PATCH, DELETE, etc.) si le token ne correspond pas au secret en session. Les requêtes REST utilisent `X-CSRF-Token`; les formulaires Web utilisent `_csrf`.

`CsrfTokens` génère 32 octets avec `SecureRandom`, encode en Base64 URL-safe, utilise `MessageDigest.isEqual` pour comparaison, et renouvelle le token après login. Chaque formulaire Web envoie un champ caché `_csrf`. Une application JSON appelle `GET /api/csrf`, garde le cookie de session et transmet le token reçu dans `X-CSRF-Token`. Après `POST /api/auth/login`, elle remplace le token par celui tourné que renvoie `StaffSessionDto`; elle réutilise ensuite la session pour planning, réservation et logout. Le token ne remplace pas les contrôles de rôle. Voir [docs/api.md](api.md) pour le contrat REST et [docs/ETAPES_6_7_8.md](../docs_explanations/step-1-walking-skeleton.md) pour les flux détaillés de l’étape 6.

Les JSP sont sous `WEB-INF/views` et ne peuvent pas être demandées directement. Les valeurs affichées sont passées par `c:out`, qui échappe le texte HTML pour limiter le XSS. La couche JSP ne contient pas de scriptlets métier.

## Paramètres de session et mots de passe

`web.xml` fixe un timeout d’inactivité de 30 minutes et `HttpOnly=true`. `HttpOnly` empêche JavaScript de lire le cookie de session; ce n’est pas une protection contre CSRF. Maven filtre le drapeau cookie `Secure`: désactivé dans `dev` pour HTTP local, activé dans `prod` pour HTTPS. Le profil prod seul ne fournit pas TLS : le serveur doit réellement terminer HTTPS. SameSite, limitation de tentatives login et limitation de débit pour le code d’annulation restent des améliorations avant une mise en production.

Le profil Maven `dev` active le seed et l’affichage des comptes de démonstration; `prod` les désactive. `DemoSettings` lit la valeur filtrée de `clinic.properties`, afin que `login.jsp` ne rende pas les identifiants démo avec le profil prod. Les secrets réels ne doivent pas être commités.

## Réponses d’erreur

`WebErrors` traduit les exceptions attendues vers des statuts Web : 400 entrée invalide, 401 acteur absent côté service, 403 rôle/propriété refusé, 404 ressource absente et 409 conflit/chevauchement/timeout. Les pages générales 403, 404 et 500 sont déclarées dans `web.xml`. Une erreur inattendue reçoit un message générique côté navigateur; les détails techniques restent aux journaux serveur.

## État et vérifications restantes

- Implémenté en code : session Actor, rotation ID, logout, routes staff filtrées, contrôles service, CSRF des méthodes qui modifient l’état, UTF-8, `HttpOnly`, secrets démo désactivés par profil prod, protection des écrans via `WEB-INF`, routes REST et erreurs JSON.
- Tests locaux : API Jersey/Grizzly par HTTP, filtre CSRF et transfert de l’identité de session JAX-RS. Consulte `docs/api.md` pour ce que ces tests prouvent.
- Vérifié sur WildFly 42 sous JDK 25 : la WAR dev a couvert filtres/services, rôle/propriété, CSRF et parcours Web patient/réception. La WAR prod a ensuite démarré sur PostgreSQL 17.9 via `ClinicDS`; `/api/doctors` et `/api/csrf` ont répondu 200, l’absence de CSRF a donné 403, un compte inconnu avec CSRF a donné 401, et un médecin absent a donné 404 JSON.
- Les tests unitaires `AuthResourceTest` couvrent les branches de login/logout REST, mais le smoke prod n’avait aucun compte actif : login valide et logout HTTP n’ont pas été exercés de bout en bout. Restent aussi le parcours visuel, comparaison avec JDK 21, TLS/cookie `Secure` depuis HTTPS, secrets de production et déploiement durable. `XNIO001001` n’a pas été reproduit lors du dernier démarrage.

