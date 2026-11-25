# Architecture du Service Étudiant

Les diagrammes sont écrits en Mermaid : GitHub, GitLab et VS Code (extension *Markdown Preview Mermaid Support*) les affichent directement.
Leurs versions PNG se trouvent dans `docs/diagrammes/`, prêtes pour la présentation.

## 1. Modèle du domaine (DDD)

Le Service Étudiant correspond au **contexte borné « Scolarité »**. Son agrégat racine est l'étudiant.
Les autres services ne le référencent que par son identifiant ou son matricule.

```mermaid
classDiagram
    direction LR
    class Student {
        <<Agrégat racine>>
        UUID id
        UUID userId
        String matricule
        String firstName
        String lastName
        String email
        Level level
        String program
        StudentStatus status
        UUID publicToken
        String headline
        String bio
        List~String~ skills
    }
    class Experience {
        <<Entité>>
        ExperienceType type
        String title
        String organization
        LocalDate startDate
        LocalDate endDate
    }
    class CmmAssessment {
        <<Entité>>
        String courseCode
        KeyProcessArea kpa
        int score
        UUID assessedBy
    }
    class CmmCourse {
        <<Référentiel>>
        String code
        String title
    }
    class MaturityLevel {
        <<Valeur>>
        INITIAL
        MANAGED
        DEFINED
        QUANTITATIVELY_MANAGED
        OPTIMIZING
    }
    Student "1" *-- "0..*" Experience : parcours
    Student "1" *-- "0..*" CmmAssessment : évaluations
    CmmAssessment "*" --> "1" CmmCourse
    CmmAssessment ..> MaturityLevel : niveau calculé
```

| Élément | Règle métier |
|---|---|
| Matricule | `AA` + `CC` + numéro à 5 chiffres, issu d'une séquence PostgreSQL : unique même avec plusieurs instances |
| Profil | Créé avec un minimum d'informations (inscription), puis enrichi par l'étudiant : présentation, compétences, parcours |
| CMM | Un niveau n'est atteint que si tous ses domaines clés, et ceux des niveaux inférieurs, atteignent le seuil (60/100) |
| QR code | Encode un jeton public aléatoire, jamais l'identifiant interne ni le matricule seul |

## 2. Architecture conceptuelle

Place du service dans l'architecture Spring Cloud de l'équipe :

```mermaid
flowchart TB
    UI["Frontend React<br/>espaces scolarité, enseignant, étudiant"]
    PHONE["Téléphone<br/>scan du QR code"]
    GIT[("Dépôt Git<br/>configuration")]

    subgraph SC["Spring Cloud (équipe)"]
        CFG["Config Server"]
        EUR["Eureka"]
        GW["API Gateway"]
    end

    subgraph ME["Service Étudiant"]
        API["API REST<br/>/api/students"]
        CORE["Domaine<br/>profils, matricules, CMM, parcours"]
        LST["Consommateur<br/>user.registered"]
    end

    AUTH["Auth Service (équipe)"]
    MQ{{"RabbitMQ<br/>campus.events"}}
    DB[("student_db<br/>PostgreSQL")]

    UI --> GW --> API
    PHONE --> UI
    API --> CORE --> DB
    AUTH -- "user.registered" --> MQ --> LST --> CORE
    CFG --> GIT
    ME -. configuration .-> CFG
    ME -. enregistrement .-> EUR
    GW -. "lb://STUDENT-SERVICE" .-> EUR
```

### Organisation interne (couches)

```mermaid
flowchart LR
    subgraph web["web"]
        C1[StudentController]
        C2[CmmController]
        C3[PortfolioController]
        EH[GlobalExceptionHandler<br/>RFC 7807]
    end
    subgraph svc["services"]
        S1[StudentService]
        S2[CmmService]
        S3[PortfolioService]
        S4[QrCodeService]
        S5[MatriculeGenerator]
        MC[MaturityCalculator]
    end
    subgraph data["données"]
        R1[(StudentRepository)]
        R2[(CmmAssessmentRepository)]
        R3[(ExperienceRepository)]
    end
    SEC[SecurityConfig<br/>JWT HS256] --> web
    MSG[UserRegisteredListener] --> S1
    C1 --> S1
    C2 --> S2 & S4
    C3 --> S3
    S1 --> S5 & R1
    S2 --> MC & R2
    S3 --> R1 & R3
```

## 3. Architecture de déploiement

### Développement : Docker Compose

```mermaid
flowchart TB
    subgraph host["Poste (Docker Desktop)"]
        FE["student-frontend<br/>Nginx :3000"]
        S1["student-service #1<br/>:8082"]
        S2["student-service #2<br/>:8083"]
        S3["student-service #3<br/>:8084"]
        DB[("student-db<br/>PostgreSQL :5433")]
        MQ["rabbitmq<br/>:5672 / :15672"]
    end
    FE -- "répartition (DNS Docker)" --> S1 & S2 & S3
    S1 & S2 & S3 --> DB
    S1 & S2 & S3 --> MQ
```

```bash
docker compose up -d --scale student-service=3
docker compose restart frontend     # le frontend découvre les nouvelles instances
```

### Production : Kubernetes (`k8s/student-service.yml`)

```mermaid
flowchart TB
    ING["Ingress HTTPS"] --> FEsvc["Service student-frontend"] --> FE["Pods frontend ×2"]
    ING -->|/api| GW["API Gateway (équipe)"] --> SVC["Service student-service"]
    SVC --> P["Pods student-service ×2 à 6"]
    HPA["HPA<br/>CPU 70 %"] -. ajuste .-> P
    VPA["VPA<br/>recommandations"] -. observe .-> P
    PDB["PodDisruptionBudget<br/>min 1"] -. protège .-> P
    P --> DB[("StatefulSet student-db + volume")]
```

| Question | Réponse dans ce déploiement |
|---|---|
| Un pod plante ? | La sonde `liveness` échoue, le kubelet redémarre le conteneur. La sonde `readiness` le retire du Service : les autres pods prennent le trafic. |
| Mettre à l'échelle ce seul service ? | Le HPA passe de 2 à 6 pods selon le CPU, ou manuellement : `kubectl -n campusconnect scale deployment student-service --replicas=5`. |
| Repérer un serveur surchargé ? | CPU proche de la limite, latence p95 en hausse, file de requêtes Tomcat, connexions Hikari saturées : `/actuator/prometheus`, puis Grafana. |
| Revenir en arrière en moins d'une minute ? | `kubectl -n campusconnect rollout undo deployment/student-service` : les anciennes versions sont conservées (`revisionHistoryLimit: 5`). |

## 4. Scénarios

### Inscription : création automatique du dossier

```mermaid
sequenceDiagram
    actor E as Étudiant
    participant A as Auth Service
    participant MQ as RabbitMQ
    participant S as Service Étudiant
    participant DB as student_db
    E->>A: inscription
    A--)MQ: user.registered {userId, email, nom, rôle}
    MQ--)S: message (file student.user-registered)
    S->>DB: dossier + matricule (idempotent)
    E->>S: GET /api/students/me (jeton)
    S-->>E: profil, matricule
```

### Recherche par matricule (scolarité, enseignant)

```mermaid
sequenceDiagram
    actor U as Scolarité ou enseignant
    participant F as Frontend
    participant S as Service Étudiant
    U->>F: saisit « 26CC00004 »
    F->>S: GET /api/students?q=26CC00004 (suggestions)
    S-->>F: Daniel Tchoupo
    U->>F: Entrée
    F->>S: GET /api/students/matricule/26CC00004
    S-->>F: dossier
    F-->>U: ouvre la fiche de l'étudiant
```

### Évaluation CMM et scan du QR code

```mermaid
sequenceDiagram
    actor P as Enseignant
    actor V as Visiteur
    participant S as Service Étudiant
    P->>S: PUT /api/students/{id}/cmm/INF4057 {scores par domaine}
    S->>S: règle étagée : niveau du cours
    S-->>P: niveau atteint, progression
    V->>S: scan du QR : GET /api/students/public/cmm/{jeton}
    V->>S: GET /api/students/public/portfolio/{jeton}
    S-->>V: profil public (sans email ni téléphone)
```

## 5. Rôles

| Action | Scolarité (ADMIN) | Enseignant (LECTURER) | Étudiant (STUDENT) | Public |
|---|:-:|:-:|:-:|:-:|
| Rechercher (nom, matricule), lister | oui | oui | non | non |
| Créer, modifier, supprimer un dossier | oui | non | non | non |
| Modifier ses coordonnées, sa présentation, son parcours | non | non | le sien | non |
| Évaluer la maturité CMM | oui | oui | non | non |
| Consulter la maturité et le profil | oui | oui | le sien | via QR code |
