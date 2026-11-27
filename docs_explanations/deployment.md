# Déploiement complet — Clinic Appointment Booking

## 1. Objectif

Ce document explique comment passer :

```text
source code
→ Maven
→ WAR
→ WildFly
→ datasource
→ PostgreSQL
→ application
```

---

# 2. Prérequis

Installer/configurer :

```text
JDK
Maven
WildFly
PostgreSQL
Git
```

Vérifier Java :

```bash
java -version
```

Vérifier Maven :

```bash
mvn -version
```

Vérifier Git :

```bash
git --version
```

---

# 3. Build développement

```bash
mvn clean test
```

Puis :

```bash
mvn clean package
```

Résultat :

```text
target/*.war
```

---

# 4. Démarrer WildFly

Depuis le dossier WildFly :

```powershell
.\bin\standalone.bat
```

WildFly démarre son serveur standalone.

Il initialise notamment :

- Undertow ;
- CDI ;
- EJB ;
- JPA ;
- datasources ;
- JAX-RS.

---

# 5. Déploiement du WAR

Déployer le WAR sur le serveur WildFly.

Le déploiement peut être effectué via :

- deployment scanner ;
- CLI WildFly ;
- mécanisme de déploiement prévu par l'environnement.

Le WAR doit apparaître comme déployé sans erreur dans le log serveur.

---

# 6. Déploiement PostgreSQL

Créer la base PostgreSQL.

Puis :

```text
PostgreSQL
 ↓
database
 ↓
schema
 ↓
user
```

Le serveur WildFly reçoit les paramètres de connexion via sa configuration.

---

# 7. Datasource WildFly

La datasource relie l'application à PostgreSQL.

```text
Application
 ↓
JPA
 ↓
JNDI
 ↓
WildFly DataSource
 ↓
PostgreSQL
```

L'application ne doit pas gérer elle-même une connexion JDBC globale.

---

# 8. Credentials

Les credentials doivent rester hors du repository.

Utiliser :

```text
environment variables
```

ou :

```text
WildFly configuration
```

---

# 9. Profil production

Construire :

```bash
mvn -Pprod clean package
```

Le profil prod doit sélectionner la configuration PostgreSQL et :

```text
hbm2ddl.auto=validate
```

---

# 10. Vérification

Après déploiement :

```text
WildFly
 ↓
WAR
 ↓
Persistence Unit
 ↓
DataSource
 ↓
PostgreSQL
```

Tester ensuite :

```text
GET doctors
→ slots
→ booking
→ cancellation
```

---

# 11. Vérification REST

Tester :

```text
GET /api/doctors
GET /api/doctors/{id}/slots
POST /api/appointments
DELETE /api/appointments/{code}
GET /api/doctors/{id}/schedule
```

---

# 12. Sauvegarde PostgreSQL

Pour sauvegarder :

```bash
pg_dump
```

Pour restaurer :

```bash
psql
```

Les paramètres exacts doivent être ceux de l'environnement de production.

---

# 13. Problèmes à vérifier

Si l'application ne démarre pas :

```text
WildFly log
→ deployment error
→ datasource
→ persistence.xml
→ PostgreSQL
```

Si JPA échoue :

```text
persistence unit
→ JNDI datasource
→ DB credentials
→ schema
→ entity mappings
```

Si REST échoue :

```text
ApplicationPath
→ Resource
→ filter
→ service
→ DTO
```

---

# 14. Critère de succès

Le déploiement est considéré réussi lorsque :

```text
mvn clean package
        ↓
WAR
        ↓
WildFly
        ↓
PostgreSQL
        ↓
application accessible
        ↓
functional tests pass
```

et que le serveur démarre sans erreur critique.