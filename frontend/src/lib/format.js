export const LEVELS = [
  { value: 'L1', label: 'Licence 1' },
  { value: 'L2', label: 'Licence 2' },
  { value: 'L3', label: 'Licence 3' },
  { value: 'M1', label: 'Master 1' },
  { value: 'M2', label: 'Master 2' },
  { value: 'D', label: 'Doctorat' }
];

export const STATUSES = [
  { value: 'ACTIVE', label: 'Actif', tone: 'success' },
  { value: 'SUSPENDED', label: 'Suspendu', tone: 'warning' },
  { value: 'GRADUATED', label: 'Diplômé', tone: 'info' },
  { value: 'WITHDRAWN', label: 'Retiré', tone: 'neutral' }
];

export const GENDERS = [
  { value: 'F', label: 'Féminin' },
  { value: 'M', label: 'Masculin' }
];

export const PROGRAMS = [
  'Génie Logiciel',
  'Informatique Fondamentale',
  'Réseaux et Sécurité',
  'Science des Données'
];

export const ROLES = { ADMIN: 'Administrateur', LECTURER: 'Enseignant', STUDENT: 'Étudiant' };

export const MATURITY = {
  1: { label: 'Initial', tone: 'm1' },
  2: { label: 'Géré', tone: 'm2' },
  3: { label: 'Défini', tone: 'm3' },
  4: { label: 'Maîtrisé quantitativement', tone: 'm4' },
  5: { label: 'En optimisation', tone: 'm5' }
};

const find = (list, value) => list.find((item) => item.value === value);

export const levelLabel = (value) => find(LEVELS, value)?.label ?? value ?? '—';
export const status = (value) => find(STATUSES, value) ?? { label: value ?? '—', tone: 'neutral' };
export const genderLabel = (value) => find(GENDERS, value)?.label ?? '—';

export function formatDate(value) {
  if (!value) return '—';
  return new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: 'long', year: 'numeric' }).format(new Date(value));
}

export function formatDateTime(value) {
  if (!value) return '—';
  return new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
}

export const fullName = (s) => (s ? `${s.firstName} ${s.lastName}` : '');

export function initials(s) {
  if (!s) return '';
  return `${s.firstName?.[0] ?? ''}${s.lastName?.[0] ?? ''}`.toUpperCase();
}

export const EXPERIENCE_TYPES = [
  { value: 'PROJECT', label: 'Projet' },
  { value: 'INTERNSHIP', label: 'Stage' },
  { value: 'JOB', label: 'Emploi' },
  { value: 'ASSOCIATION', label: 'Vie associative' },
  { value: 'CERTIFICATION', label: 'Certification' },
  { value: 'COMPETITION', label: 'Concours ou hackathon' }
];

export const experienceLabel = (value) => find(EXPERIENCE_TYPES, value)?.label ?? value;

export function formatMonth(value) {
  if (!value) return '';
  const text = new Intl.DateTimeFormat('fr-FR', { month: 'long', year: 'numeric' }).format(new Date(value));
  return text.charAt(0).toUpperCase() + text.slice(1);
}

export function period(start, end) {
  return `${formatMonth(start)} – ${end ? formatMonth(end) : "aujourd'hui"}`;
}

export function greeting(name) {
  const hour = new Date().getHours();
  const first = (name || '').split(' ')[0];
  return `${hour >= 18 || hour < 5 ? 'Bonsoir' : 'Bonjour'}${first ? `, ${first}` : ''}`;
}

export function today() {
  const text = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }).format(new Date());
  return text.charAt(0).toUpperCase() + text.slice(1);
}

export const MATRICULE_PATTERN = /^\d{2}CC\d{5}$/i;
