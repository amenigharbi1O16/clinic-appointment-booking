# Étape 5 — Sécurité : authentification, rôles, IDOR, CSRF et XSS

Ce document complète [docs/security.md](../docs/security.md), [docs/architecture.md](../docs/architecture.md) et [docs/request-path.md](../docs/request-path.md) en décrivant les mécanismes de sécurité réellement implémentés dans ce dépôt.

---

## 1. Mots de passe et authentification

- **Hachage BCrypt (`tn.clinic.security.PasswordHasher`)** : bean `@ApplicationScoped` utilisant `jbcrypt` avec un coût fixe `COST = 12`. Aucun mot de passe en clair ni sel séparé n'est stocké ; le sel fait partie de la chaîne `$2a$12$...`.
- **Authentification unique (`tn.clinic.service.AuthService`)** : EJB `@Stateless` partagé par `LoginServlet` (Web) et `AuthResource` (REST). Normalise l'email, rejette les entrées vides/trop longues, vérifie `user.isActive()` et `passwordHasher.matches(...)`, et renvoie toujours une erreur générique (`401`) sans indiquer si l'email ou le mot de passe est faux.
- **Comptes de démonstration (`tn.clinic.web.util.DemoSettings`)** : `login.jsp` n'affiche les identifiants de test que si `clinic.demo.visible=true` (`dev` uniquement). En profil `-Pprod`, le filtrage Maven met `clinic.demo.visible=false` et `clinic.seed.enabled=false`.

---

## 2. Cycle de vie des sessions et rotation

- **Session minimale (`tn.clinic.security.Actor`)** : record sérialisable ne contenant que `(Long userId, String email, Role role)` ; jamais le mot de passe ni le hash BCrypt.
- **Helper commun (`tn.clinic.web.util.StaffSessions`)** : utilisé par `LoginServlet`, `LogoutServlet` et `AuthResource`.
  - À la connexion (`establish`) : force une nouvelle session si nécessaire, appelle `request.changeSessionId()` pour contrer la fixation de session, stocke `actor` et `role`, puis régénère le token CSRF (`CsrfTokens.rotateToken`).
  - À la déconnexion (`invalidate`) : supprime `actor`, `role`, le brouillon `BookingDraft`, les attributs flash et le token CSRF, puis appelle `session.invalidate()`.
- **Configuration `web.xml`** : `session-timeout` à 30 minutes, `<http-only>true</http-only>` et `<secure>@clinic.cookie.secure@</secure>` (`false` en `dev` HTTP local, `true` en `prod` HTTPS).

---

## 3. Contrôle d'accès par filtres HTTP et JAX-RS

L'ordre dans `src/main/webapp/WEB-INF/web.xml` est critique :

1. **`EncodingFilter` (`/*`)** : force UTF-8 avant la lecture des paramètres.
2. **`SecurityFilter` (`/*`)** :
   - Normalise le chemin avec `resolveApplicationPath` (`servletPath + pathInfo`, ou suppression de `;param` sur URI) afin d'empêcher les contournements par paramètres matriciels tels que `/doctor/;jsessionid=evil/profile` ou `/doctor`.
   - Protège `/doctor` et `/doctor/*` pour `Role.DOCTOR`, `/reception` et `/reception/*` pour `Role.RECEPTION`, et exige une session active sur `/logout`.
   - Revalide à chaque requête protégée que l'utilisateur est encore actif en base via `UserService.isActiveActor(actor)`.
   - Redirige les requêtes anonymes ou désactivées vers `/login` (`302`) et renvoie `403` si le rôle est incorrect.
3. **`CsrfFilter` (`/*`)** :
   - Bloque toute méthode non sûre (`POST`, `PUT`, `PATCH`, `DELETE`, etc.) qui ne porte pas un jeton valide : paramètre `_csrf` pour les formulaires Web ou en-tête `X-CSRF-Token` pour l'API JSON.
4. **`RestSecurityFilter` (JAX-RS `ContainerRequestFilter`, priorité `AUTHENTICATION`)** :
   - Lit `actor` depuis la `HttpSession` (s'il existe) et vérifie `UserService.isActiveActor`.
   - Installe un `ActorPrincipal` dans JAX-RS `SecurityContext` sans créer un second mécanisme de session.

---

## 4. Contrôle d'autorité métier et protection IDOR

Un bouton ou lien masqué dans une JSP n'est jamais une barrière de sécurité. En complément UX, `layout/header.jspf`, `layout/footer.jspf` et `doctor/profile.jsp` suppriment tous les menus publics patient dès qu'un acteur `DOCTOR` ou `RECEPTION` est connecté afin d'isoler chaque espace métier. Côté serveur, les services répètent systématiquement les vérifications via `tn.clinic.service.AuthorizationService` :

| Règle métier | Méthodes impliquées | Effet si violation |
|---|---|---|
| Session requise | `AuthorizationService.requireAuthenticated` | `401 AuthenticationRequiredException` |
| Rôle strict requis (`DOCTOR` ou `RECEPTION`) | `AuthorizationService.requireRole` | `403 ForbiddenOperationException` |
| Identité médecin déduite de la session | `DoctorRepository.findByUserIdWithDetails` dans `DoctorService.findOwnProfile`, `AvailabilityService`, `AppointmentService` | Un paramètre `doctorId` différent de la fiche du médecin connecté provoque `403` (`requireDoctorSelection`) |
| Propriété d'un rendez-vous | `AppointmentService.getAppointmentDetail` -> `requireDoctorOwnerOrReception` | Un médecin ne peut consulter que ses propres rendez-vous ; de plus le champ `code` d'annulation est masqué à `DOCTOR` et réservé à `RECEPTION` / au patient créateur |
| Réservation par rôle | `AppointmentService.book` | Accepte un patient anonyme (`actor == null`) ou `RECEPTION` ; refuse `DOCTOR` (`403`) |

---

## 5. CSRF et XSS

- **`CsrfTokens`** : génère 32 octets aléatoires via `SecureRandom`, encodés en Base64 URL-safe, stockés en session (`csrfToken`). La validation compare en temps constant via `MessageDigest.isEqual`.
- **JSP / XSS** : toutes les JSP se trouvent sous `/WEB-INF/views/` (inaccessibles par URL directe), n'utilisent aucun scriptlet `<% ... %>`, et échappent toute donnée affichée avec `<c:out value="..." />` (aucun `escapeXml="false"`).
- **Pages d'erreur contrôlées** : `WebErrors`, `ApiExceptionMapper` et `WEB-INF/views/error/{403,404,500}.jsp` garantissent qu'aucune trace technique (`stack trace`) n'est exposée au client.

---

## 6. Ce qui est vérifié vs ce qui reste à vérifier

- **Vérifié par tests unitaires et HTTP isolés** : `PasswordHasherTest`, `AuthServiceTest`, `AuthorizationServiceTest`, `UserServiceTest`, `CsrfFilterTest`, `RestSecurityFilterTest`, `SecurityFilterTest`, `WebErrorsTest`, `ApiExceptionMapperTest`, `RestApiHttpIntegrationTest`.
- **Vérifié en runtime WildFly 42 (`dev`, H2 `ExampleDS`) le 28 novembre 2026** : 69 vérifications HTTP/REST réussies (`0` erreur applicative sur `22,235` lignes `server.log`) et audit visuel Edge headless CDP (`1440x900` / `390x844`), incluant redirection anonyme vers `/login` (y compris `/reception/book`), blocage d'URL matricielle `/doctor/;jsessionid=evil/profile`, isolation stricte des menus post-login (`DOCTOR` et `RECEPTION` ne voient aucun menu patient), aperçu public `/cancel?code=...` masquant le nom et les coordonnées, rejet CSRF `403`, rotation de `JSESSIONID` et du token CSRF au login Web et REST, refus IDOR `403` sur `/doctor/profile?doctorId=2`, `/doctor/availability?doctorId=2`, `/doctor/schedule?doctorId=2`, `/doctor/appointments?doctorId=2`, `/doctor/appointment?id=<autre>`, `GET /api/doctors/2/schedule`, et rejet `302` après `/logout`.
- **Non vérifié à ce jour** : parcours visuel interactif dans Chrome (`DevToolsActivePort` absent sur cet hôte), terminaison HTTPS avec observation du cookie `Secure` en profil `prod`, comparaison sous JDK 21 (absent localement), et déploiement WildFly sur l'instance PostgreSQL cible durable (`ClinicDS`).
