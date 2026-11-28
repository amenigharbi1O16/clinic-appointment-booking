# Étape 4 — Flux Web : Servlets, JSP, validation et PRG

## 1. Mission

L'objectif est de construire l'interface Web complète.

Cette couche permet aux utilisateurs de communiquer avec l'application à travers un navigateur.

Elle doit prendre en charge :

- navigation ;
- formulaires ;
- réservation ;
- annulation ;
- disponibilité médecin ;
- planning ;
- réception ;
- validation ;
- messages d'erreur ;
- Post/Redirect/Get ;
- affichage sécurisé.

---

# 2. Architecture Web

Le navigateur ne communique pas directement avec le Service.

Il passe par un Servlet.

```text
Browser
    ↓
HTTP
    ↓
Servlet
    ↓
Service
    ↓
Repository
    ↓
Database
```

Pour le retour :

```text
Database
    ↓
Repository
    ↓
Service
    ↓
Servlet
    ↓
JSP
    ↓
Browser
```

---

# 3. Pourquoi les Servlets ?

Un servlet reçoit les requêtes HTTP.

Il peut lire :

```text
request.getParameter(...)
```

et produire une réponse ou un redirect.

Son rôle est de traduire HTTP vers l'application métier.

---

# 4. Pourquoi ne pas mettre le métier dans le Servlet ?

Parce que cela mélangerait deux responsabilités.

Le servlet doit comprendre :

```text
GET
POST
request
response
session
redirect
forward
```

Le service doit comprendre :

```text
reservation
overlap
authorization
availability
transaction
```

---

# 5. `SlotListServlet`

Il traite une requête de consultation des créneaux.

Flow :

```text
GET
→ SlotListServlet
→ lire doctorId/date
→ SlotService
→ AvailabilitySlotRepository
→ AppointmentRepository
→ calcul
→ JSP
```

La JSP affiche les créneaux disponibles.

---

# 6. `BookingServlet`

Il possède deux responsabilités HTTP :

### GET

Afficher le formulaire.

```text
GET /book
→ BookingServlet.doGet()
→ BookingDraft
→ book.jsp
```

### POST

Traiter le formulaire.

```text
POST /book
→ lire paramètres
→ validation
→ AppointmentService.book()
→ succès / erreur
```

---

# 7. POST/Redirect/GET

Après un POST réussi :

```text
POST
 ↓
Service
 ↓
Success
 ↓
Redirect
 ↓
GET
```

Cette technique est appelée Post/Redirect/Get.

Elle évite qu'un rafraîchissement du navigateur répète le POST.

Sans PRG :

```text
POST
→ booking
→ refresh
→ browser resubmit
→ second booking
```

Avec PRG :

```text
POST
→ booking
→ redirect
→ GET
```

---

# 8. `BookingDoneServlet`

Après la réservation, le navigateur est redirigé vers une page GET.

Le code d'annulation peut être conservé temporairement dans une information de session/flash.

Puis :

```text
GET /book/done
→ BookingDoneServlet
→ book-done.jsp
```

---

# 9. `Flash`

`Flash` sert à conserver temporairement un message entre deux requêtes.

Exemple :

```text
POST
→ réservation réussie
→ flash(code)
→ redirect
→ GET
→ afficher code
→ supprimer flash
```

Le message n'est pas conservé indéfiniment.

---

# 10. `CancelServlet`

Flow :

```text
GET
→ afficher formulaire

POST
→ lire code
→ AppointmentService.cancel(code)
→ succès
→ redirect
```

Les erreurs sont affichées sans exposer les détails techniques.

---

# 11. `AvailabilityServlet`

Le médecin utilise ce servlet pour :

- voir ses disponibilités ;
- ajouter une disponibilité ;
- supprimer une disponibilité.

Le servlet doit vérifier l'identité/session et appeler :

```text
AvailabilityService
```

Il ne doit pas modifier directement les entités JPA.

---

# 12. `ScheduleServlet`

Il permet à un médecin ou à la réception de consulter le planning.

Le médecin ne doit voir que les données auxquelles il est autorisé.

La propriété du planning est donc une règle de sécurité côté service.

---

# 13. Réception

Les servlets :

```text
ReceptionHomeServlet
ReceptionBookingServlet
UserAdminServlet
```

gèrent les opérations de réception.

Ils utilisent les services correspondants.

---

# 14. JSP

Les JSP servent uniquement à présenter les données.

Elles utilisent :

```text
EL
JSTL
```

Exemple :

```jsp
${doctor.name}
```

ou :

```jsp
<c:forEach var="doctor" items="${doctors}">
```

---

# 15. Pourquoi pas de scriptlet ?

Un scriptlet :

```jsp
<%
Java code
%>
```

mélange présentation et logique Java.

Il est interdit dans l'architecture demandée.

La JSP doit rester une couche d'affichage.

---

# 16. `WEB-INF/views`

Les JSP sont placées sous :

```text
WEB-INF/views/
```

Le navigateur ne peut pas les demander directement.

Il doit passer par le servlet.

Cela renforce la séparation :

```text
Browser
→ Servlet
→ JSP
```

---

# 17. Validation

La validation se fait à la frontière.

Exemples :

```text
email valide
date valide
start < end
paramètre obligatoire
doctorId valide
```

La validation de forme peut être faite avec Bean Validation.

Les règles métier restent dans les services.

---

# 18. Messages par champ

Lorsqu'un formulaire contient une erreur :

```text
POST
→ validation
→ erreur
→ forward
→ JSP
```

La JSP reçoit les erreurs et les affiche près du champ correspondant.

---

# 19. Forward vs Redirect

## Forward

Le serveur transmet la requête à une autre ressource sans créer une nouvelle requête HTTP.

Utilisation :

```text
POST incorrect
→ forward vers formulaire
```

Les attributs de requête restent disponibles.

## Redirect

Le serveur demande au navigateur d'effectuer une nouvelle requête.

Utilisation :

```text
POST réussi
→ redirect
→ GET
```

---

# 20. XSS

XSS signifie Cross-Site Scripting.

Le problème survient lorsqu'une donnée utilisateur est insérée dans HTML sans échappement.

La solution est de conserver l'échappement actif.

Utiliser :

```text
EL
JSTL
c:out
```

et ne pas désactiver inutilement :

```text
escapeXml
```

---

# 21. Critère de fin

Le flux patient complet doit fonctionner :

```text
liste médecins
→ créneaux
→ réservation
→ code
→ annulation
```

Un rafraîchissement après réservation ne doit pas recréer le rendez-vous.

De plus, les interfaces internes respectent strictement le cloisonnement des rôles :
- Dès qu'un utilisateur `DOCTOR` ou `RECEPTION` est authentifié, `layout/header.jspf`, `layout/footer.jspf` et `doctor/profile.jsp` suppriment tous les menus publics patient (`Home`, `Find a Doctor`, `Specialties`, `Cancel Appointment`, `Book an Appointment`, `Staff Login`) pour n'afficher que la navigation propre au rôle connecté.
- La réception dispose du workflow `/reception/reschedule` (`ReceptionRescheduleServlet` / `reception/reschedule.jsp`) pour replanifier un rendez-vous en conflit `RECEPTION_ACTION_REQUIRED`, ainsi que de deux formulaires dédiés (`Create Doctor Account` et `Create Reception Account`) et deux tableaux séparés (`Doctor Accounts` et `Reception Accounts`) sur `/reception/users`.

---

# 22. Questions du professeur

### Q1. Pourquoi PRG ?

Pour empêcher qu'un refresh répète le POST.

### Q2. Différence forward/redirect ?

Le forward reste dans la même requête serveur ; le redirect crée une nouvelle requête du navigateur.

### Q3. Pourquoi la JSP est sous WEB-INF ?

Pour empêcher l'accès direct et imposer le passage par le servlet.

### Q4. Pourquoi pas de métier dans le servlet ?

Parce que le métier appartient au Service et doit être partagé par Web et REST.

### Q5. Pourquoi pas de scriptlet ?

Pour séparer la présentation de la logique Java.

### Q6. Qu'est-ce que XSS ?

C'est l'exécution de contenu script injecté par un utilisateur dans une page.

### Q7. Où se trouve la validation métier ?

Dans le Service.

### Q8. Pourquoi utiliser `BookingDraft` ?

Pour conserver temporairement le choix entre plusieurs pages HTTP.

### Q9. Que se passe-t-il si on forward après un POST réussi ?

Le refresh peut resoumettre le POST.

### Q10. Pourquoi le servlet appelle le service ?

Parce que le servlet traduit HTTP et que le service applique les règles métier.