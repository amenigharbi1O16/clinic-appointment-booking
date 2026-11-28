# Étape 7 — Tests unitaires, intégration, REST et concurrence

## 1. Mission

L'objectif est de prouver que l'application fonctionne correctement et que la partie difficile est réellement protégée.

Les tests ne doivent pas seulement vérifier que le code compile.

Ils doivent vérifier les règles métier.

---

# 2. Types de tests

## Test unitaire

Un composant est isolé.

Exemple :

```text
AppointmentService
+
mock Repository
```

Mockito peut être utilisé pour simuler les dépendances.

## Test d'intégration

Plusieurs composants réels fonctionnent ensemble.

Exemple :

```text
Repository
→ EntityManager
→ H2
```

## Test REST

Le test exerce une ressource REST.

## Test de concurrence

Deux opérations tentent simultanément de réserver le même créneau.

---

# 3. `TimeRangeTest`

Il vérifie la règle fondamentale.

Cas :

```text
09:00–09:30
09:30–10:00
```

doit être :

```text
false overlap
```

Puis :

```text
09:00–10:00
09:30–10:00
```

doit être :

```text
true overlap
```

---

# 4. `AppointmentServiceTest`

Il vérifie notamment :

- réservation ;
- conflit ;
- annulation ;
- règles métier ;
- appels aux repositories.

Mockito permet d'isoler le service.

---

# 5. `AuthorizationTest`

Il vérifie :

```text
Doctor A
→ accès à son planning
```

mais :

```text
Doctor A
→ planning Doctor B
→ 403
```

---

# 6. `AppointmentRepositoryH2Test`

Il utilise réellement H2.

Le but est de vérifier qu'une requête JPQL fonctionne réellement avec une base.

Ce n'est pas un simple mock.

Flow :

```text
Test
 ↓
Repository
 ↓
EntityManager
 ↓
Hibernate
 ↓
H2
 ↓
résultat
```

---

# 7. `ConcurrentBookingTest`

Deux threads réservent le même créneau.

Résultat :

```text
un succès
+
un conflit
```

Ce test est important car il vérifie la partie difficile.

---

# 8. Pourquoi le test doit échouer sans verrou ?

Parce qu'un bon test doit réellement détecter la condition qu'il protège.

Si retirer le verrou ne change jamais le résultat, le test ne prouve pas suffisamment que le mécanisme de concurrence est protégé.

---

# 9. `AppointmentResourceTest`

Il teste la couche REST.

Il vérifie notamment :

```text
status HTTP
JSON
validation
exceptions
```

---

# 10. `mvn test`

Commande :

```bash
mvn test
```

Maven compile puis exécute les tests.

Le résultat doit être vérifié.

---

# 11. Pourquoi tester H2 si PostgreSQL est utilisé en production ?

Parce que H2 permet des tests rapides et isolés.

Mais H2 et PostgreSQL peuvent avoir des différences.

Le projet exige donc également une validation du flux principal avec PostgreSQL en production.

---

# 12. Critère de fin

Les tests importants doivent passer :

```text
TimeRangeTest
AppointmentServiceTest
AvailabilityServiceTest
AppointmentRepositoryIntegrationTest
DoctorRepositoryIntegrationTest
OverlapQueryTest
ConcurrentBookingTest
UserServiceTest
SecurityFilterTest / CsrfFilterTest / RestSecurityFilterTest
RestApiHttpIntegrationTest
```

et :

```bash
mvn test
```

doit réussir.

> **État vérifié du 27 novembre 2026 :** `mvn clean package` exécute `126` tests (`124` tests unitaires, services Mockito, filtres, WebErrors, JAX-RS Grizzly/Jersey et H2 JPA réussis, `0` échec, `0` erreur) plus `2` tests PostgreSQL opt-in ignorés sans `CLINIC_PG_URL`. Les ajouts récents couvrent notamment la transition `BOOKED` -> `RECEPTION_ACTION_REQUIRED`, la restauration sous contrainte d'overlap (`AvailabilityServiceTest`), le remplacement atomique `rescheduleForReception` (`AppointmentServiceTest`), et le filtrage strict `BOOKED`-only dans `AppointmentRepositoryIntegrationTest` et `OverlapQueryTest`.

---

# 13. Questions du professeur

### Q1. Différence test unitaire/intégration ?

Un test unitaire isole une classe ; un test d'intégration utilise plusieurs composants réels.

### Q2. Pourquoi Mockito ?

Pour isoler un service de ses dépendances.

### Q3. Pourquoi H2 ?

Pour tester réellement JPA/repository sans dépendre d'une base externe.

### Q4. Pourquoi tester la concurrence ?

Parce que c'est la partie difficile du projet.

### Q5. Que doit prouver le test concurrent ?

Que deux réservations incompatibles ne peuvent pas toutes deux réussir.

### Q6. Pourquoi tester REST ?

Parce que le projet exige une preuve que la couche REST fonctionne réellement.

### Q7. Pourquoi H2 ne suffit-il pas ?

Parce que la production utilise PostgreSQL et que les deux moteurs peuvent se comporter différemment.

### Q8. Que se passe-t-il si on retire le verrou ?

Le test concurrent doit révéler le risque de double réservation.

### Q9. Pourquoi tester les frontières temporelles ?

Parce que la différence entre chevauchement et simple contact dépend précisément des bornes.

### Q10. Pourquoi tester les erreurs ?

Parce qu'une application correcte doit gérer les cas invalides et pas uniquement les happy paths.