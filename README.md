# Portail Connecté

Application web de pilotage d'un portail motorisé : ouvrir, fermer et suivre l'activité du portail à distance, avec gestion des accès par comptes et rôles.

Ce projet est né d'un besoin concret — motoriser le portail de ma maison et pouvoir le commander depuis mon téléphone — et sert de projet fil rouge dans le cadre de ma reconversion vers le développement (formation Java Full-Stack, en autonomie).

> **Note** — Le pilotage matériel réel (microcontrôleur ESP32 + relais sur la motorisation) est prévu comme dernière étape. Pour tout le développement, le portail est représenté par un **simulateur logiciel** interchangeable avec le futur matériel, sans modifier le reste de l'application.

---

## Aperçu



![Interface du portail ferme](docs/Capture_ferme.PNG)
![Interface du portail ouvert](docs/Capture_ouvert.PNG)

---

## Fonctionnalités

- **Pilotage du portail** : ouverture et fermeture, avec affichage de l'état en temps réel (fermé, en mouvement, ouvert) et un dessin animé minimaliste du portail vu de face, en traits blancs : les deux battants s'ouvrent vers l'extérieur, en perspective, en suivant l'état.
- **Historique des actions** : chaque ouverture/fermeture est enregistrée avec son auteur et son instant exact. L'administrateur voit les 50 dernières, en heure française.
- **Authentification** : connexion par email et mot de passe, avec jeton sécurisé (JWT).
- **Gestion des rôles** :
  - **Administrateur** : pilote le portail, consulte l'historique et gère les comptes.
  - **Utilisateur** : pilote le portail uniquement (pas d'accès à l'historique).
- **Gestion des comptes** (réservée aux administrateurs, depuis le menu de la page) :
  - création d'un compte utilisateur avec un mot de passe provisoire généré, que la personne doit remplacer à sa première connexion ;
  - date de fin de validité facultative, pour un compte d'invité ;
  - activation/désactivation, réinitialisation du mot de passe et suppression.
- **Changement de mot de passe** par chaque utilisateur, depuis le menu.
- **Interface web responsive**, pensée pour un usage mobile.

---

## Stack technique

| Domaine | Technologies |
|---|---|
| Langage | Java |
| Framework | Spring Boot (Spring Web, Spring Data JPA, Spring Security) |
| Base de données | PostgreSQL |
| Persistance | JPA / Hibernate |
| Sécurité | Authentification stateless par JWT, hachage des mots de passe (BCrypt) |
| Front-end | HTML, CSS, JavaScript |
| Build | Maven |

---

## Architecture

L'application est structurée en couches, chacune ayant une responsabilité unique :

```
Front (HTML/CSS/JS)
      │  requêtes HTTP + jeton JWT
      ▼
Contrôleurs  ──►  Services  ──►  Repositories  ──►  Base de données
                     │
                     ▼
              PorteCommande (interface)
                     │
          ┌──────────┴───────────┐
     PorteSimulee            PorteReelle
     (développement)      (matériel, à venir)
```

Le point central de la conception est l'interface **`PorteCommande`** : le reste de l'application ne dialogue jamais directement avec le matériel, mais avec ce contrat. Le simulateur (`PorteSimulee`) et la future implémentation matérielle (`PorteReelle`) sont interchangeables en changeant une seule ligne de configuration.

---

## Sécurité

- **Mots de passe** : jamais stockés en clair, uniquement sous forme d'empreinte BCrypt.
- **Authentification** : à la connexion, le serveur délivre un **jeton JWT signé** que le client présente à chaque requête. Le serveur ne conserve aucune session (approche *stateless*).
- **Autorisation par rôle** : les routes sensibles (historique, gestion des comptes) sont réservées aux administrateurs.
- **Jetons** : valables 7 jours. Un changement ou une réinitialisation de mot de passe invalide immédiatement tous les jetons déjà émis pour le compte, et une désactivation ou une expiration de compte est prise en compte à la requête suivante.
- **Mots de passe provisoires** : générés aléatoirement par le serveur, affichés une seule fois. Tant qu'il n'est pas remplacé, le compte ne peut rien faire d'autre que changer son mot de passe (contrôlé côté serveur).
- **Limitation des tentatives de connexion** : après 5 échecs, le couple adresse IP + email est bloqué 15 minutes (réponse `429`). Tous les refus renvoient le même message, que le compte existe, soit désactivé ou expiré, et la durée de réponse ne trahit pas l'existence d'un compte.
- **Garde-fous d'administration** : un administrateur ne peut pas désactiver, supprimer ou réinitialiser son propre compte ; les comptes créés depuis l'interface sont toujours de simples utilisateurs ; l'API ne renvoie jamais les empreintes de mots de passe.
- **Page** : politique de sécurité de contenu stricte (aucun script ni style dans la page elle-même), pas de HTML construit à partir de données reçues.
- **Secrets** : aucune donnée sensible (identifiants de base, clé de signature JWT, identifiants du premier administrateur) n'est versionnée. Elles sont fournies via des variables d'environnement.

---

## Installation et lancement

### Prérequis

- Java (JDK récent)
- Maven
- Docker (pour la base PostgreSQL de développement)

### 1. Préparer la base de données

Le projet fournit une base PostgreSQL de développement, lancée avec Docker. Copier d'abord `.env.example` en `.env` (fichier ignoré par git) et y choisir les identifiants : ce sont les mêmes que `DB_USER` et `DB_PASSWORD` de l'étape suivante.

```bash
cp .env.example .env
docker compose up -d
```

La base écoute sur `localhost:5434`, uniquement depuis la machine locale. Les tables sont créées automatiquement au démarrage par Hibernate.

### 2. Configurer les variables d'environnement

L'application lit ses secrets depuis l'environnement. À définir avant le lancement :

| Variable | Description |
|---|---|
| `DB_URL` | Adresse JDBC de la base (facultative : par défaut la base locale `jdbc:postgresql://localhost:5434/portail`) |
| `DB_USER` | Nom d'utilisateur de la base |
| `DB_PASSWORD` | Mot de passe de la base |
| `SHOW_SQL` | `true` pour afficher les requêtes SQL dans la console (facultative, `false` par défaut) |
| `JWT_SECRET` | Clé secrète de signature des jetons (chaîne longue et aléatoire, min. 32 caractères) |
| `ADMIN_EMAIL` | Email du compte administrateur créé au premier démarrage |
| `ADMIN_PASSWORD` | Mot de passe de ce compte (12 caractères minimum, 72 octets maximum) |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `native` quand l'application est derrière le serveur intermédiaire d'un hébergeur : sans elle, la limitation des tentatives voit l'adresse de cet intermédiaire au lieu de celle du visiteur (facultative) |

Le fichier `application.properties` référence ces variables et ne contient aucune valeur en clair.

### 3. Lancer l'application

```bash
mvn spring-boot:run
```

L'application démarre sur `http://localhost:8080`.

### 4. Première connexion

Au premier démarrage (base vide), un compte administrateur est créé à partir de `ADMIN_EMAIL` et `ADMIN_PASSWORD`. La connexion se fait avec ces identifiants.

> Si l'une de ces variables est absente, ou si le mot de passe est trop faible, aucun compte n'est créé et un message l'indique dans les logs : il n'existe volontairement aucun identifiant par défaut. Les variables ne sont lues qu'à ce premier démarrage, ensuite le compte vit dans la base.

---

## Principales routes de l'API

| Méthode | Route | Accès | Description |
|---|---|---|---|
| `POST` | `/auth/login` | Public | Connexion, renvoie un jeton JWT |
| `GET` | `/compte/moi` | Authentifié | Pseudo, rôle et obligation de changer de mot de passe |
| `PUT` | `/compte/mot-de-passe` | Authentifié | Change le mot de passe de l'utilisateur connecté, renvoie un nouveau jeton |
| `GET` | `/portail/etat` | Utilisateur ou admin | État courant du portail |
| `POST` | `/portail/ouvrir` | Utilisateur ou admin | Ouvre le portail |
| `POST` | `/portail/fermer` | Utilisateur ou admin | Ferme le portail |
| `GET` | `/portail/historique` | Admin | 50 dernières actions, avec leur auteur |
| `POST` | `/admin/utilisateurs` | Admin | Crée un compte utilisateur, renvoie son mot de passe provisoire |
| `GET` | `/admin/utilisateurs` | Admin | Liste les comptes |
| `PUT` | `/admin/utilisateurs/{id}/activation` | Admin | Active/désactive un compte |
| `POST` | `/admin/utilisateurs/{id}/mot-de-passe` | Admin | Réinitialise le mot de passe (nouveau mot de passe provisoire) |
| `DELETE` | `/admin/utilisateurs/{id}` | Admin | Supprime un compte |

---

## Pistes d'évolution

- **Mode piéton** : ouverture partielle (un seul vantail).
- **Pilotage matériel** : implémentation `PorteReelle` avec un ESP32 commandant la motorisation via un contact sec.
- **Application installable (PWA)** sur mobile.

---

## Contexte

Projet développé en autonomie dans le cadre d'une reconversion professionnelle vers le développement d'applications. Il met en pratique la conception d'une API REST, la persistance de données, la sécurisation par authentification et rôles, et l'intégration d'une interface web — sur un cas d'usage réel et personnel.
