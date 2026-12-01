# Mise en ligne : GitHub, Neon et Render

Trois étapes : publier le code sur GitHub, créer les bases sur Neon, déployer les services sur Render.

---

## 1. Publier sur GitHub

```bash
git add .
git commit -m "Ajout du Config Server, d'Eureka et de l'API Gateway ; corrections d'intégration"
git pull --rebase origin main
git push origin main
```

Chaque service vit dans son dossier à la racine : c'est ce découpage que Render utilise ensuite
(un *Root Directory* par service), et c'est ce qui évite les conflits entre membres de l'équipe.

---

## 2. Créer les bases sur Neon

Render n'autorise **qu'une seule base PostgreSQL gratuite par compte**, et elle expire au bout de 30 jours.
Comme l'architecture impose une base par service, on utilise Neon, qui autorise plusieurs projets gratuits.

Sur [neon.tech](https://neon.tech), crée un projet par service, dans la région la plus proche (Europe) :

| Projet Neon | Base | Service |
|---|---|---|
| campusconnect-auth | `auth_db` | auth-service |
| campusconnect-student | `student_db` | student-service |
| campusconnect-course | `course_db` | course-service |
| campusconnect-enrollment | `enrollment_db` | enrollment-service |

Chaque projet fournit une chaîne de connexion de la forme :

```
postgresql://UTILISATEUR:MOTDEPASSE@ep-xxxx.eu-central-1.aws.neon.tech/auth_db?sslmode=require
```

Il faut en extraire quatre valeurs pour Render : l'hôte (`ep-xxxx…neon.tech`), le port (`5432`),
l'utilisateur et le mot de passe. **Important** : Neon impose TLS. Ajoute donc sur chaque service la variable :

```
DB_OPTIONS = ?sslmode=require
```

Sans elle, la connexion est refusée. Les fichiers `application.yml` prévoient ce paramètre
(`${DB_OPTIONS:}`), vide par défaut pour que Docker Compose continue de fonctionner en local.

Flyway crée les tables au premier démarrage de chaque service : il n'y a rien à importer à la main.

---

## 3. Le bus d'événements

Render ne propose pas de RabbitMQ managé. Deux options :

- **CloudAMQP**, plan gratuit *Little Lemur* : une instance partagée par tous les services.
  Renseigne alors `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD`.
- **Sans bus** : `MESSAGING_ENABLED=false` et `OUTBOX_ENABLED=false`. Les services démarrent,
  mais la création automatique du dossier étudiant à l'inscription ne fonctionne plus.

La première option est préférable : la chaîne événementielle fait partie de ce qui est évalué.

---

## 4. Eureka et le Config Server sur Render

**Ils ne sont pas déployés sur Render, et c'est volontaire.** Un service web gratuit peut émettre
des requêtes sur le réseau privé de Render mais ne peut pas en recevoir : les instances ne peuvent donc
pas s'appeler par leur nom interne, et un `lb://STUDENT-SERVICE` resté en place échouerait.

Sur Render, chaque service garde donc `EUREKA_ENABLED=false` et `CONFIG_ENABLED=false`, et l'API Gateway
reçoit les URL publiques de ses services dans `AUTH_URI`, `STUDENT_URI`, `COURSE_URI` et `ENROLLMENT_URI` —
c'est prévu dans `api-gateway/src/main/resources/application.yml`.

La découverte dynamique et la configuration centralisée se démontrent **en local avec Docker Compose**
(`http://localhost:8761` et `http://localhost:8888`) et **sur Kubernetes** (`k8s/platform.yml`),
où le réseau interne existe réellement. C'est aussi là que se fait la démonstration de montée en charge.

---

## 5. Créer les services sur Render

### 5.1 Variables partagées

*Dashboard → Env Groups → New Environment Group*, nommé `campusconnect-commun`, puis lie-le aux cinq services :

```
JWT_SECRET         = <une chaîne longue et aléatoire, identique partout>
RABBITMQ_HOST      = <hôte CloudAMQP>
RABBITMQ_PORT      = 5672
RABBITMQ_USER      = <utilisateur CloudAMQP>
RABBITMQ_PASSWORD  = <mot de passe CloudAMQP>
CONFIG_ENABLED     = false
EUREKA_ENABLED     = false
```

Le `JWT_SECRET` doit être rigoureusement identique entre l'Auth Service et tous les services qui
valident les jetons : à la moindre différence, chaque appel authentifié renvoie 401.

### 5.2 Les quatre microservices

Pour chacun : *New → Web Service*, dépôt CampusConnect, runtime **Docker**, même région que les autres,
puis dans *Settings* :

| Réglage | Valeur |
|---|---|
| Root Directory | `auth-service` (puis `student-service`, `course-service`, `enrollment-service`) |
| Dockerfile Path | `<dossier>/Dockerfile` |
| Build Filters → Included Paths | `<dossier>/**` |

Variables propres à chaque service :

```
SERVER_PORT = 10000
DB_HOST     = <hôte Neon du projet correspondant>
DB_PORT     = 5432
DB_NAME     = auth_db | student_db | course_db | enrollment_db
DB_USER     = <utilisateur Neon>
DB_PASSWORD = <mot de passe Neon>
DB_OPTIONS  = ?sslmode=require
```

Pour le **student-service** uniquement, désactive le mode démonstration maintenant que l'Auth Service
est en ligne, sinon deux chemins de connexion coexistent :

```
SPRING_PROFILES_ACTIVE = (laisser vide)
PUBLIC_BASE_URL        = https://<nom-du-frontend>.onrender.com
```

Pour l'**enrollment-service** uniquement, les URL publiques de ses dépendances :

```
STUDENT_SERVICE_URL = https://campusconnect-student.onrender.com
COURSE_SERVICE_URL  = https://campusconnect-course.onrender.com
```

### 5.3 L'API Gateway

*New → Web Service*, Root Directory `api-gateway`, runtime Docker, puis :

```
SERVER_PORT    = 10000
AUTH_URI       = https://campusconnect-auth.onrender.com
STUDENT_URI    = https://campusconnect-student.onrender.com
COURSE_URI     = https://campusconnect-course.onrender.com
ENROLLMENT_URI = https://campusconnect-enrollment.onrender.com
CORS_ORIGINS   = https://<nom-du-frontend>.onrender.com
```

### 5.4 Le frontend

*New → Static Site*, Root Directory `frontend`, Build Command `npm ci && npm run build`,
Publish Directory `dist`. Puis onglet *Redirects/Rewrites*, dans cet ordre :

| Source | Destination | Action |
|---|---|---|
| `/api/*` | `https://<gateway>.onrender.com/api/*` | Rewrite |
| `/*` | `/index.html` | Rewrite |

Un site statique ne s'endort jamais et ne consomme pas d'heures d'instance.

---

## 6. Ordre de déploiement

Les URL ne sont connues qu'après création, donc on procède en deux passes :

1. Créer les quatre microservices (ils démarreront, les appels entre eux échoueront encore).
2. Créer l'API Gateway avec les URL obtenues.
3. Créer le site statique, puis revenir renseigner `CORS_ORIGINS` et `PUBLIC_BASE_URL`.
4. Redéployer l'enrollment-service une fois `STUDENT_SERVICE_URL` et `COURSE_SERVICE_URL` renseignées.

### Vérifications

```
https://<auth>.onrender.com/actuator/health          → {"status":"UP"}
https://<gateway>.onrender.com/actuator/health       → {"status":"UP"}
https://<gateway>.onrender.com/api/students/cmm/model → 200 (route publique)
https://<frontend>.onrender.com                      → écran de connexion
```

---

## 7. Limites du plan gratuit

Un service gratuit s'endort après 15 minutes sans trafic et met 30 à 60 secondes à se réveiller.
Comme un appel traverse le site statique, la Gateway puis un service, le premier clic d'une démonstration
peut dépasser une minute : ouvrez l'application et parcourez chaque module cinq minutes avant de présenter.

Render accorde 750 heures d'instance par mois et par compte : cinq services qui tournent en continu
les dépassent, mais la mise en veille automatique ramène la consommation bien en dessous.

**La démonstration de charge (500 inscriptions simultanées) se fait en local** avec Docker Compose
et JMeter : le plan gratuit ne tiendra pas, alors que les mesures locales sont bonnes.
