// Contenu de la page publique. Tout ce qui relève de la faculté réelle est tiré de sources
// publiques citées dans SOURCES ; rien n'est inventé, et ce qui change chaque année
// (dates, montants) est renvoyé vers le communiqué officiel plutôt que recopié.

export const SOURCES = {
  faculty: { label: 'facsciences.uy1.cm', url: 'https://facsciences.uy1.cm' },
  university: { label: 'uy1.uninet.cm', url: 'https://www.uy1.uninet.cm' },
  staffList: 'Liste des enseignants permanents, année académique 2023/2024, actualisée le 16 décembre 2024'
};

// Effectifs : « Répartition chiffrée des enseignants de la Faculté des Sciences » (même source).
export const DEPARTMENTS = [
  { code: 'BCH', name: 'Biochimie', staff: 37, professors: 5 },
  { code: 'BPA', name: 'Biologie et physiologie animales', staff: 44, professors: 12 },
  { code: 'BPV', name: 'Biologie et physiologie végétales', staff: 26, professors: 5 },
  { code: 'CI', name: 'Chimie inorganique', staff: 32, professors: 9 },
  { code: 'CO', name: 'Chimie organique', staff: 32, professors: 7 },
  { code: 'IN', name: 'Informatique', staff: 26, professors: 2, selective: true },
  { code: 'MAT', name: 'Mathématiques', staff: 27, professors: 2 },
  { code: 'MIB', name: 'Microbiologie', staff: 12, professors: 2 },
  { code: 'PHY', name: 'Physique', staff: 39, professors: 10 },
  { code: 'ST', name: 'Sciences de la Terre', staff: 43, professors: 7 }
];

export const STAFF_BY_RANK = [
  { label: 'Professeurs', count: 61 },
  { label: 'Maîtres de conférences', count: 97 },
  { label: 'Chargés de cours', count: 141 },
  { label: 'Assistants', count: 19 }
];

export const STAFF_TOTAL = STAFF_BY_RANK.reduce((sum, rank) => sum + rank.count, 0);

export const CYCLES = [
  { title: 'Licence', length: '3 ans', text: "Six semestres après le baccalauréat, dans la filière d'un des dix départements." },
  { title: 'Master', length: '2 ans', text: 'Quatre semestres après la licence, en voie recherche ou professionnelle.' },
  { title: 'Doctorat', length: '3 ans', text: "Travail de recherche mené dans un laboratoire de la faculté, sanctionné par une thèse." }
];

export const ADMISSION_STEPS = [
  { title: 'Demande en ligne', text: "Vos informations, vos études précédentes, votre moyenne et la formation visée. Vous recevez un numéro de dossier." },
  { title: 'Examen par la scolarité', text: 'Votre dossier est étudié. Vous suivez son état avec votre numéro de dossier.' },
  { title: 'Décision', text: "Admis : un matricule et une adresse institutionnelle vous sont attribués. Refusé : le motif vous est indiqué." },
  { title: 'Activation du compte', text: 'À la première connexion, vous choisissez votre mot de passe.' },
  { title: 'Inscription aux cours', text: "Depuis votre espace étudiant : cours, emploi du temps, carte et photo d'identité." }
];

export const ADMISSION_DOCUMENTS = [
  "Copie certifiée conforme du baccalauréat ou du GCE A-Level, ou de l'attestation de réussite",
  'Copie certifiée conforme du relevé de notes',
  "Copie certifiée conforme de l'acte de naissance",
  'Fiche de préinscription imprimée, en deux exemplaires'
];

export const SPACES = [
  {
    role: 'Étudiant',
    lines: ['Dossier, carte et photo d\'identité', 'Inscription aux cours, notes et moyenne', 'Emploi du temps de la semaine', 'Portfolio et maturité par cours']
  },
  {
    role: 'Enseignant',
    lines: ['Cours dont vous avez la charge', 'Saisie des notes et performance par cours', 'Emploi du temps et salles', 'Dossiers des étudiants inscrits']
  },
  {
    role: 'Scolarité',
    lines: ['Création et suivi des dossiers', 'Catalogue des cours et affectations', 'Salles et planification des séances', 'Recherche par nom ou matricule']
  }
];

export const FAQ = [
  {
    q: "Comment obtenir un compte ?",
    a: "Déposez une demande d'admission. Si la scolarité vous admet, vous recevez un matricule et une adresse en @campus-connect.com, puis vous activez votre compte en choisissant un mot de passe. Les enseignants reçoivent leur compte de la scolarité."
  },
  {
    q: "J'ai perdu mon numéro de dossier",
    a: "Il n'est affiché qu'une fois, au dépôt. Adressez-vous à la scolarité : elle peut retrouver votre demande et vous remettre un nouveau code d'activation."
  },
  {
    q: 'Comment se connecter par empreinte ou par reconnaissance faciale ?',
    a: "Une fois connecté, ouvrez « Connexion biométrique » dans votre espace. Sur un ordinateur sans capteur, choisissez « Avec mon téléphone » : un QR code s'affiche, vous le scannez et validez avec l'empreinte du téléphone. Le Bluetooth doit être activé sur les deux appareils."
  },
  {
    q: "Quelle photo d'identité est acceptée ?",
    a: 'Une photo récente, de face, sur fond clair, en JPEG ou PNG de 3 Mo au plus. Elle est recadrée au format 35 × 45 mm lors du dépôt.'
  },
  {
    q: "Je ne vois pas mon emploi du temps",
    a: "Il affiche les séances des cours auxquels vous êtes inscrit. Inscrivez-vous d'abord depuis le catalogue des cours."
  },
  {
    q: "Un cours est complet",
    a: "Les places sont attribuées dans l'ordre des inscriptions. Une place se libère dès qu'un étudiant annule la sienne."
  }
];

// Photos de la page publique. Auteurs et licences : page /credits.
const F = '/photos/fournies/';
export const PHOTOS = {
  hero: { src: '/photos/campus-batiment.jpg', alt: "Bâtiment rouge et blanc du campus de Ngoa-Ekellé, entouré d'arbres" },
  tiles: {
    future: { src: F + 'esplanade.jpg', alt: 'Bâtiment du campus, drapeau du Cameroun au premier plan' },
    students: { src: F + 'amphi.jpg', alt: 'Étudiants en composition dans un amphithéâtre' },
    teachers: { src: F + 'laboratoire.jpg', alt: 'Paillasse et appareils de mesure dans un laboratoire' },
    campus: { src: F + 'residence.jpg', alt: 'Résidence universitaire bordée de palmiers' }
  },
  formation: { src: F + 'amphi.jpg', alt: 'Étudiants en composition dans un amphithéâtre' },
  admission: { src: F + 'scolarite.jpg', alt: 'Bâtiment du service de la scolarité' },
  teachers: { src: F + 'laboratoire.jpg', alt: 'Paillasse et appareils de mesure dans un laboratoire' },
  campus: [
    { src: F + 'entree.jpg', alt: 'Entrée principale du campus', caption: 'Entrée du campus' },
    { src: F + 'esplanade.jpg', alt: 'Bâtiment du campus, drapeau du Cameroun', caption: 'Sur le campus' },
    { src: F + 'amphi.jpg', alt: 'Étudiants en composition dans un amphithéâtre', caption: 'En amphithéâtre' },
    { src: F + 'residence.jpg', alt: 'Résidence universitaire bordée de palmiers', caption: 'Résidence universitaire' },
    { src: F + 'laboratoire.jpg', alt: 'Laboratoire', caption: 'Laboratoire' },
    { src: F + 'portail.jpg', alt: "Portail de l'université", caption: "Portail de l'université" },
    { src: F + 'scolarite.jpg', alt: 'Service de la scolarité', caption: 'Scolarité' },
    { src: F + 'batiment.jpg', alt: 'Bâtiment pédagogique', caption: 'Bâtiment pédagogique' }
  ],
  login: { src: F + 'residence.jpg', alt: 'Résidence universitaire bordée de palmiers' }
};
