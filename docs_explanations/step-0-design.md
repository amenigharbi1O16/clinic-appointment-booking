# Étape 2 — Modèle JPA complet et persistance

## 1. Mission

L'objectif est maintenant de construire le modèle de données complet.

Cette étape transforme le modèle conceptuel défini à l'étape 0 en classes Java persistantes.

Le système doit avoir au minimum cinq entités et des relations cohérentes.

Le modèle recommandé par le projet est :

```text
User
Specialty
Doctor
AvailabilitySlot
Appointment
```

---

# 2. Pourquoi JPA ?

JPA permet de représenter les données de la base sous forme d'objets Java.

Au lieu de manipuler partout du SQL brut :

```text
Java
→ Entity
→ JPA
→ Hibernate
→ SQL
→ Database
```

Hibernate est l'implémentation JPA utilisée par l'environnement Jakarta EE.

---

# 3. Entité `User`

L'entité `User` représente un utilisateur authentifié.

Elle contient notamment :

```text
id
email
passwordHash
fullName
role
active
```

L'identifiant de connexion effectif est `email` (unique). Le mot de passe réel n'est jamais stocké : seul le hash BCrypt (`$2a$12$...`) est persisté. Les patients restent anonymes sans compte `User`.

---

# 4. Enum `Role`

Le rôle doit être représenté clairement.

Par exemple :

```text
DOCTOR
RECEPTION
```

L'enum permet d'éviter les chaînes arbitraires.

La persistance doit utiliser :

```java
@Enumerated(EnumType.STRING)
```

et non `ORDINAL`.

Pourquoi ?

Avec `STRING` :

```text
DOCTOR
RECEPTION
```

est stocké explicitement.

Avec `ORDINAL`, la valeur dépendrait de la position dans l'enum.

Une modification de l'ordre pourrait donc rendre les anciennes données incorrectes.

---

# 5. Entité `Specialty`

Elle représente une spécialité médicale.

Exemples :

```text
Cardiology
Dermatology
General Medicine
```

Un médecin appartient à une spécialité.

---

# 6. Relation Specialty → Doctor

La relation est :

```text
Specialty 1
    |
    | 1..N
    |
Doctor N
```

Un médecin possède une spécialité.

Une spécialité peut être associée à plusieurs médecins.

Côté `Doctor` :

```java
@ManyToOne
```

Côté `Specialty` :

```java
@OneToMany(mappedBy = "specialty")
```

`mappedBy` indique que la relation est contrôlée par l'attribut `specialty` de `Doctor`.

---

# 7. Entité `AvailabilitySlot`

Elle représente une période pendant laquelle un médecin est disponible.

Elle doit contenir notamment :

```text
id
doctor
start
end
```

La relation est :

```text
Doctor 1
    |
    | 1..N
    |
AvailabilitySlot N
```

Un médecin peut avoir plusieurs disponibilités.

---

# 8. Entité `Appointment`

Elle représente un rendez-vous réservé.

Elle contient notamment :

```text
id
doctor
bookedBy
rescheduledTo
startTime
endTime
patientName
patientPhone
patientEmail
code
status (BOOKED, RECEPTION_ACTION_REQUIRED, RESCHEDULED, CANCELLED)
receptionActionRequired
createdAt
```

Le rendez-vous appartient à un médecin.

Plusieurs rendez-vous peuvent appartenir au même médecin.

---

# 9. Relation Doctor → Appointment

```text
Doctor 1
    |
    | 1..N
    |
Appointment N
```

Côté `Appointment` :

```java
@ManyToOne
```

Côté `Doctor` :

```java
@OneToMany(mappedBy = "doctor")
```

---

# 10. Pourquoi `LAZY` ?

Pour les collections, `FetchType.LAZY` évite de charger automatiquement toutes les données associées.

Par exemple, charger un médecin ne signifie pas forcément qu'on doit immédiatement charger tous ses rendez-vous.

Cela réduit les données chargées.

Mais cela implique qu'il faut faire attention au lazy loading hors transaction.

---

# 11. Pourquoi `EntityManager` uniquement dans les repositories ?

L'architecture impose :

```text
Service
    ↓
Repository
    ↓
EntityManager
```

Le service décide :

```text
est-ce que l'opération est autorisée ?
```

Le repository décide :

```text
comment lire/écrire dans la base ?
```

Cette séparation permet de tester les règles métier sans dépendre directement de JPA.

---

# 12. JPQL

Les repositories utilisent JPQL.

JPQL travaille sur les entités Java plutôt que directement sur les tables SQL.

Exemple conceptuel :

```text
SELECT d
FROM Doctor d
WHERE d.specialty.name = :specialty
```

Le paramètre :

```text
:specialty
```

est ensuite fourni avec :

```java
setParameter("specialty", value)
```

---

# 13. Pourquoi les paramètres nommés ?

Ils empêchent de construire une requête dangereuse avec des chaînes utilisateur.

Mauvaise approche :

```java
"... WHERE name = '" + userInput + "'"
```

Bonne approche :

```java
query.setParameter("name", userInput);
```

Cela réduit notamment le risque d'injection.

---

# 14. Cohérence Entity → Repository → Service

Le flow est :

```text
Entity
   ↓
Repository
   ↓
Service
```

Exemple :

```text
Doctor.java
   ↓
DoctorRepository.java
   ↓
DoctorService.java
   ↓
DoctorListServlet.java
   ↓
doctors.jsp
```

Chaque couche utilise le résultat de la précédente.

---

# 15. `@Entity`

```java
@Entity
```

indique que la classe Java représente une entité persistante gérée par JPA.

---

# 16. `@Id`

```java
@Id
```

identifie la clé primaire de l'entité.

---

# 17. `@GeneratedValue`

Cette annotation indique que la valeur de l'identifiant est générée automatiquement.

Le choix de génération dépend de la stratégie utilisée par la base et Hibernate.

---

# 18. `@ManyToOne`

Elle représente plusieurs objets qui peuvent appartenir à un même objet.

Exemple :

```text
plusieurs Doctors
→ une Specialty
```

ou :

```text
plusieurs Appointments
→ un Doctor
```

---

# 19. `@OneToMany`

Elle représente le côté inverse :

```text
un Doctor
→ plusieurs Appointments
```

ou :

```text
un Doctor
→ plusieurs AvailabilitySlots
```

---

# 20. `mappedBy`

`mappedBy` indique le nom de l'attribut qui possède réellement la relation de l'autre côté.

Exemple conceptuel :

```java
@OneToMany(mappedBy = "doctor")
```

signifie que l'attribut `doctor` de l'entité enfant contrôle la relation.

---

# 21. Cohérence avec la base

Le modèle Java doit correspondre au modèle relationnel.

```text
User
    ↓
USER

Specialty
    ↓
SPECIALTY

Doctor
    ↓
DOCTOR

AvailabilitySlot
    ↓
AVAILABILITY_SLOT

Appointment
    ↓
APPOINTMENT
```

Les clés étrangères représentent les relations.

---

# 22. DataSeeder

Le seeder crée des données de développement.

Il peut créer :

```text
Specialties
Doctors
Users
```

Il permet de tester l'application sans saisir manuellement toutes les données.

Il doit être contrôlé pour ne pas créer automatiquement des comptes de test dangereux en production.

---

# 23. Commandes

Tester :

```bash
mvn test
```

Construire :

```bash
mvn clean package
```

---

# 24. Critère de fin

L'étape est terminée lorsque :

- toutes les entités nécessaires existent ;
- les relations sont cohérentes ;
- les repositories fonctionnent ;
- les requêtes JPQL fonctionnent ;
- l'EntityManager reste dans les repositories ;
- H2 peut créer/utiliser le modèle ;
- les données de test existent ;
- le modèle correspond à `erd.md`.

---

# 25. Questions du professeur

### Q1. Pourquoi `@Entity` ?

Pour indiquer que l'objet Java est géré et persisté par JPA.

### Q2. Pourquoi `EnumType.STRING` ?

Pour stocker la valeur textuelle du rôle et éviter qu'une modification de l'ordre de l'enum casse les données.

### Q3. Pourquoi `ManyToOne` entre Doctor et Specialty ?

Parce que plusieurs médecins peuvent avoir la même spécialité.

### Q4. Pourquoi `OneToMany` est-il accompagné de `ManyToOne` ?

Parce qu'une relation bidirectionnelle représente les deux directions de navigation.

### Q5. Pourquoi `mappedBy` ?

Pour indiquer quel côté possède réellement la relation.

### Q6. Pourquoi `LAZY` ?

Pour éviter de charger inutilement toutes les relations.

### Q7. Qu'est-ce qu'un paramètre nommé JPQL ?

C'est un placeholder comme `:doctorId` auquel on associe une valeur avec `setParameter`.

### Q8. Pourquoi ne pas écrire du SQL partout ?

Parce que JPA/JPQL permet de conserver une séparation entre le modèle objet et la persistance et de bénéficier de la gestion du contexte de persistance.

### Q9. Pourquoi EntityManager uniquement dans Repository ?

Parce que le Repository est responsable de la persistance alors que le Service est responsable du métier.

### Q10. Pourquoi cinq entités ?

Parce que le projet impose au minimum cinq entités, mais surtout parce que ces entités représentent réellement les concepts nécessaires au domaine.