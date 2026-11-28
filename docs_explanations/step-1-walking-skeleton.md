# Étape 1 — Walking Skeleton : première version fonctionnelle

## 1. Mission

L'objectif de cette étape est de construire une première version extrêmement simple mais réellement fonctionnelle de l'application.

À la fin de l'étape, on doit avoir :

```text
Maven
→ WAR
→ WildFly
→ Database
→ Repository
→ Service
→ Servlet
→ JSP
→ Browser
```

et un login fonctionnel.

Cette étape sert à vérifier très tôt que les technologies communiquent correctement.

---

# 2. Pourquoi commencer par un Walking Skeleton ?

Il serait dangereux de développer toute l'application avant de vérifier :

- Maven ;
- Java ;
- Jakarta EE ;
- WildFly ;
- WAR ;
- datasource ;
- JPA ;
- H2 ;
- injection ;
- servlet ;
- JSP.

Si l'un de ces éléments est mal configuré, tout le projet serait bloqué plus tard.

Le walking skeleton permet donc de tester l'architecture de bout en bout.

---

# 3. `pom.xml`

## Mission

Le `pom.xml` est le fichier de configuration Maven.

Il indique :

- le type de projet ;
- la version Java ;
- les dépendances ;
- les plugins ;
- les profils ;
- le packaging.

Le packaging attendu est :

```xml
<packaging>war</packaging>
```

WAR signifie Web Application Archive.

Le WAR contient l'application web prête à être déployée sur WildFly.

---

# 4. Pourquoi Jakarta EE est `provided` ?

L'API Jakarta EE est fournie par le serveur Jakarta EE.

L'application utilise les classes Jakarta EE pendant la compilation, mais elle ne doit pas nécessairement embarquer toutes les implémentations du serveur dans le WAR.

On utilise donc :

```xml
<scope>provided</scope>
```

Cela signifie que l'environnement d'exécution, ici WildFly, fournit cette dépendance.

---

# 5. Structure minimale

La structure générale est :

```text
src/
├── main/
│   ├── java/
│   ├── resources/
│   │   └── META-INF/
│   │       └── persistence.xml
│   └── webapp/
│       └── WEB-INF/
│           ├── web.xml
│           ├── beans.xml
│           └── views/
└── test/
```

---

# 6. `beans.xml`

## Mission

`beans.xml` active/configure la découverte CDI.

Cela permet au conteneur de découvrir les beans CDI et de résoudre les injections comme :

```java
@Inject
```

Le fichier est placé sous :

```text
WEB-INF/beans.xml
```

---

# 7. `persistence.xml`

## Mission

`persistence.xml` définit l'unité de persistance.

Il indique notamment :

- le nom de la persistence unit ;
- le datasource ;
- le provider JPA ;
- les propriétés Hibernate ;
- les options de génération du schéma ;
- le logging SQL en développement.

Le flow est :

```text
Repository
    ↓
@PersistenceContext
    ↓
EntityManager
    ↓
Persistence Unit
    ↓
DataSource
    ↓
Database
```

---

# 8. Entités du squelette

On commence avec des entités simples comme :

```text
Specialty
Doctor
User
Role
```

`Doctor` peut référencer `Specialty`.

La relation correspond à :

```text
Specialty 1
     |
     |------ N
     |
   Doctor
```

---

# 9. `DoctorRepository`

## Mission

Le repository est le premier composant qui communique avec JPA.

Il possède l'`EntityManager`.

Exemple conceptuel :

```text
DoctorRepository
→ EntityManager
→ JPQL
→ Database
```

Le repository contient la requête :

```text
findAll()
```

pour récupérer les médecins.

La requête doit utiliser un paramètre nommé lorsqu'un paramètre existe.

---

# 10. `DoctorService`

## Mission

Le service fournit une interface métier au Web.

Le servlet ne connaît pas JPA.

Il appelle :

```text
DoctorListServlet
→ DoctorService
→ DoctorRepository
```

Le service peut être :

```java
@Stateless
```

Cela signifie que le conteneur gère le cycle de vie d'un bean sans état conversationnel permanent.

---

# 11. `DoctorListServlet`

## Mission

Le servlet traduit une requête HTTP en appel métier.

Le flow :

```text
Browser
→ GET /doctors
→ DoctorListServlet
→ DoctorService
→ DoctorRepository
→ EntityManager
→ Database
```

Puis le résultat revient :

```text
Database
→ Repository
→ Service
→ Servlet
→ JSP
→ Browser
```

Le servlet place la liste dans les attributs de requête :

```text
request
→ doctors
```

puis effectue un `forward` vers la JSP.

---

# 12. JSP

La JSP est responsable de l'affichage.

Elle doit utiliser :

- EL ;
- JSTL.

Exemple :

```jsp
${doctor.name}
```

ou :

```jsp
<c:forEach>
```

Il ne faut pas utiliser de scriptlet :

```jsp
<%
...
%>
```

---

# 13. Login

Le login suit :

```text
Browser
→ LoginServlet
→ AuthService
→ UserRepository
→ Database
```

Le mot de passe saisi n'est pas comparé à un mot de passe en clair.

Il est vérifié avec BCrypt.

```text
password fourni
       ↓
BCrypt verify
       ↓
passwordHash DB
```

---

# 14. `PasswordHasher`

Le `PasswordHasher` centralise :

- le hash ;
- la vérification.

Le coût BCrypt doit respecter le minimum prévu par le projet.

Le service `AuthService` utilise ce composant.

---

# 15. Session

Après une connexion réussie, l'utilisateur est enregistré dans la session.

Une nouvelle session doit être utilisée ou l'identifiant de session doit être changé afin d'éviter la session fixation.

Au logout :

```java
session.invalidate();
```

est utilisé.

---

# 16. `DataSeeder`

En développement, un `@Singleton` avec démarrage automatique peut créer des données de test.

Exemple :

```java
@Singleton
@Startup
```

Il peut créer :

- spécialités ;
- médecins ;
- comptes de test.

Il utilise les repositories et `PasswordHasher`.

Il doit être désactivé ou contrôlé en production.

---

# 17. WildFly

WildFly exécute l'application.

Le flux est :

```text
mvn clean package
       ↓
target/*.war
       ↓
WildFly
       ↓
déploiement
       ↓
application accessible
```

Le serveur doit être lancé séparément de l'IDE.

---

# 18. Commandes importantes

Compilation + tests :

```bash
mvn clean test
```

Packaging :

```bash
mvn clean package
```

Lancement WildFly depuis le terminal :

```powershell
.\bin\standalone.bat
```

Déploiement du WAR généré (`<finalName>clinic-booking</finalName>` dans `pom.xml`) :

```text
target/clinic-booking.war
```

> Note : aucun rendez-vous ou jeu factice n'est codé en dur côté UI/services ; seul `DataSeeder` (actif uniquement en profil `dev` avec `clinic.seed.enabled=true`) insère les comptes de test et créneaux initiaux en base.

---

# 19. Critère de fin

On doit pouvoir :

1. compiler ;
2. générer le WAR ;
3. démarrer WildFly ;
4. déployer le WAR ;
5. accéder à `/doctors` ;
6. voir les médecins ;
7. se connecter ;
8. se déconnecter ;
9. observer les requêtes SQL en développement.

---

# 20. Questions du professeur

### Q1. Pourquoi le WAR ?

Parce que l'application est une application web Jakarta EE destinée à être déployée sur un serveur comme WildFly.

### Q2. Pourquoi `provided` pour Jakarta EE ?

Parce que WildFly fournit les APIs et implémentations nécessaires à l'exécution.

### Q3. Pourquoi `@Stateless` ?

Parce que le service ne doit pas conserver un état conversationnel entre deux appels.

### Q4. Pourquoi `@Singleton` pour le DataSeeder ?

Parce qu'on veut une seule instance globale capable d'exécuter l'initialisation.

### Q5. Pourquoi le servlet ne touche-t-il pas directement la DB ?

Pour respecter la séparation Web → Service → Repository.

### Q6. Que fait `@PersistenceContext` ?

Il demande au conteneur de fournir un `EntityManager` géré par le contexte de persistance.

### Q7. Pourquoi BCrypt ?

Parce qu'un mot de passe ne doit pas être stocké en clair et que BCrypt est conçu pour le stockage sécurisé des mots de passe.

### Q8. Pourquoi une session ?

Parce que l'état d'authentification doit être conservé entre plusieurs requêtes HTTP.

### Q9. Pourquoi la JSP est-elle sous `WEB-INF` ?

Pour empêcher un accès direct à la JSP et forcer le passage par le contrôleur/servlet.

### Q10. Pourquoi tester WildFly hors IDE ?

Parce que le projet doit fonctionner dans un environnement de serveur réel et pas uniquement dans la configuration de l'IDE.