# Étape 8 — Production, PostgreSQL, WildFly et déploiement

## 1. Mission

Cette étape transforme l'application de développement en application déployable dans un environnement propre.

Le but est de prouver que :

```text
WAR
→ WildFly
→ PostgreSQL
→ application fonctionnelle
```

fonctionne sans dépendre de l'IDE.

---

# 2. Différence développement / production

## Développement

```text
H2
```

peut être utilisé.

Les données de test peuvent être générées automatiquement.

Les logs SQL peuvent être activés.

## Production

```text
PostgreSQL
```

est utilisé.

Les credentials viennent de la configuration serveur/environnement.

La génération automatique destructive du schéma n'est pas utilisée.

---

# 3. Pourquoi PostgreSQL ?

PostgreSQL est la base prévue pour la production.

Le projet doit être capable de fonctionner contre une base réelle indépendante de l'environnement de développement.

---

# 4. DataSource

WildFly possède une datasource.

Le flow est :

```text
Application
 ↓
JPA
 ↓
Persistence Unit
 ↓
JNDI DataSource
 ↓
PostgreSQL
```

L'application ne doit pas créer elle-même une connexion JDBC partout.

Le serveur gère la datasource.

---

# 5. `persistence.xml`

Le profil de production doit sélectionner la datasource PostgreSQL.

Le comportement de génération du schéma doit être :

```text
validate
```

et non :

```text
update
```

---

# 6. Pourquoi `validate` ?

`validate` vérifie que le schéma existant correspond au modèle attendu.

Il ne modifie pas automatiquement la structure de production.

`update` pourrait modifier silencieusement le schéma.

Cela est dangereux en production.

---

# 7. Credentials

Les credentials ne doivent jamais être écrits dans le code.

Ils doivent venir :

```text
environment variable
```

ou :

```text
WildFly server configuration
```

Ainsi, le dépôt Git ne contient pas le mot de passe.

---

# 8. Profil Maven

Le projet utilise un profil de production.

Commande prévue :

```bash
mvn -Pprod clean package
```

Le profil sélectionne la configuration appropriée.

---

# 9. WAR

Maven produit :

```text
target/*.war
```

Ce WAR contient l'application web.

Il peut être déployé sur WildFly.

---

# 10. Déploiement

Flow :

```text
Code
 ↓
Maven
 ↓
mvn -Pprod clean package
 ↓
WAR
 ↓
WildFly
 ↓
deployment
 ↓
application
 ↓
PostgreSQL
```

---

# 11. Pourquoi tester hors IDE ?

Parce que le professeur doit pouvoir lancer le projet dans un environnement propre.

Le fonctionnement ne doit pas dépendre :

- d'un plugin IDE ;
- d'une configuration locale cachée ;
- d'un serveur démarré automatiquement par IntelliJ.

---

# 12. Vérifications

Après déploiement :

```text
WildFly démarre
↓
WAR déployé
↓
datasource accessible
↓
JPA démarre
↓
application démarre
↓
GET doctors
↓
slots
↓
booking
↓
cancel
```

---

# 13. PostgreSQL et différences avec H2

H2 et PostgreSQL peuvent avoir des différences.

Il faut donc tester le flux principal sur PostgreSQL.

Si une différence apparaît :

1. l'identifier ;
2. la documenter ;
3. corriger le code si nécessaire ;
4. retester.

---

# 14. Sauvegarde

La base PostgreSQL peut être sauvegardée avec :

```bash
pg_dump
```

et restaurée avec :

```bash
psql
```

Les commandes exactes doivent être conservées dans la checklist de production.

---

# 15. Critère de fin

L'étape est terminée lorsque :

- PostgreSQL est installé/configuré ;
- la datasource WildFly fonctionne ;
- le profil prod fonctionne ;
- `hbm2ddl.auto=validate` est utilisé ;
- les credentials ne sont pas dans Git ;
- le WAR est construit ;
- WildFly démarre ;
- le WAR est déployé ;
- l'application communique avec PostgreSQL ;
- le flux principal fonctionne.

---

# 16. Questions du professeur

### Q1. Pourquoi ne pas utiliser `update` en production ?

Parce qu'il peut modifier automatiquement le schéma de production.

### Q2. Pourquoi `validate` ?

Pour vérifier la cohérence sans modifier la base.

### Q3. Pourquoi credentials dans l'environnement ?

Pour éviter de mettre des secrets dans Git.

### Q4. Pourquoi PostgreSQL ?

Parce que c'est la base de production demandée.

### Q5. Pourquoi H2 en développement ?

Parce qu'il est rapide et pratique pour les tests.

### Q6. Que se passe-t-il si PostgreSQL est indisponible ?

Le démarrage ou les opérations DB échoueront ; l'application doit journaliser correctement l'erreur et ne pas exposer une stack trace à l'utilisateur.

### Q7. Pourquoi tester PostgreSQL si les tests utilisent H2 ?

Parce que les moteurs peuvent avoir des différences de dialecte et de comportement.

### Q8. Comment déployer ?

Construire le WAR avec Maven puis le déployer sur WildFly.

### Q9. Pourquoi hors IDE ?

Pour prouver que le WAR fonctionne dans un environnement serveur indépendant.

### Q10. Comment sauvegarder ?

Avec les outils PostgreSQL comme `pg_dump`, puis restauration avec `psql`.