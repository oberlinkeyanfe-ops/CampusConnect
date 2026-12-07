// Appels au Course Service (/api/courses) et a l'Enrollment Service (/api/enrollments).
import { api, query } from './client.js';

export const courses = {
  list: (filters = {}) => api.get(`/courses${query({ size: 50, ...filters })}`),
  get: (id) => api.get(`/courses/${id}`),
  mine: () => api.get('/courses/mine'),
  create: (body) => api.post('/courses', body),
  update: (id, body) => api.put(`/courses/${id}`, body),
  remove: (id) => api.del(`/courses/${id}`),
  assignLecturer: (id, lecturerId, lecturerName) => api.put(`/courses/${id}/lecturer`, { lecturerId, lecturerName }),
  unassignLecturer: (id) => api.del(`/courses/${id}/lecturer`),
  performance: (id) => api.get(`/courses/${id}/performance`),
  recordGrade: (courseId, studentId, body) => api.put(`/courses/${courseId}/grades/${studentId}`, body),
  myGrades: () => api.get('/courses/me/grades')
};

export const enrollments = {
  enroll: (courseId, studentId) => api.post('/enrollments', studentId ? { courseId, studentId } : { courseId }),
  cancel: (id) => api.post(`/enrollments/${id}/cancel`),
  mine: (status) => api.get(`/enrollments/me${query({ status })}`),
  forCourse: (courseId, status = 'ACTIVE') => api.get(`/enrollments${query({ courseId, status, size: 200 })}`),
  availability: (courseId) => api.get(`/enrollments/courses/${courseId}/availability`)
};

export const SEMESTERS = [
  { value: 'S1', label: 'Semestre 1' },
  { value: 'S2', label: 'Semestre 2' }
];

export const semesterLabel = (value) => SEMESTERS.find((s) => s.value === value)?.label ?? value ?? '—';

/** Note sur 20 a la francaise : 14,5 ; tiret si absente. */
export function mark(value) {
  if (value === null || value === undefined) return '—';
  return new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 2 }).format(value);
}

export const BANDS = [
  { value: 'A', label: 'Très bien', range: '16 à 20' },
  { value: 'B', label: 'Bien', range: '14 à 16' },
  { value: 'C', label: 'Assez bien', range: '12 à 14' },
  { value: 'D', label: 'Passable', range: '10 à 12' },
  { value: 'F', label: 'Ajourné', range: 'moins de 10' }
];

/** Messages lisibles pour les erreurs metier des deux services (champ code des reponses RFC 7807). */
const BUSINESS = {
  VALIDATION_ERROR: 'Certaines informations sont invalides : corrigez les champs signalés.',
  COURSE_FULL: 'Ce cours est complet : plus aucune place disponible.',
  ALREADY_ENROLLED: 'Vous êtes déjà inscrit à ce cours.',
  ALREADY_CANCELLED: 'Cette inscription est déjà annulée.',
  COURSE_CLOSED: "Ce cours n'accepte plus d'inscriptions.",
  STUDENT_NOT_ACTIVE: "Le dossier étudiant n'est pas actif : l'inscription est impossible.",
  STUDENT_PROFILE_NOT_FOUND: "Aucun dossier étudiant n'est rattaché à ce compte.",
  STUDENT_NOT_ENROLLED: "Cet étudiant n'est pas (ou plus) inscrit à ce cours.",
  NOT_COURSE_LECTURER: "Seul l'enseignant affecté à ce cours peut gérer ses notes.",
  COURSE_HAS_ENROLLMENTS: 'Des étudiants sont inscrits : archivez le cours plutôt que de le supprimer.',
  COURSE_CODE_ALREADY_USED: 'Un cours existe déjà avec ce code.',
  UPSTREAM_UNAVAILABLE: 'Un service est momentanément indisponible, réessayez dans quelques instants.'
};

export const errorMessage = (error) => BUSINESS[error?.code] ?? error?.message ?? 'Une erreur est survenue.';

// ---------------------------------------------------------------- emploi du temps

export const rooms = {
  list: () => api.get('/courses/rooms'),
  create: (body) => api.post('/courses/rooms', body),
  update: (id, body) => api.put(`/courses/rooms/${id}`, body),
  remove: (id) => api.del(`/courses/rooms/${id}`)
};

export const timetable = {
  search: (filters = {}) => api.get(`/courses/timetable${query(filters)}`),
  forCourses: (courseIds) => api.get(`/courses/timetable${query({ courseIds: courseIds.join(',') })}`),
  mine: () => api.get('/courses/timetable/mine'),
  forCourse: (courseId) => api.get(`/courses/${courseId}/sessions`),
  schedule: (courseId, body) => api.post(`/courses/${courseId}/sessions`, body),
  reschedule: (id, body) => api.put(`/courses/sessions/${id}`, body),
  cancel: (id) => api.del(`/courses/sessions/${id}`)
};

export const DAYS = [
  { value: 'MONDAY', label: 'Lundi', short: 'Lun.' },
  { value: 'TUESDAY', label: 'Mardi', short: 'Mar.' },
  { value: 'WEDNESDAY', label: 'Mercredi', short: 'Mer.' },
  { value: 'THURSDAY', label: 'Jeudi', short: 'Jeu.' },
  { value: 'FRIDAY', label: 'Vendredi', short: 'Ven.' },
  { value: 'SATURDAY', label: 'Samedi', short: 'Sam.' }
];

export const SESSION_TYPES = [
  { value: 'CM', label: 'Cours magistral' },
  { value: 'TD', label: 'Travaux dirigés' },
  { value: 'TP', label: 'Travaux pratiques' }
];

export const ROOM_TYPES = [
  { value: 'AMPHI', label: 'Amphithéâtre' },
  { value: 'CLASSROOM', label: 'Salle de cours' },
  { value: 'LAB', label: 'Laboratoire' }
];

export const roomTypeLabel = (value) => ROOM_TYPES.find((t) => t.value === value)?.label ?? value;
