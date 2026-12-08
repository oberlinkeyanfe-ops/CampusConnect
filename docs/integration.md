# Intégration du Service Étudiant dans l'architecture de l'équipe

Le Service Étudiant tourne seul (profil `demo`). Pour le brancher sur l'architecture Spring Cloud commune,
il suffit de changer des variables d'environnement : aucune modification de code n'est nécessaire.

```
Frontend ──> API Gateway ──lb://STUDENT-SERVICE──> Service Étudiant ──> student_db (PostgreSQL)
   (Nginx)        │   (8080)                           ▲   │
                  ├──lb://AUTH-SERVICE ────────────────┘   └── Config Server (8888) / Eureka (8761)
                  ├──lb://COURSE-SERVICE
                  └──lb://ENROLLMENT-SERVICE
            Auth Service ──user.registered──> RabbitMQ ──> Service Étudiant
```

## 1. Ce que le Service Étudiant attend des autres services

### Auth Service : le jeton JWT

| Élément | Valeur attendue |
|---|---|
| Algorithme | HS256, secret partagé `JWT_SECRET` (le même que celui de l'Auth Service) |
| `sub` | identifiant (UUID) de l'utilisateur |
| `role` | `ADMIN`, `LECTURER` ou `STUDENT` |
| `email`, `name` | facultatifs, affichés par le frontend |
| `exp` | obligatoire |

Le frontend appelle `POST /api/auth/login` avec `{ "email", "password" }` et attend `{ "accessToken": "..." }`.

### Auth Service : l'événement `user.registered`

Quand un étudiant s'inscrit, l'Auth Service publie un message sur l'exchange **topic** `campus.events`, avec la clé de routage `user.registered` :

```json
{
  "userId": "7f3c2a10-...",
  "email": "etudiant@etu.campusconnect.cm",
  "firstName": "Aline",
  "lastName": "Mbarga",
  "role": "STUDENT",
  "occurredAt": "2026-11-25T10:00:00Z"
}
```

Le Service Étudiant crée alors le dossier et attribue un matricule. Le traitement est idempotent : un message rejoué ne crée pas de doublon.
Ce format est fixé par le contrat Pact `student-service/contracts/pacts/student-service-auth-service.json`, que l'Auth Service peut vérifier de son côté.

### API Gateway : la route

```yaml
- id: student-service
  uri: lb://STUDENT-SERVICE
  predicates:
    - Path=/api/students/**
```

Les routes `/api/students/public/**` et `/api/students/cmm/model` sont publiques ; toutes les autres exigent le jeton.
Le service revalide lui-même le jeton : un appel qui contournerait la Gateway reste refusé.

### Ports des services

| Service | Port | Service | Port |
|---|---|---|---|
| config-server | 8888 | course-service | 8085 |
| discovery-server | 8761 | enrollment-service | 8086 |
| api-gateway | 8080 | notification-service | 8089 |
| auth-service | 8081 | payment-service | 8090 |
| student-service | 8082 | frontend | 3000 |

## 2. Activer l'intégration

| Variable | Valeur en intégration |
|---|---|
| `SPRING_PROFILES_ACTIVE` (`STUDENT_PROFILE` dans docker-compose) | vide : désactive le mode démo et ses comptes de test |
| `CONFIG_ENABLED` | `true` |
| `CONFIG_SERVER_URI` | `http://config-server:8888` |
| `EUREKA_ENABLED` | `true` |
| `EUREKA_URI` | `http://discovery-server:8761/eureka` |
| `JWT_SECRET` | le secret commun |
| `RABBITMQ_HOST` | le RabbitMQ commun |
| `API_UPSTREAM` (frontend) | `http://api-gateway:8080` |

Ces valeurs sont déjà celles du `docker-compose.yml` : le Config Server et Eureka sont actifs par défaut.
Le Config Server sert les fichiers du dossier `config/` ; pour les servir depuis Git au lieu de l'image,
démarrer le Config Server avec `SPRING_PROFILES_ACTIVE=git` et `CONFIG_GIT_URI`.

En intégration, laissez `STUDENT_PROFILE` vide : le profil `demo` du Service Étudiant émet ses propres
jetons et ses comptes de test n'existent pas dans `auth_db`, ce qui rendrait tout diagnostic impossible.

## 3. Nom et port

- Nom Eureka : `STUDENT-SERVICE` (`spring.application.name = student-service`)
- Port : `8082`
- Santé : `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`
- Métriques Prometheus : `/actuator/prometheus`

## Emploi du temps, photo d'identité, connexion biométrique

### Course Service : salles et séances

| Méthode | Chemin | Rôle | Objet |
|---|---|---|---|
| GET | `/api/courses/rooms` | connecté | Liste des salles |
| POST, PUT, DELETE | `/api/courses/rooms[/{id}]` | ADMIN | Gestion des salles |
| GET | `/api/courses/timetable?semester&level&program&lecturerId&roomId&courseIds` | connecté | Séances filtrées |
| GET | `/api/courses/timetable/mine` | LECTURER | Séances de l'enseignant connecté |
| GET | `/api/courses/{courseId}/sessions` | connecté | Séances d'un cours |
| POST | `/api/courses/{courseId}/sessions` | ADMIN | Planifier une séance |
| PUT, DELETE | `/api/courses/sessions/{id}` | ADMIN | Déplacer ou supprimer |

Une séance est refusée (409 ou 422, champ `code`) si la salle est occupée (`ROOM_CONFLICT`),
si l'enseignant du cours a déjà une séance (`LECTURER_CONFLICT`), si le même niveau et la même
filière ont déjà cours (`COHORT_CONFLICT`), si la salle est trop petite (`ROOM_TOO_SMALL`) ou hors
service (`ROOM_INACTIVE`), ou si le créneau sort de 7 h – 20 h du lundi au samedi (`INVALID_PERIOD`).
Deux planifications simultanées sur le même semestre sont sérialisées par un verrou PostgreSQL.

### Student Service : photo d'identité

`PUT`, `GET`, `DELETE` sur `/api/students/me/photo` (étudiant) et `/api/students/{id}/photo`
(scolarité ; lecture ouverte aux enseignants). `GET /api/students/public/photo/{token}` sert le
profil public. Envoi en `multipart/form-data`, champ `file`.

Règles : JPEG ou PNG, 3 Mo au plus, 300 × 385 px au moins, proportions 35 × 45 mm à 6 % près.
L'image est décodée, redimensionnée en 413 × 531 px et réécrite en JPEG : les métadonnées du
fichier d'origine ne sont pas conservées. Codes d'erreur : `PHOTO_EMPTY`, `PHOTO_TOO_LARGE`,
`PHOTO_UNSUPPORTED`, `PHOTO_UNREADABLE`, `PHOTO_TOO_SMALL`, `PHOTO_BAD_RATIO`.

### Auth Service : WebAuthn

| Variable | Valeur |
|---|---|
| `WEBAUTHN_RP_ID` | Domaine du site, sans `https://` ni chemin |
| `WEBAUTHN_ORIGIN` | Origine complète du site ; plusieurs valeurs séparées par des virgules |

`GET /api/auth/passkey/credentials` liste les appareils enregistrés du compte connecté,
`DELETE /api/auth/passkey/credentials/{id}` en retire un. La connexion par téléphone (QR code)
demande le Bluetooth activé sur l'ordinateur et sur le téléphone, et un site servi en https.

### Photographies du site

`frontend/public/photos/credits.json` recense auteur, licence et source de chaque image ; la page
`/credits` l'affiche. Les fichiers de `photos/fournies/` sont à remplacer par des photos dont
l'équipe détient les droits avant toute mise en ligne publique.

## Admission, comptes et première connexion

Il n'y a plus d'inscription libre. Un candidat dépose une demande, la scolarité décide, et le
compte n'est ouvert qu'après admission.

```
Candidat ── POST /api/students/admissions ──▶ Student Service        (numéro de dossier)
Scolarité ─ POST …/admissions/{id}/accept ──▶ Student Service        (dossier, matricule, adresse)
                                               │ admission.accepted (RabbitMQ, campus.events)
                                               ▼
                                             Auth Service            (compte sans mot de passe)
Étudiant ── POST /api/auth/activate ────────▶ Auth Service           (choix du mot de passe, jeton)
```

### Student Service

| Méthode | Chemin | Accès | Objet |
|---|---|---|---|
| POST | `/api/students/admissions` | public | Dépôt ; renvoie le numéro de dossier, une seule fois |
| POST | `/api/students/admissions/track` | public | Suivi par numéro de dossier et adresse personnelle |
| GET | `/api/students/admissions?status=` | ADMIN | Liste des demandes |
| GET | `/api/students/admissions/pending-count` | ADMIN | Nombre de demandes à traiter |
| POST | `/api/students/admissions/{id}/accept` | ADMIN | Admission |
| POST | `/api/students/admissions/{id}/reject` | ADMIN | Refus, motif obligatoire |

À l'admission, l'étudiant reçoit un matricule et l'adresse `prenom@campus-connect.com`
(`prenom.nom@`, puis `prenom.nom2@` si elle est prise). Seule l'empreinte SHA-256 du numéro de
dossier est conservée ; elle est transmise au service d'authentification comme code d'activation.

### Auth Service

| Méthode | Chemin | Accès | Objet |
|---|---|---|---|
| POST | `/api/auth/login` | public | `email` accepte l'adresse ou le matricule |
| POST | `/api/auth/activate` | public | `identifier`, `code`, `password` ; cinq essais, puis blocage |
| GET, POST | `/api/auth/accounts` | ADMIN | Comptes du personnel (`LECTURER`, `ADMIN`) |
| POST | `/api/auth/accounts/{id}/activation-code` | ADMIN | Nouveau code, l'ancien mot de passe est annulé |
| PUT | `/api/auth/accounts/{id}/enabled` | ADMIN | Désactiver ou réactiver |

| Variable | Rôle |
|---|---|
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Premier compte de la scolarité, créé au démarrage s'il n'existe aucun administrateur (12 caractères au moins) |
| `AUTH_SELF_REGISTRATION` | `true` rouvre `/api/auth/register` ; `false` par défaut |

Les notifications sont internes à l'application : compteur de demandes dans le menu de la
scolarité, décision affichée sur la page de suivi du candidat. Aucun courriel n'est envoyé.
