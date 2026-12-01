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
