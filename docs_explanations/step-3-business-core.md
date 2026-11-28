# Étape 3 — Cœur métier, réservation, chevauchement et concurrence

## 1. Mission

Cette étape contient la partie la plus importante et la plus difficile du projet.

Elle doit permettre de :

- calculer les créneaux ;
- réserver ;
- annuler ;
- vérifier les disponibilités ;
- empêcher les chevauchements ;
- gérer les erreurs métier ;
- gérer la concurrence.

Le guide considère cette partie comme la "hard part".

---

# 2. Classe `TimeRange`

`TimeRange` représente un intervalle de temps.

Elle contient :

```text
start
end
```

Elle vérifie :

```text
start < end
```

Elle expose une logique :

```text
overlaps(other)
```

Cette classe est indépendante de JPA et HTTP.

C'est volontaire.

Elle peut donc être testée très facilement.

---

# 3. Règle de chevauchement

Pour deux intervalles :

```text
existing = [existing.start, existing.end)
requested = [requested.start, requested.end)
```

il existe un chevauchement si :

```text
existing.start < requested.end
AND
existing.end > requested.start
```

---

# 4. Exemples

## Autorisé

```text
09:00–09:30
09:30–10:00
```

Les intervalles se touchent mais ne se chevauchent pas.

## Refusé

```text
09:00–10:00
09:30–10:30
```

Ils se chevauchent.

## Refusé

```text
09:00–10:00
09:00–10:00
```

Ils sont identiques.

## Refusé

```text
09:00–11:00
09:30–10:00
```

Le deuxième intervalle est complètement à l'intérieur du premier.

---

# 5. Pourquoi ne pas mettre cette logique dans le servlet ?

Parce qu'elle constitue une règle métier.

Le servlet ne doit faire que :

```text
HTTP
→ paramètres
→ validation
→ service
```

Le service fait :

```text
règles métier
→ transaction
→ repositories
```

Cette séparation est essentielle.

---

# 6. `AppointmentService`

Le service principal de réservation est un bean métier.

Il peut être :

```java
@Stateless
```

Il contient notamment :

```text
book()
cancel()
scheduleFor()
```

---

# 7. Pourquoi `@Stateless` ?

Une réservation ne nécessite pas de conserver un état conversationnel dans une instance particulière du service.

Le conteneur peut donc gérer plusieurs appels indépendants.

Le service est principalement :

```text
entrée
→ traitement métier
→ résultat
```

---

# 8. `book()`

Le flow de réservation est :

```text
BookingServlet / AppointmentResource
        ↓
AppointmentService.book()
        ↓
validation métier
        ↓
verrou du médecin
        ↓
vérification disponibilité
        ↓
recherche chevauchement
        ↓
création Appointment
        ↓
commit
```

---

# 9. Transaction

La réservation doit être atomique.

Le principe est :

```text
BEGIN
   |
   +-- vérifier
   |
   +-- verrouiller
   |
   +-- vérifier overlap
   |
   +-- INSERT
   |
COMMIT
```

Si une exception métier ou technique impose l'annulation :

```text
ROLLBACK
```

---

# 10. Pourquoi verrouiller le médecin ?

Supposons :

```text
Thread A
→ vérifie
→ 0 rendez-vous

Thread B
→ vérifie
→ 0 rendez-vous

Thread A
→ insert

Thread B
→ insert
```

Les deux peuvent croire que le créneau est libre.

Le verrou permet de sérialiser l'accès critique.

```text
Thread A
→ lock Doctor
→ check
→ insert
→ commit
→ unlock

Thread B
→ attend
→ lock Doctor
→ check
→ conflit
→ 409
```

---

# 11. `AppointmentRepository`

Il contient les requêtes de persistance.

Une méthode importante est :

```text
countOverlapping(...)
```

Elle recherche les rendez-vous qui chevauchent l'intervalle demandé.

Elle utilise JPQL avec paramètres nommés.

---

# 12. `findForUpdate()`

Le repository peut récupérer le médecin avec un verrou pessimiste adapté.

Le but n'est pas simplement de lire le médecin.

Le but est de protéger la section critique de réservation.

---

# 13. Pourquoi le verrou se trouve dans le Repository ?

Parce que le Repository est responsable de la manière dont la base applique la persistance et les verrous.

Le Service décide :

```text
il faut réserver
```

Le Repository décide :

```text
comment verrouiller la donnée
```

---

# 14. `ClinicConfig`

`ClinicConfig` est un composant global.

Il peut être :

```java
@Singleton
```

Il contient notamment :

- `ZoneId` ;
- `Clock` ;
- durée des créneaux ;
- timeout du verrou.

---

# 15. Pourquoi `@Singleton` ?

Parce que ces paramètres sont partagés par l'application.

Il n'est pas nécessaire de créer une configuration indépendante pour chaque requête.

---

# 16. Pourquoi injecter `Clock` ?

Au lieu de faire partout :

```java
LocalDateTime.now()
```

on peut utiliser une horloge injectée.

Cela permet de contrôler le temps pendant les tests.

Exemple :

```text
production
→ vraie horloge

test
→ horloge fixe
```

Les tests deviennent déterministes.

---

# 17. `SlotService`

`SlotService` calcule les créneaux libres.

Il utilise :

```text
AvailabilitySlotRepository
AppointmentRepository
TimeRange
ClinicConfig
```

Le flow est :

```text
Doctor
   ↓
AvailabilitySlot
   ↓
rendez-vous existants
   ↓
soustraction des périodes occupées
   ↓
créneaux disponibles
```

---

# 18. Exemple

Disponibilité :

```text
09:00–12:00
```

Rendez-vous :

```text
10:00–10:30
```

Créneaux disponibles :

```text
09:00–09:30
09:30–10:00
10:30–11:00
11:00–11:30
11:30–12:00
```

La taille du pas est contrôlée par la configuration.

---

# 19. `AvailabilityService`

Ce service gère :

- ajout de disponibilité ;
- suppression ;
- validation des heures ;
- contrôle des rendez-vous existants.

Il peut utiliser :

```java
@Transactional
```

selon la forme CDI choisie dans le projet.

Le guide distingue ici le bean CDI avec `@Transactional` du service EJB `@Stateless`.

---

# 20. `BookingDraft`

`BookingDraft` est un bean :

```java
@SessionScoped
```

Il conserve temporairement le choix de l'utilisateur entre plusieurs pages.

Exemple :

```text
Page des slots
      ↓
doctorId + start
      ↓
BookingDraft
      ↓
page de réservation
```

---

# 21. Pourquoi `@SessionScoped` ?

Parce que les informations doivent rester disponibles pendant plusieurs requêtes du même utilisateur.

Contrairement à `@Stateless`, il conserve un état conversationnel.

Il doit être `Serializable` selon les exigences du scope.

---

# 22. Exceptions métier

Le projet utilise notamment :

```text
BusinessException
OverlapException
InvalidTimeRangeException
OutsideAvailabilityException
ResourceNotFoundException
ForbiddenOperationException
```

Ces exceptions permettent de distinguer les différents problèmes.

Par exemple :

```text
OverlapException
→ créneau déjà pris
→ web : message utilisateur
→ REST : 409
```

---

# 23. `CodeGenerator`

Le code d'annulation doit être généré aléatoirement.

Le composant utilise :

```text
SecureRandom
```

Le code doit être suffisamment long et imprévisible.

Le code est ensuite associé à l'`Appointment`.

---

# 24. Annulation

Le flow :

```text
CancelServlet
       ↓
AppointmentService.cancel(code)
       ↓
rechercher appointment
       ↓
vérifier existence
       ↓
vérifier état
       ↓
vérifier date
       ↓
annuler
       ↓
commit
```

Si le code n'existe pas :

```text
ResourceNotFoundException
```

Si le rendez-vous est déjà annulé :

```text
no-op
```

selon la règle prévue.

Si l'annulation est interdite :

```text
exception métier
```

---

# 25. Tests obligatoires de chevauchement

Les cas suivants doivent être testés :

```text
09:00–09:30 + 09:30–10:00 → autorisé
09:00–10:00 + 09:30–10:30 → refusé
09:00–10:00 + 09:00–10:00 → refusé
09:00–10:00 + 08:00–09:00 → autorisé
09:00–10:00 + 10:00–11:00 → autorisé
09:00–10:00 + 08:30–10:30 → refusé
09:00–10:00 + 09:30–09:45 → refusé
```

---

# 26. Test de concurrence

Deux threads tentent de réserver le même créneau.

Résultat attendu :

```text
Thread A → succès
Thread B → conflit
```

ou l'inverse.

Mais jamais :

```text
A → succès
B → succès
```

pour deux rendez-vous incompatibles.

---

# 27. Critère de fin

L'étape est terminée lorsque :

- `TimeRange` fonctionne ;
- les cas limites passent ;
- la réservation fonctionne ;
- l'annulation et la replanification atomique (`rescheduleForReception`) fonctionnent ;
- les conflits de disponibilité basculent les rendez-vous découverts vers `RECEPTION_ACTION_REQUIRED` (retirés des plannings et créneaux actifs `BOOKED`) ;
- les créneaux sont calculés ;
- les exceptions sont propres (`AppointmentConflictException`, etc.) ;
- le verrou fonctionne ;
- le test concurrent passe ;
- la transaction protège l'opération.

> **Mise à jour d'implémentation :** `AppointmentStatus` distingue désormais quatre états : `BOOKED`, `RECEPTION_ACTION_REQUIRED`, `RESCHEDULED` et `CANCELLED`. Seuls les rendez-vous `BOOKED` bloquent un créneau et apparaissent comme consultations actives. Lorsqu'un médecin réduit ou supprime une disponibilité (ou est désactivé), `AvailabilityService.recalculateFutureFlags()` passe les rendez-vous futurs découverts à `RECEPTION_ACTION_REQUIRED` dans la même transaction. La réception peut alors annuler (`CANCELLED`) ou replanifier atomiquement (`RESCHEDULED` + nouveau `BOOKED` lié par `rescheduledTo`).

---

# 28. Questions du professeur

### Q1. Pourquoi 09:30 après 09:30 est autorisé ?

Parce que les intervalles sont semi-ouverts et que la condition utilise `<` et `>`.

### Q2. Pourquoi `verify then insert` ne suffit pas ?

Parce que deux threads peuvent effectuer la vérification avant que l'un d'eux fasse l'insertion.

### Q3. Pourquoi un verrou ?

Pour sérialiser l'accès à la section critique de réservation.

### Q4. Où commence la transaction ?

Dans la couche service, autour de l'opération métier.

### Q5. Que se passe-t-il en cas d'exception ?

La transaction est rollbackée selon le type d'exception et la configuration transactionnelle.

### Q6. Pourquoi `TimeRange` est séparé de JPA ?

Parce qu'il représente une règle de domaine indépendante de la base et doit être facilement testable.

### Q7. Pourquoi `@SessionScoped` pour `BookingDraft` ?

Parce que le choix du patient doit survivre entre plusieurs requêtes/pages.

### Q8. Pourquoi `@Singleton` pour `ClinicConfig` ?

Parce que la configuration est partagée.

### Q9. Comment sont gérés les beans services (EJB vs CDI) ?

`AuthService`, `DoctorService` et `SlotService` sont des EJB `@Stateless`, tandis qu'`AppointmentService`, `AvailabilityService` et `UserService` sont des beans CDI `@ApplicationScoped` délimités par `@Transactional` (avec `@ApplicationException(rollback = true)` sur `BusinessException`). Les règles métier restent centralisées dans les services sans état conversationnel d'instance.

### Q10. Que se passe-t-il si on retire le verrou ?

Deux transactions concurrentes peuvent éventuellement observer la même disponibilité et insérer deux rendez-vous incompatibles.