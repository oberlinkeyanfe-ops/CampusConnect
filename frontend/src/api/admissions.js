import { api } from './client.js';

/** Demandes d'admission (service étudiant) et comptes du personnel (service d'authentification). */
export const admissions = {
  apply: (body) => api.post('/students/admissions', body, { auth: false }),
  track: (code, email) => api.post('/students/admissions/track', { code, email }, { auth: false }),
  list: (status, page = 0) => api.get(`/students/admissions?size=50&page=${page}${status ? `&status=${status}` : ''}`),
  pendingCount: () => api.get('/students/admissions/pending-count').then((r) => r.count),
  accept: (id) => api.post(`/students/admissions/${id}/accept`),
  reject: (id, reason) => api.post(`/students/admissions/${id}/reject`, { reason })
};

export const accounts = {
  list: () => api.get('/auth/accounts'),
  create: (body) => api.post('/auth/accounts', body),
  newCode: (id) => api.post(`/auth/accounts/${id}/activation-code`),
  setEnabled: (id, enabled) => api.put(`/auth/accounts/${id}/enabled`, { enabled })
};

export const ADMISSION_STATUS = {
  PENDING: { label: 'En cours d\'examen', tone: 'warning' },
  ACCEPTED: { label: 'Admis', tone: 'success' },
  REJECTED: { label: 'Refusée', tone: 'danger' }
};

export const ADMISSION_PROGRAMS = [
  'Biochimie', 'Biologie et physiologie animales', 'Biologie et physiologie végétales', 'Chimie inorganique',
  'Chimie organique', 'Informatique', 'Mathématiques', 'Microbiologie', 'Physique', 'Sciences de la Terre'
];

export const ADMISSION_LEVELS = [
  { value: 'L1', label: 'Licence 1 (après le baccalauréat)' },
  { value: 'L2', label: 'Licence 2' },
  { value: 'L3', label: 'Licence 3' },
  { value: 'M1', label: 'Master 1 (après la licence)' },
  { value: 'M2', label: 'Master 2' },
  { value: 'D', label: 'Doctorat' }
];

const ERRORS = {
  ADMISSION_ALREADY_PENDING: 'Une demande est déjà en cours d\'examen pour cette adresse. Suivez-la avec votre numéro de dossier.',
  ADMISSION_NOT_FOUND: 'Aucune demande ne correspond à ce numéro de dossier et à cette adresse.',
  ADMISSION_ALREADY_DECIDED: 'Cette demande a déjà été traitée.',
  ACCOUNT_SERVICE_UNAVAILABLE: 'Le compte n\'a pas pu être ouvert pour l\'instant. Réessayez dans un moment.',
  INVALID_GRADUATION_YEAR: 'L\'année d\'obtention du diplôme ne peut pas être dans le futur.',
  VALIDATION_ERROR: 'Certains champs sont invalides. Corrigez-les puis renvoyez.'
};

export function admissionError(error) {
  if (error?.status === 0) return 'Le serveur ne répond pas. Vérifiez votre connexion puis réessayez.';
  if (error?.status >= 500 && error?.code !== 'ACCOUNT_SERVICE_UNAVAILABLE') return 'Le service démarre ou est indisponible. Réessayez dans une minute.';
  return ERRORS[error?.code] ?? error?.message ?? 'La demande a échoué. Réessayez.';
}
