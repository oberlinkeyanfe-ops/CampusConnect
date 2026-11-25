-- Profils enrichis de demonstration (presentation, competences, parcours).

UPDATE students SET headline = 'Étudiante en Master 1 Génie Logiciel, orientée architecture logicielle', bio = 'Je conçois des applications web et mobiles avec une attention particulière à l''architecture et à la qualité du code. Je m''intéresse aux microservices, au DDD et à l''automatisation des tests.' WHERE matricule = '26CC00001';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 0, 'Java' FROM students WHERE matricule = '26CC00001';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 1, 'Spring Boot' FROM students WHERE matricule = '26CC00001';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 2, 'React' FROM students WHERE matricule = '26CC00001';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 3, 'PostgreSQL' FROM students WHERE matricule = '26CC00001';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 4, 'Docker' FROM students WHERE matricule = '26CC00001';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 5, 'DDD' FROM students WHERE matricule = '26CC00001';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 6, 'Tests automatisés' FROM students WHERE matricule = '26CC00001';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'INTERNSHIP', 'Stage développeuse back-end', 'Orange Digital Center, Yaoundé', DATE '2026-06-01', DATE '2026-08-31', 'Conception d''une API de suivi des réclamations clients : Spring Boot, PostgreSQL, tests d''intégration avec Testcontainers.', NULL, now() FROM students WHERE matricule = '26CC00001';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'PROJECT', 'Application de gestion de bibliothèque universitaire', 'Projet de Licence 3', DATE '2025-02-01', DATE '2025-06-15', 'Application web React + Spring Boot utilisée par la bibliothèque du département, avec recherche plein texte et gestion des prêts.', 'https://github.com/aline-mbarga/biblio-uy1', now() FROM students WHERE matricule = '26CC00001';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'COMPETITION', 'Hackathon Africa Code Week', 'Équipe de 4 étudiants', DATE '2025-10-10', DATE '2025-10-12', 'Prototype d''application de covoiturage étudiant, deuxième place du jury.', NULL, now() FROM students WHERE matricule = '26CC00001';

UPDATE students SET headline = 'Étudiant en Master 1, passionné de développement mobile', bio = 'Développeur Flutter et Kotlin, je m''intéresse aux applications hors ligne pour les zones à faible connectivité.' WHERE matricule = '26CC00002';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 0, 'Flutter' FROM students WHERE matricule = '26CC00002';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 1, 'Kotlin' FROM students WHERE matricule = '26CC00002';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 2, 'Firebase' FROM students WHERE matricule = '26CC00002';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 3, 'Git' FROM students WHERE matricule = '26CC00002';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 4, 'UML' FROM students WHERE matricule = '26CC00002';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'PROJECT', 'Application mobile de suivi des cotisations', 'Association des étudiants', DATE '2025-11-01', NULL, 'Application Flutter hors ligne avec synchronisation différée, utilisée par 120 membres.', NULL, now() FROM students WHERE matricule = '26CC00002';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'ASSOCIATION', 'Responsable technique du club informatique', 'Club Info UY1', DATE '2024-10-01', NULL, 'Organisation d''ateliers Git et de sessions de programmation compétitive.', NULL, now() FROM students WHERE matricule = '26CC00002';

UPDATE students SET headline = 'Étudiante en Master 1, qualité logicielle et DevOps', bio = 'J''aime rendre les systèmes fiables : intégration continue, supervision et tests de charge font partie de mon quotidien de projet.' WHERE matricule = '26CC00003';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 0, 'DevOps' FROM students WHERE matricule = '26CC00003';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 1, 'GitLab CI' FROM students WHERE matricule = '26CC00003';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 2, 'Kubernetes' FROM students WHERE matricule = '26CC00003';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 3, 'Prometheus' FROM students WHERE matricule = '26CC00003';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 4, 'JMeter' FROM students WHERE matricule = '26CC00003';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 5, 'Python' FROM students WHERE matricule = '26CC00003';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'INTERNSHIP', 'Stage DevOps', 'MTN Cameroon, Douala', DATE '2026-05-15', DATE '2026-08-15', 'Mise en place d''une chaîne CI/CD GitLab et de tableaux de bord Grafana pour trois services internes.', NULL, now() FROM students WHERE matricule = '26CC00003';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'CERTIFICATION', 'Certified Kubernetes Application Developer (préparation)', 'Linux Foundation', DATE '2026-09-01', NULL, 'Préparation en cours, laboratoires pratiques sur cluster k3s.', NULL, now() FROM students WHERE matricule = '26CC00003';

UPDATE students SET headline = 'Étudiant en Master 2, architecture et données', bio = 'Je termine mon Master par un mémoire sur la cohérence des données dans les architectures orientées événements.' WHERE matricule = '26CC00004';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 0, 'Java' FROM students WHERE matricule = '26CC00004';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 1, 'Kafka' FROM students WHERE matricule = '26CC00004';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 2, 'RabbitMQ' FROM students WHERE matricule = '26CC00004';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 3, 'Spring Cloud' FROM students WHERE matricule = '26CC00004';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 4, 'PostgreSQL' FROM students WHERE matricule = '26CC00004';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 5, 'Architecture' FROM students WHERE matricule = '26CC00004';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'JOB', 'Développeur à temps partiel', 'Startup FinTech, Yaoundé', DATE '2025-09-01', NULL, 'Développement de microservices de paiement mobile et intégration Kafka.', NULL, now() FROM students WHERE matricule = '26CC00004';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'PROJECT', 'Mémoire : cohérence éventuelle et sagas', 'Université de Yaoundé I', DATE '2026-03-01', NULL, 'Étude comparative de l''orchestration et de la chorégraphie de sagas sur un cas universitaire.', NULL, now() FROM students WHERE matricule = '26CC00004';

UPDATE students SET headline = 'Étudiante en Licence 3 Informatique Fondamentale', bio = 'Curieuse et rigoureuse, je découvre le Génie Logiciel à travers des projets en équipe.' WHERE matricule = '26CC00005';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 0, 'Java' FROM students WHERE matricule = '26CC00005';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 1, 'SQL' FROM students WHERE matricule = '26CC00005';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 2, 'HTML/CSS' FROM students WHERE matricule = '26CC00005';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 3, 'Travail en équipe' FROM students WHERE matricule = '26CC00005';
INSERT INTO student_experiences (id, student_id, type, title, organization, start_date, end_date, description, link, created_at) SELECT gen_random_uuid(), id, 'PROJECT', 'Site web du département', 'Projet de Licence 2', DATE '2025-03-01', DATE '2025-05-30', 'Refonte du site d''information du département avec une équipe de cinq étudiants.', NULL, now() FROM students WHERE matricule = '26CC00005';

UPDATE students SET headline = 'Étudiant en Master 1 Science des Données', bio = NULL WHERE matricule = '26CC00006';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 0, 'Python' FROM students WHERE matricule = '26CC00006';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 1, 'Pandas' FROM students WHERE matricule = '26CC00006';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 2, 'Machine Learning' FROM students WHERE matricule = '26CC00006';
INSERT INTO student_skills (student_id, position, skill) SELECT id, 3, 'SQL' FROM students WHERE matricule = '26CC00006';
