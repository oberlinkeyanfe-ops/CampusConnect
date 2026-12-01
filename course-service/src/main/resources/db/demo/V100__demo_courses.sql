-- Catalogue de demonstration : les cours de Genie Logiciel (memes codes que le referentiel CMM du Service Etudiant).
-- Enseignant de demonstration : 00000000-0000-4000-8000-000000000002 (Pr. Nkoulou).
INSERT INTO courses (id, code, title, description, credits, semester, level, program, capacity, lecturer_id, lecturer_name, status, created_at, updated_at) VALUES
 ('c0000000-0000-4000-8000-000000000001', 'INF4057', 'Architecture logicielle et microservices',
  'Conception, conteneurisation, orchestration, supervision et CI/CD', 6, 'S1', 'M1', 'Informatique', 120,
  '00000000-0000-4000-8000-000000000002', 'Pr. Nkoulou', 'ACTIVE', now(), now()),
 ('c0000000-0000-4000-8000-000000000002', 'GL-REQ', 'Ingénierie des exigences',
  'Recueil, spécification et validation des besoins', 4, 'S1', 'L3', 'Informatique', 80,
  '00000000-0000-4000-8000-000000000002', 'Pr. Nkoulou', 'ACTIVE', now(), now()),
 ('c0000000-0000-4000-8000-000000000003', 'GL-MOD', 'Modélisation et conception orientée objet',
  'UML, patrons de conception, DDD', 5, 'S1', 'L3', 'Informatique', 80,
  NULL, NULL, 'ACTIVE', now(), now()),
 ('c0000000-0000-4000-8000-000000000004', 'GL-TEST', 'Tests et qualité logicielle',
  'Tests unitaires, intégration, contrat, bout en bout, charge', 5, 'S2', 'M1', 'Informatique', 60,
  '00000000-0000-4000-8000-000000000002', 'Pr. Nkoulou', 'ACTIVE', now(), now()),
 ('c0000000-0000-4000-8000-000000000005', 'GL-PROJ', 'Gestion de projet logiciel',
  'Planification, méthodes agiles, suivi et estimation', 4, 'S2', 'M1', 'Informatique', 60,
  NULL, NULL, 'ACTIVE', now(), now()),
 ('c0000000-0000-4000-8000-000000000006', 'GL-DEVOPS', 'DevOps et intégration continue',
  'Pipelines CI/CD, déploiement, observabilité', 4, 'S2', 'M2', 'Informatique', 3,
  '00000000-0000-4000-8000-000000000002', 'Pr. Nkoulou', 'ACTIVE', now(), now());
