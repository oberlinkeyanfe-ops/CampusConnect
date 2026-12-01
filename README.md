# CampusConnect – plateforme universitaire en microservices

Projet **INF4057** (Génie logiciel, Master 1, Université de Yaoundé I).
La plateforme est composée des briques Spring Cloud (Config Server, Eureka, API Gateway) et des microservices métier,
chacun avec sa base de données, son conteneur et ses tests.

- **Backend** : Java 17, Spring Boot 3.3, PostgreSQL, Flyway, RabbitMQ, Spring Security (JWT), client Spring Cloud (Config, Eureka).
- **Frontend** : React 18 + Vite, servi par Nginx.
- **Fonctions** : dossiers étudiants et matricules, **recherche par nom ou par matricule**, profil enrichi par l'étudiant (présentation, compétences, parcours), **modèle de maturité CMM par cours de Génie Logiciel**, **QR code** ouvrant un profil public de compétences.

Le service fonctionne seul. Il est prêt à être branché sur l'Auth Service, la Gateway, le Config Server et Eureka de l'équipe, sans modifier son code (voir [`docs/integration.md`](docs/integration.md)).

### Course Service et Enrollment Service

Le dépôt contient aussi deux microservices construits sur le même socle (détails : [`docs/course-enrollment.md`](docs/course-enrollment.md)) :

- **course-service** (port 8085, `course_db`) : catalogue des cours, affectation des enseignants, notes (contrôle continu, TP, examen) et **performance des étudiants par cours** (moyenne, médiane, taux de réussite, mentions, étudiants en difficulté).
- **enrollment-service** (port 8086, `enrollment_db`) : inscription d'un étudiant à un cours, **contrôle atomique de la capacité** (aucune survente, même avec 500 inscriptions simultanées et plusieurs instances), annulation, publication des événements `enrollment.created` / `enrollment.cancelled` sur RabbitMQ (patron Outbox) pour le Course Service et le Notification Service.

| Accès | URL |
|---|---|
| Swagger du Course Service | http://localhost:8085/swagger-ui.html |
| Swagger de l'Enrollment Service | `docker compose port enrollment-service 8086`, puis `/swagger-ui.html` |
| Via le frontend | http://localhost:3000/api/courses, http://localhost:3000/api/enrollments |

---

## Démarrage

Prérequis : Docker Desktop.

```bash
docker compose up -d --build
```

| Accès | URL |
|---|---|
| Application | http://localhost:3000 |
| API Gateway (point d'entrée unique) | http://localhost:8080 |
| Registre Eureka | http://localhost:8761 |
| Config Server | http://localhost:8888/student-service/default |
| Swagger du Service Étudiant | http://localhost:8082/swagger-ui.html |
| Swagger du Service Cours | http://localhost:8085/swagger-ui.html |
| Console RabbitMQ | http://localhost:15672 (campus / campus) |

Le frontend n'appelle plus aucun service directement : tout `/api/**` passe par l'API Gateway,
qui résout les instances via Eureka (`lb://STUDENT-SERVICE`) et ouvre un disjoncteur si un service ne répond pas.

### Ports des services

| Service | Port | Service | Port |
|---|---|---|---|
| config-server | 8888 | course-service | 8085 |
| discovery-server (Eureka) | 8761 | enrollment-service | 8086 |
| api-gateway | 8080 | notification-service | 8089 |
| auth-service | 8081 | payment-service | 8090 |
| student-service | 8082 | frontend | 3000 |

Tant que l'Auth Service n'est pas intégré, l'écran de connexion propose un **accès de démonstration** :
un administrateur (scolarité), un enseignant et huit étudiants. Ce mode correspond au profil Spring `demo`, actif par défaut dans `docker-compose.yml`.
Il émet des jetons **au même format** que l'Auth Service et charge un jeu de 12 étudiants déjà évalués.

---

## Un espace par rôle

Chaque utilisateur arrive, après connexion, sur un espace qui lui est propre.

| Espace | Contenu |
|---|---|
| **Scolarité** (`/scolarite`, administrateur) | Recherche par nom ou matricule, inscription d'un étudiant (matricule automatique), effectifs, promotions par niveau et filière, dossiers suspendus à suivre, modification, changement de statut, suppression |
| **Enseignant** (`/enseignant`) | Recherche par nom ou matricule, promotions, profil des étudiants, évaluation CMM de ses cours |
| **Étudiant** (`/mon-espace`) | Carte d'étudiant avec QR code, présentation et compétences, parcours (projets, stages, engagements, certifications), progression CMM, coordonnées |
| **Public** (scan du QR code) | Profil de compétences en lecture seule : présentation, parcours, maturité par cours, sans email ni téléphone |

Le dossier officiel (identité, filière, niveau, statut) reste sous le contrôle de la scolarité. L'étudiant gère la partie descriptive de son profil, et l'enseignant l'évaluation CMM.

### Recherche par matricule

Le champ de recherche des espaces scolarité et enseignant (et de la barre du haut) accepte un nom, un prénom ou un matricule.
Les suggestions s'affichent pendant la saisie ; un matricule complet (`26CC00004`) suivi d'Entrée ouvre directement le dossier.
Côté API : `GET /api/students?q=26CC00004` et `GET /api/students/matricule/26CC00004`.

### Modèle CMM par cours

Chaque cours de Génie Logiciel (INF4057, exigences, modélisation, tests, gestion de projet, DevOps) est évalué selon les cinq niveaux du CMM :
**1 Initial, 2 Géré, 3 Défini, 4 Maîtrisé quantitativement, 5 En optimisation**.

- L'enseignant note sur 100 les **domaines clés (KPA)** de chaque niveau.
- **Règle étagée** : un niveau n'est atteint que si tous ses domaines, et ceux des niveaux inférieurs, atteignent le seuil (60 par défaut, variable `CMM_THRESHOLD`).
- Le niveau global d'un étudiant est celui de son cours le moins mature, comme pour une organisation évaluée selon le CMM.

### QR code

Chaque étudiant reçoit un jeton public aléatoire. Le QR code encode `PUBLIC_BASE_URL/cmm/<jeton>`. Pour le scanner depuis un téléphone sur le même réseau Wi-Fi, mettez l'adresse IP du PC dans `PUBLIC_BASE_URL` :

```bash
PUBLIC_BASE_URL=http://192.168.1.20:3000 docker compose up -d
```

---

## API

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/students?q=&level=&program=&status=&page=&size=` | Admin, enseignant |
| GET | `/api/students/stats` | Admin, enseignant |
| POST | `/api/students` | Admin |
| GET | `/api/students/{id}` | Admin, enseignant, l'étudiant lui-même |
| PUT / DELETE | `/api/students/{id}` | Admin |
| GET | `/api/students/matricule/{matricule}`, `/api/students/by-user/{userId}` | Admin, enseignant |
| GET / PATCH | `/api/students/me` | Étudiant |
| GET / PUT | `/api/students/me/portfolio` | Étudiant (présentation, compétences) |
| POST / PUT / DELETE | `/api/students/me/experiences[/{id}]` | Étudiant (parcours) |
| GET | `/api/students/{id}/portfolio` | Admin, enseignant, l'étudiant lui-même |
| GET | `/api/students/public/portfolio/{token}` | Public |
| GET | `/api/students/me/cmm`, `/api/students/{id}/cmm` | Étudiant (le sien), admin, enseignant |
| PUT | `/api/students/{id}/cmm/{courseCode}` | Admin, enseignant |
| GET | `/api/students/cmm/model` | Public |
| GET | `/api/students/{id}/qrcode`, `/api/students/{id}/qrcode/payload` | Propriétaire, admin, enseignant |
| GET | `/api/students/public/cmm/{token}` | Public |

Les erreurs suivent le format **RFC 7807** (`application/problem+json`), avec le détail par champ pour les erreurs de validation.
Le contrat complet est disponible dans Swagger.

---

## Tests

| Type | Outil | Résultat |
|---|---|---|
| Unitaires | JUnit 5, Mockito | Règles métier, calcul de maturité, matricules, QR code |
| Intégration | Testcontainers (PostgreSQL, RabbitMQ) | API réelle sur vraie base, création du profil à la réception de `user.registered`, mode démo avec vrais jetons signés |
| Contrat | Pact | Format de l'événement `user.registered` attendu de l'Auth Service : `student-service/contracts/pacts/` |
| Bout en bout | Postman / Newman | 34 requêtes, 53 assertions, 0 échec |
| Charge | JMeter | 500 utilisateurs simultanés (450 étudiants + 50 membres du personnel) : 6 150 requêtes, **0 % d'erreur** |
| Charge | hey | 3 × 10 000 requêtes avec 500 connexions simultanées (liste, recherche par matricule, référentiel) : **100 % de réponses 200**, 350 à 635 req/s |
| Couverture | JaCoCo | **97 %** des lignes, seuil bloquant à 95 % |

```bash
cd student-service && mvn verify                          # 40 tests + couverture (Docker requis)
newman run tests/postman/student-service.postman_collection.json
tests/load/run-load-test.ps1                              # JMeter, 500 utilisateurs
tests/load/run-hey.ps1                                    # hey, 10 000 requêtes / 500 simultanées
```

Les rapports se trouvent dans `tests/load/reports/` (JMeter et hey) et dans `student-service/target/site/jacoco/` (couverture).

Mesures réalisées sur une machine de 2 vCPU qui faisait tourner en même temps le service, PostgreSQL et l'outil de charge.

---

## Mise à l'échelle

```bash
docker compose up -d --scale student-service=3     # trois instances (ports 8082 à 8084)
docker compose restart frontend                    # Nginx répartit les requêtes entre elles
```

En production, `k8s/student-service.yml` déploie le service avec sondes de vie et de disponibilité,
**HPA** (2 à 6 pods à 70 % de CPU, montée et descente), **VPA** en mode recommandation et PodDisruptionBudget.

## Architecture

`docs/architecture.md` : modèle du domaine (DDD), architecture conceptuelle et couches internes, déploiement Docker Compose et Kubernetes, scénarios (inscription, recherche par matricule, évaluation CMM et QR code), matrice des rôles.
Les mêmes diagrammes au format PNG sont dans `docs/diagrammes/` pour la présentation.

---

## Structure

```
student-service/        microservice Spring Boot
  src/main/java/...     domain, repository, service, web, cmm, portfolio, qrcode, messaging, security, demo
  src/main/resources/   application.yml, profil demo, migrations Flyway (db/migration, db/demo)
  contracts/pacts/      contrat Pact avec l'Auth Service
course-service/         microservice Cours : catalogue, enseignants, notes, performance par cours
enrollment-service/     microservice Inscriptions : capacité, annulation, Outbox RabbitMQ
  contracts/pacts/      contrats Pact avec le Student Service et le Course Service
auth-service/           microservice d'authentification (JWT HS256, WebAuthn)
config-server/          Spring Cloud Config Server (sert les fichiers de config/)
discovery-server/       registre Eureka
api-gateway/            Spring Cloud Gateway : routes, CORS, disjoncteurs Resilience4j
frontend/               interface React (Vite) + Nginx
config/                 configuration centralisée servie par le Config Server
docs/architecture.md    diagrammes (Mermaid) ; docs/diagrammes/ en PNG
docs/integration.md     contrat d'intégration avec les autres services
k8s/                    déploiement Kubernetes (HPA, VPA, sondes) ; platform.yml pour Config/Eureka/Gateway
tests/                  Postman (bout en bout), JMeter et hey (charge)
docs/deploiement.md     mise en ligne : GitHub, Render et Neon
docker-compose.yml      bases PostgreSQL, RabbitMQ, briques Spring Cloud, microservices, frontend
```

## Développement sans Docker

```bash
docker compose up -d student-db rabbitmq config-server discovery-server
cd student-service && mvn spring-boot:run -Dspring-boot.run.profiles=demo
cd frontend && npm install && npm run dev        # http://localhost:3000
```
