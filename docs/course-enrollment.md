# Course Service et Enrollment Service

Deux microservices du projet CampusConnect (INF4057), construits sur le même socle que le Service Étudiant :
Java 17, Spring Boot 3.3, Spring Cloud (Config Client, Eureka, LoadBalancer), PostgreSQL (une base par service), Flyway,
RabbitMQ, Spring Security (JWT HS256 de l'Auth Service), Actuator / Prometheus, traçage Zipkin.

| Service | Port | Base | Rôle |
|---|---|---|---|
| **course-service** | 8085 | `course_db` | Catalogue des cours, affectation des enseignants, notes et **performance des étudiants par cours** |
| **enrollment-service** | 8086 | `enrollment_db` | Inscription d'un étudiant à un cours, **contrôle de la capacité**, événements `enrollment.*` |

## 1. Modèle du domaine (DDD)

Deux contextes bornés distincts. Ils ne partagent aucune table : ils se connaissent par identifiant,
par appel REST (Enrollment → Student, Enrollment → Course) et par événements (Enrollment → Course, Notification).

```mermaid
classDiagram
    direction LR
    namespace OffreDeFormation {
        class Course {
            <<Agrégat racine>>
            UUID id
            String code
            String title
            int credits
            Semester semester
            Level level
            int capacity
            UUID lecturerId
            CourseStatus status
        }
        class RosterEntry {
            <<Entité - copie locale>>
            UUID studentId
            String matricule
            boolean active
        }
        class Grade {
            <<Entité>>
            UUID studentId
            decimal continuousAssessment
            decimal practicalWork
            decimal exam
        }
    }
    namespace Inscriptions {
        class Enrollment {
            <<Agrégat racine>>
            UUID id
            UUID studentId
            UUID courseId
            EnrollmentStatus status
        }
        class CourseSeats {
            <<Compteur>>
            UUID courseId
            int capacity
            int enrolled
        }
    }
    Course "1" *-- "0..*" RosterEntry : inscrits
    Course "1" *-- "0..*" Grade : notes
    Enrollment ..> CourseSeats : réserve une place
    Enrollment ..> Course : courseId
```

| Règle métier | Où | Comment |
|---|---|---|
| Un cours complet refuse toute inscription | Enrollment | `UPDATE course_seats SET enrolled = enrolled + 1 WHERE course_id = ? AND enrolled < capacity` : 0 ligne modifiée = `409 COURSE_FULL`. Atomique, sans survente même avec plusieurs instances. |
| Pas de double inscription | Enrollment | Contrainte `UNIQUE (student_id, course_id)` ; une réinscription réactive la ligne annulée |
| Seul un dossier `ACTIVE` s'inscrit | Enrollment | Vérifié auprès du Student Service (`STUDENT_NOT_ACTIVE`) |
| Un cours archivé n'accepte plus d'inscription | Enrollment | Statut lu auprès du Course Service (`COURSE_CLOSED`) |
| Seul l'enseignant affecté (ou la scolarité) note et consulte la performance | Course | `NOT_COURSE_LECTURER` |
| On ne note que les étudiants inscrits | Course | Liste des inscrits alimentée par `enrollment.created` / `enrollment.cancelled` |
| Note finale | Course | 30 % contrôle continu + 20 % TP + 50 % examen (configurable), validation à 10/20, mentions A à F (LMD) |
| Un cours avec des inscrits ne se supprime pas | Course | `COURSE_HAS_ENROLLMENTS` : on l'archive |

L'étudiant est identifié partout par **l'identifiant de son compte** (claim `sub` du jeton, `userId` du Student Service).

## 2. Architecture

```mermaid
flowchart LR
    UI["Frontend / Postman"] --> GW["API Gateway"]
    GW -->|/api/courses/**| CS["Course Service"]
    GW -->|/api/enrollments/**| ES["Enrollment Service"]
    ES -- "REST + jeton relayé<br/>GET /api/students/me" --> SS["Student Service"]
    ES -- "REST + jeton relayé<br/>GET /api/courses/{id}" --> CS
    ES --> EDB[("enrollment_db")]
    CS --> CDB[("course_db")]
    ES -- "Outbox → enrollment.created / cancelled" --> MQ{{"RabbitMQ<br/>campus.events"}}
    MQ -- "file course.enrollment-events" --> CS
    MQ -- "file du Notification Service" --> NS["Notification Service<br/>(email, SMS, WhatsApp)"]
```

### Inscription : séquence complète

```mermaid
sequenceDiagram
    actor E as Étudiant
    participant ES as Enrollment Service
    participant SS as Student Service
    participant CS as Course Service
    participant DB as enrollment_db
    participant MQ as RabbitMQ
    E->>ES: POST /api/enrollments {courseId} (jeton)
    ES->>SS: GET /api/students/me (même jeton)
    SS-->>ES: dossier ACTIVE, matricule, email
    ES->>CS: GET /api/courses/{courseId}
    CS-->>ES: capacité 120, ACTIVE
    rect rgb(235, 245, 255)
    note over ES,DB: une seule transaction
    ES->>DB: upsert capacité, UPDATE ... WHERE enrolled < capacity
    ES->>DB: INSERT inscription + INSERT outbox_events
    end
    ES-->>E: 201 Created
    ES--)MQ: relais Outbox : enrollment.created (accusé du broker)
    MQ--)CS: liste des inscrits mise à jour
```

Les appels REST sont faits **avant** la transaction : aucune connexion à la base n'est gardée pendant un appel réseau.
L'événement est écrit dans la même transaction que l'inscription (patron **Outbox**, comme l'Auth Service) :
s'il y a inscription, il y a événement, même si RabbitMQ est momentanément arrêté.

## 3. API

### Course Service (`/api/courses`)

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/courses?q=&level=&semester=&lecturerId=&status=&page=&size=` | Connecté |
| GET | `/api/courses/{id}`, `/api/courses/code/{code}` | Connecté |
| POST | `/api/courses` | Admin |
| PUT / DELETE | `/api/courses/{id}` | Admin |
| PUT / DELETE | `/api/courses/{id}/lecturer` | Admin (affecter / retirer l'enseignant) |
| GET | `/api/courses/mine` | Enseignant (ses cours) |
| PUT | `/api/courses/{courseId}/grades/{studentId}` | Enseignant du cours, admin |
| GET | `/api/courses/{courseId}/performance` | Enseignant du cours, admin |
| GET | `/api/courses/me/grades` | Étudiant (son relevé) |
| GET | `/api/courses/students/{studentId}/grades` | Admin, enseignant |

Exemple de `GET /api/courses/{id}/performance` :

```json
{
  "courseCode": "INF4057", "enrolled": 4, "graded": 3,
  "average": 12.10, "median": 11.50, "min": 7.90, "max": 16.90,
  "passRate": 66.7, "passMark": 10, "atRisk": 1,
  "distribution": { "A": 1, "B": 0, "C": 0, "D": 1, "F": 1 },
  "students": [ { "matricule": "26CC00001", "finalMark": 16.90, "band": "A", "mention": "Très bien", "rank": 1 } ]
}
```

### Enrollment Service (`/api/enrollments`)

| Méthode | Route | Accès |
|---|---|---|
| POST | `/api/enrollments` `{courseId}` (étudiant) ou `{courseId, studentId}` (scolarité) | Étudiant, admin |
| GET | `/api/enrollments/me?status=` | Étudiant |
| GET | `/api/enrollments?courseId=&studentId=&status=` | Admin, enseignant |
| GET | `/api/enrollments/{id}` | Propriétaire, admin, enseignant |
| POST | `/api/enrollments/{id}/cancel` | Propriétaire, admin |
| GET | `/api/enrollments/courses/{courseId}/availability` | Connecté |

Codes d'erreur (RFC 7807, champ `code`) : `COURSE_FULL` 409, `ALREADY_ENROLLED` 409, `ALREADY_CANCELLED` 409,
`COURSE_CLOSED` 422, `STUDENT_NOT_ACTIVE` 422, `STUDENT_PROFILE_NOT_FOUND` 422, `COURSE_NOT_FOUND` 404,
`UPSTREAM_UNAVAILABLE` 503 (service appelé arrêté ou trop lent : délais de 2 s / 5 s).

### Événements publiés (exchange topic `campus.events`)

Clés de routage `enrollment.created` et `enrollment.cancelled`, corps JSON :

```json
{
  "enrollmentId": "…", "studentId": "…", "matricule": "26CC00004",
  "studentName": "Daniel Tchoupo", "studentEmail": "daniel@etu.campusconnect.cm",
  "courseId": "…", "courseCode": "INF4057", "courseTitle": "Architecture logicielle et microservices",
  "occurredAt": "2026-12-01T10:00:00Z"
}
```

Le Notification Service lie sa propre file à `enrollment.*` et dispose de l'email pour prévenir l'étudiant.

## 4. Tests

| Type | Outil | Contenu |
|---|---|---|
| Unitaires | JUnit 5, Mockito | **Refus d'un étudiant quand le cours est complet**, double inscription, réinscription, annulation et libération de la place, calcul de la note finale, mentions, statistiques, droits enseignant / scolarité |
| API et sécurité | Spring MockMvc | Rôles, validation, format RFC 7807, jeton relayé |
| Intégration | Testcontainers (PostgreSQL, RabbitMQ) | Course : cycle complet avec événements réels. Enrollment : **50 étudiants s'inscrivent au même instant à un cours de 10 places → exactement 10 inscrits, 40 `COURSE_FULL`, 10 événements publiés** |
| Contrat | Pact | `enrollment-service/contracts/pacts/` : ce que l'Enrollment Service attend du Student Service et du Course Service. Le Course Service vérifie son contrat (`CourseServicePactVerificationTest`) ; le contrat Student Service est prêt à être vérifié par son équipe |
| Bout en bout | Postman / Newman | `tests/postman/course-enrollment.postman_collection.json` : 34 requêtes (catalogue, inscription, cours complet, notes, performance, annulation) |
| Couverture | JaCoCo | Seuil bloquant à 95 % des lignes : course-service 96 %, enrollment-service 99 % (hors tests Testcontainers) |

```bash
cd course-service && mvn verify          # Docker requis pour les tests Testcontainers (sinon ignorés)
cd enrollment-service && mvn verify      # régénère aussi les contrats Pact
newman run tests/postman/course-enrollment.postman_collection.json
```

## 5. Déploiement et exploitation

| Question du sujet | Réponse pour ces services |
|---|---|
| Mettre à l'échelle **seulement** l'Enrollment Service en pointe ? | Compose : `docker compose up -d --scale enrollment-service=3` (Nginx répartit). Kubernetes : HPA dédié 2 → 10 pods (CPU 60 %, mémoire 80 %, montée de 100 % toutes les 15 s, descente après 5 min) ou `kubectl -n campusconnect scale deployment enrollment-service --replicas=8`. Les autres services ne bougent pas. |
| Plusieurs instances ne sur-réservent-elles pas ? | Non : la place est prise par une requête SQL conditionnelle dans PostgreSQL, et le relais Outbox utilise `FOR UPDATE SKIP LOCKED` (aucun événement envoyé deux fois). |
| Un pod plante ? | La sonde `liveness` échoue, le kubelet redémarre le conteneur ; la sonde `readiness` le retire du Service entre-temps. Les inscriptions en cours sont transactionnelles : une inscription est complète ou n'existe pas. Le PodDisruptionBudget garde au moins un pod pendant les maintenances. |
| Le Student Service ou le Course Service tombe ? | Délais courts (2 s connexion, 5 s lecture) puis `503 UPSTREAM_UNAVAILABLE` : les threads ne s'accumulent pas. Avec Eureka, les appels sont répartis entre les instances saines. |
| RabbitMQ tombe ? | Les inscriptions continuent ; les événements attendent dans `outbox_events` et partent au retour du broker. |
| Serveur surchargé ? | `/actuator/prometheus` : `http_server_requests_seconds` (latence p95/p99, taux d'erreurs 5xx), `hikaricp_connections_pending`, `tomcat_threads_busy_threads`, CPU du pod proche de la limite. |
| Revenir en arrière en moins d'une minute ? | `kubectl -n campusconnect rollout undo deployment/enrollment-service` (`revisionHistoryLimit: 5`, `maxUnavailable: 0`). |

Fichiers : `docker-compose.yml` (bases `course-db` :5435 et `enrollment-db` :5436), `k8s/course-service.yml`,
`k8s/enrollment-service.yml`, `config/course-service.yml` et `config/enrollment-service.yml` (dépôt du Config Server).

### Intégration à la Gateway de l'équipe

```yaml
- id: course-service
  uri: lb://COURSE-SERVICE
  predicates: [ Path=/api/courses/** ]
- id: enrollment-service
  uri: lb://ENROLLMENT-SERVICE
  predicates: [ Path=/api/enrollments/** ]
```

Variables : `CONFIG_ENABLED=true`, `EUREKA_ENABLED=true`, `STUDENT_SERVICE_URL=http://student-service`,
`COURSE_SERVICE_URL=http://course-service` (noms Eureka), `JWT_SECRET` commun ; côté frontend,
`COURSE_API_UPSTREAM` et `ENROLLMENT_API_UPSTREAM` pointent vers la Gateway.
