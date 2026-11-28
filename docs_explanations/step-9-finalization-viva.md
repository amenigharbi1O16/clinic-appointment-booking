# Étape 9 — Finalisation, livraison et préparation du viva

## 1. Mission

La dernière étape sert à vérifier que le projet est réellement livrable.

Ce n'est plus une étape de développement fonctionnel principal.

Il faut :

- vérifier le repository ;
- vérifier les tests ;
- vérifier le WAR ;
- vérifier PostgreSQL ;
- vérifier la documentation ;
- créer le tag final ;
- préparer le viva ;
- être capable d'expliquer le code.

---

# 2. Clone propre

Le projet doit être testé depuis un clone propre.

Cela permet de vérifier qu'il ne dépend pas de fichiers présents uniquement sur la machine de développement.

Flow :

```text
Git clone
 ↓
configuration
 ↓
mvn clean test
 ↓
mvn package
 ↓
WAR
 ↓
WildFly
 ↓
PostgreSQL
 ↓
application
```

---

# 3. Git

L'historique doit montrer l'évolution du projet.

Exemples de commits :

```text
add project skeleton
add JPA entities
add repositories
implement appointment overlap
add booking transaction
add web booking flow
add security filters
add REST API
add tests
configure PostgreSQL production
fix deployment
```

Les commits doivent être vrais et correspondre aux travaux réellement effectués.

---

# 4. Tag final

Créer :

```bash
git tag final-submission
```

Puis :

```bash
git push origin final-submission
```

Le WAR final doit être reconstruit à partir de ce tag.

---

# 5. README

Le README doit permettre à quelqu'un qui ne connaît pas le projet de :

1. comprendre l'application ;
2. installer les prérequis ;
3. lancer Maven ;
4. configurer WildFly ;
5. lancer l'application ;
6. utiliser les fonctionnalités ;
7. tester REST ;
8. utiliser PostgreSQL ;
9. comprendre la structure.

---

# 6. AI_USAGE.md

Si l'IA a été utilisée, le fichier doit représenter réellement les utilisations effectuées.

Chaque entrée peut préciser :

```text
date
tâche
prompt
résultat obtenu
modifications effectuées
ce qui a été appris
```

Le contenu doit être honnête.

---

# 7. Démonstration finale

La démonstration doit pouvoir montrer :

```text
Build
 ↓
WAR
 ↓
WildFly
 ↓
Login
 ↓
Doctors
 ↓
Slots
 ↓
Booking
 ↓
Overlap protection
 ↓
Cancellation
 ↓
REST
 ↓
Authorization
 ↓
PostgreSQL
```

---

# 8. Démonstration de la sécurité REST

Le professeur peut demander :

```text
Montrez-moi où l'autorisation est appliquée sur REST.
```

Il faut pouvoir montrer :

```text
REST Request
 ↓
RestSecurityFilter
 ↓
Resource
 ↓
Service
 ↓
AuthorizationService
```

et expliquer que l'API ne contourne pas les règles métier.

---

# 9. Démonstration de la concurrence

Il faut savoir expliquer :

```text
Thread A → check
Thread B → check
```

et pourquoi cette situation est dangereuse sans verrou.

Avec verrou :

```text
A → lock → check → insert → commit
B → wait → lock → check → conflict
```

---

# 10. Questions de viva

Le professeur peut demander :

### 1. Présentez votre projet en une minute.

Le projet est une application Jakarta EE de prise de rendez-vous médical. Un patient peut consulter les médecins et leurs disponibilités, réserver un créneau et recevoir un code d'annulation. Le médecin gère ses disponibilités et son planning, tandis que la réception peut effectuer des opérations administratives. La difficulté principale est d'empêcher les chevauchements de rendez-vous, même en concurrence.

### 2. Où est votre partie difficile ?

Dans `TimeRange`, `AppointmentService`, la requête de détection de chevauchement et la gestion de concurrence avec verrou.

### 3. Pourquoi le Service est-il central ?

Parce qu'il contient les règles métier et peut être utilisé à la fois par le Web et REST.

### 4. Pourquoi `EntityManager` n'est-il pas dans les services ?

Parce que la persistance appartient aux repositories.

### 5. Pourquoi `@Stateless` ?

Parce que le service n'a pas besoin de conserver un état conversationnel.

### 6. Pourquoi `@SessionScoped` ?

Pour conserver un état entre plusieurs requêtes d'une même session, par exemple le `BookingDraft`.

### 7. Pourquoi `@Singleton` ?

Pour une configuration ou un composant global partagé.

### 8. Pourquoi DTO ?

Pour séparer le contrat API des entités JPA.

### 9. Pourquoi 409 pour un créneau occupé ?

Parce qu'il s'agit d'un conflit avec l'état actuel de la ressource.

### 10. Pourquoi 201 pour une réservation ?

Parce qu'une nouvelle ressource Appointment a été créée.

### 11. Pourquoi 204 pour une annulation ?

Parce que l'opération réussit sans nécessiter de contenu dans la réponse.

### 12. Que se passe-t-il si deux patients réservent en même temps ?

La transaction utilise le verrou prévu pour protéger la section critique. Un seul peut obtenir le créneau et l'autre reçoit un conflit.

### 13. Que se passe-t-il si on retire le verrou ?

Le test concurrent doit montrer le risque que deux transactions observent la disponibilité avant que l'autre n'insère.

### 14. Pourquoi H2 et PostgreSQL ?

H2 est pratique pour le développement et les tests ; PostgreSQL est utilisé pour la production.

### 15. Pourquoi ne pas utiliser `hbm2ddl.auto=update` en production ?

Parce qu'il peut modifier automatiquement le schéma.

### 16. Pourquoi `validate` ?

Pour vérifier que le schéma correspond aux entités sans le modifier automatiquement.

### 17. Pourquoi BCrypt ?

Pour stocker les mots de passe sous forme de hash sécurisé.

### 18. Pourquoi changer la session au login ?

Pour éviter la session fixation.

### 19. Pourquoi `session.invalidate()` au logout ?

Pour invalider la session authentifiée.

### 20. Pourquoi CSRF ?

Pour empêcher un site tiers de faire exécuter une action avec la session d'un utilisateur.

### 21. Pourquoi cacher un bouton ne suffit pas ?

Parce que l'utilisateur peut appeler directement l'URL.

### 22. Pourquoi vérifier l'autorisation dans le Service ?

Pour que la règle soit appliquée même si la requête vient de REST ou d'un appel différent du chemin Web.

### 23. Pourquoi les JSP sont sous `WEB-INF` ?

Pour empêcher leur accès direct.

### 24. Pourquoi PRG ?

Pour empêcher le rafraîchissement d'un POST réussi de refaire la réservation.

### 25. Comment éviter XSS ?

En utilisant l'échappement EL/JSTL et en évitant `escapeXml=false`.

### 26. Comment éviter l'injection SQL ?

Avec des requêtes JPQL paramétrées.

### 27. Pourquoi `SecureRandom` ?

Pour générer un code d'annulation imprévisible.

### 28. Pourquoi une architecture en couches ?

Pour séparer HTTP, métier et persistance.

### 29. Pourquoi le REST ne parle-t-il pas directement à JPA ?

Parce que REST appartient à la couche d'interface. Le métier doit être centralisé dans le Service.

### 30. Pourquoi tester la concurrence ?

Parce que la correction d'une réservation ne dépend pas seulement du résultat d'une requête isolée mais aussi de l'ordre des transactions concurrentes.

### 31. Que devient un rendez-vous si le médecin retire ou modifie sa disponibilité ?

Il ne reste jamais faussement affiché comme `BOOKED`. Dans la même transaction que la modification, `AvailabilityService.recalculateFutureFlags()` passe les rendez-vous futurs découverts au statut `RECEPTION_ACTION_REQUIRED` (`receptionActionRequired = true`). Comme seuls les statuts `BOOKED` comptent pour les plannings actifs et les créneaux disponibles, ces rendez-vous n'encombrent plus les horaires. La réception contacte le patient et choisit soit l'annulation (`CANCELLED`), soit la replanification atomique via `/reception/reschedule` (`RESCHEDULED` + nouveau `BOOKED` lié par `rescheduledTo`).

### 32. Pourquoi masquer les menus publics après authentification `DOCTOR` ou `RECEPTION` ?

Par clarté UX et séparation stricte des responsabilités : après login, un médecin ou un agent de réception travaille exclusivement dans son portail métier (`header.jspf`, `footer.jspf`, `doctor/profile.jsp`) sans liens externes patient, tandis que le serveur continue d'imposer l'accès et l'isolation IDOR côté filtres et services.

---

# 11. Checklist finale

```text
[ ] mvn clean test
[ ] mvn clean package
[ ] WAR généré
[ ] WildFly lancé hors IDE
[ ] application déployée
[ ] PostgreSQL fonctionnel
[ ] login fonctionnel
[ ] logout fonctionnel
[ ] rôles fonctionnels
[ ] médecins affichés
[ ] slots affichés
[ ] réservation fonctionnelle
[ ] overlap bloqué
[ ] créneaux adjacents autorisés
[ ] annulation fonctionnelle
[ ] CSRF fonctionnel
[ ] REST fonctionnel
[ ] DTO utilisés
[ ] status HTTP corrects
[ ] test H2
[ ] test REST
[ ] test concurrence
[ ] aucun scriptlet
[ ] EntityManager uniquement Repository
[ ] aucun secret Git
[ ] .gitignore correct
[ ] README complet
[ ] api.md à jour
[ ] erd.md à jour
[ ] security.md à jour
[ ] PRODUCTION_CHECKLIST.md complète
[ ] AI_USAGE.md honnête
[ ] commits significatifs
[ ] tag final-submission
[ ] WAR reconstruit depuis le tag
[ ] viva préparé
```