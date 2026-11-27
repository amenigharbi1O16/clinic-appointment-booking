# Étape 6 — API REST, DTO et gestion des erreurs

## 1. Mission

Cette étape expose les fonctionnalités principales de l'application sous forme d'API REST.

L'objectif est de permettre à un client HTTP de communiquer avec l'application sans utiliser les JSP.

Le serveur doit retourner du JSON.

---

# 2. Pourquoi REST ?

L'application possède deux interfaces :

```text
Web
→ HTML/JSP

REST
→ JSON
```

Mais les deux doivent utiliser le même Service.

```text
Web ───────┐
           ↓
        Service
           ↑
REST ──────┘
```

Ainsi, la règle de réservation est la même pour les deux interfaces.

---

# 3. `RestApplication`

Il configure JAX-RS.

La racine de l'API est :

```text
/api
```

Une annotation comme :

```java
@ApplicationPath("/api")
```

indique le préfixe général des ressources REST.

---

# 4. `DoctorResource`

Cette ressource expose notamment :

```text
GET /api/doctors
```

et :

```text
GET /api/doctors/{id}/slots?date=YYYY-MM-DD
```

et :

```text
GET /api/doctors/{id}/schedule?date=YYYY-MM-DD
```

Le schedule est protégé.

---

# 5. `AppointmentResource`

Elle expose :

```text
POST /api/appointments
```

pour créer un rendez-vous.

Elle expose également :

```text
DELETE /api/appointments/{code}
```

pour annuler.

---

# 6. `AuthResource`

Elle permet de tester l'authentification REST :

```text
POST /api/auth/login
POST /api/auth/logout
```

---

# 7. DTO

Un DTO est un objet spécialement conçu pour transporter des données entre l'API et le client.

Exemples :

```text
DoctorDto
SlotDto
AppointmentRequestDto
AppointmentDto
ScheduleItemDto
ErrorDto
```

---

# 8. Pourquoi ne pas retourner les Entity ?

Une Entity JPA représente la persistance.

Un DTO représente le contrat API.

Retourner directement une Entity peut :

- exposer des champs privés ;
- exposer `passwordHash` ;
- déclencher du lazy loading ;
- créer des boucles JSON ;
- coupler l'API au modèle de DB.

Architecture correcte :

```text
Entity
 ↓
DtoMapper
 ↓
DTO
 ↓
JSON
```

---

# 9. `AppointmentRequestDto`

Ce DTO représente les données nécessaires à une réservation.

Exemples :

```text
doctorId
start
patientName
patientPhone
patientEmail
```

Il peut contenir des annotations de validation.

---

# 10. `AppointmentDto`

Il représente le résultat public d'une réservation.

Il peut contenir notamment :

```text
id
doctor
start
end
cancelCode
```

Il ne doit jamais contenir le `passwordHash`.

---

# 11. `ScheduleItemDto`

Le planning peut contenir des informations patient.

Il doit donc être réservé aux utilisateurs autorisés.

---

# 12. `ErrorDto`

Toutes les erreurs REST doivent avoir une forme contrôlée.

Exemple conceptuel :

```json
{
  "status": 409,
  "error": "OVERLAP",
  "message": "Le créneau est déjà réservé."
}
```

---

# 13. Codes HTTP

Le projet utilise notamment :

```text
200 OK
201 Created
204 No Content
400 Bad Request
401 Unauthorized
403 Forbidden
404 Not Found
409 Conflict
500 Internal Server Error
```

---

# 14. Pourquoi 201 ?

`POST /api/appointments` crée une nouvelle ressource.

La réponse doit donc utiliser :

```text
201 Created
```

et peut contenir un header :

```text
Location
```

pointant vers la ressource créée lorsque cela est approprié.

---

# 15. Pourquoi 204 ?

Une annulation réussie peut ne rien retourner.

Dans ce cas :

```text
204 No Content
```

est approprié.

---

# 16. Pourquoi 409 ?

Si le créneau est déjà pris, le problème n'est pas une requête syntaxiquement invalide.

C'est un conflit avec l'état actuel du système.

Donc :

```text
409 Conflict
```

est adapté.

---

# 17. ExceptionMappers

Les exceptions métier sont converties en réponses HTTP.

Exemples :

```text
BusinessExceptionMapper
ValidationExceptionMapper
GenericExceptionMapper
```

Flow :

```text
Service
 ↓
BusinessException
 ↓
ExceptionMapper
 ↓
HTTP status + ErrorDto
 ↓
JSON
```

---

# 18. Validation

Une requête JSON invalide doit produire :

```text
400 Bad Request
```

et non une stack trace.

---

# 19. Collection `clinic.http`

Le fichier :

```text
http/clinic.http
```

contient des requêtes permettant de tester les endpoints.

Il doit montrer :

- succès ;
- erreurs ;
- authentification ;
- autorisation ;
- réservation ;
- annulation.

---

# 20. Exemple de flow REST

```text
POST /api/appointments
       ↓
WildFly
       ↓
RestSecurityFilter
       ↓
AppointmentResource
       ↓
validation
       ↓
AppointmentService
       ↓
AppointmentRepository
       ↓
JPA/Hibernate
       ↓
Database
       ↓
Appointment
       ↓
DtoMapper
       ↓
AppointmentDto
       ↓
JSON
       ↓
HTTP 201
```

---

# 21. Critère de fin

Chaque endpoint doit être testé.

`api.md` doit correspondre exactement aux réponses réellement obtenues.

Les endpoints doivent utiliser les bons codes HTTP.

Les entités JPA ne doivent pas être retournées directement.

---

# 22. Questions du professeur

### Q1. Pourquoi DTO ?

Pour séparer le contrat API du modèle de persistance.

### Q2. Pourquoi ne pas retourner une Entity ?

Parce qu'elle peut exposer des données privées, déclencher du lazy loading et coupler l'API à la DB.

### Q3. Quand utiliser 201 ?

Lorsqu'une ressource est créée.

### Q4. Quand utiliser 204 ?

Lorsqu'une opération réussit sans contenu à retourner.

### Q5. Pourquoi 409 ?

Pour un conflit métier comme un créneau déjà pris.

### Q6. Pourquoi 400 ?

Pour une requête invalide ou une validation incorrecte.

### Q7. Qui transforme l'exception en JSON ?

L'`ExceptionMapper`.

### Q8. Pourquoi REST et Web doivent-ils utiliser le même Service ?

Pour garantir les mêmes règles métier.

### Q9. Où est la sécurité REST ?

Dans le filtre REST et dans les contrôles d'autorisation du Service.

### Q10. Pourquoi `@Path` ?

Pour associer une classe/méthode Java à une route HTTP REST.