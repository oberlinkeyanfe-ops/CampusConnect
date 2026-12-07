import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  DAYS, SEMESTERS, SESSION_TYPES, courses, enrollments, errorMessage, rooms as roomsApi, timetable
} from '../../api/courses.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import WeekGrid from '../../components/WeekGrid.jsx';
import { Alert, Button, EmptyState, Field, Modal, PageHeader, Spinner } from '../../components/ui.jsx';
import { LEVELS } from '../../lib/format.js';

const CONFLICTS = {
  ROOM_CONFLICT: 'Cette salle est déjà occupée sur ce créneau.',
  LECTURER_CONFLICT: "L'enseignant de ce cours a déjà une séance sur ce créneau.",
  COHORT_CONFLICT: 'Les étudiants de ce niveau et de cette filière ont déjà cours sur ce créneau.',
  ROOM_TOO_SMALL: 'La salle est trop petite pour la capacité du cours.',
  ROOM_INACTIVE: "Cette salle n'est plus en service.",
  INVALID_PERIOD: 'Créneau invalide : du lundi au samedi, entre 7 h et 20 h, 30 minutes au moins.',
  COURSE_ARCHIVED: 'Ce cours est archivé.'
};
const conflictMessage = (error) => CONFLICTS[error?.code] ?? errorMessage(error);

/** Emploi du temps : celui de l'étudiant, de l'enseignant, ou la planification par la scolarité. */
export default function TimetablePage() {
  const { session } = useAuth();
  if (session.role === 'ADMIN') return <Planning />;
  return <Personal role={session.role} />;
}

function Personal({ role }) {
  const [sessions, setSessions] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    const load = role === 'LECTURER'
      ? timetable.mine()
      : enrollments.mine('ACTIVE').then((list) => (list.length ? timetable.forCourses(list.map((e) => e.courseId)) : []));
    load.then(setSessions).catch((e) => setError(errorMessage(e)));
  }, [role]);

  return (
    <div className="page">
      <PageHeader
        title="Mon emploi du temps"
        description={role === 'LECTURER'
          ? 'Les séances des cours dont vous avez la charge, avec leur salle.'
          : 'Les séances des cours auxquels vous êtes inscrit, avec leur salle et leur enseignant.'}
      />
      {error && <Alert>{error}</Alert>}
      {!sessions && !error && <Spinner />}
      {sessions?.length === 0 && (
        <EmptyState icon="calendar" title="Aucune séance cette semaine">
          {role === 'LECTURER'
            ? "La scolarité n'a pas encore planifié vos cours."
            : <>Inscrivez-vous à un cours depuis le <Link to="/cours">catalogue</Link> : ses séances apparaîtront ici.</>}
        </EmptyState>
      )}
      {sessions?.length > 0 && (
        <div className="panel panel--flush">
          <WeekGrid sessions={sessions} detail={role === 'LECTURER' ? 'room' : 'both'} />
        </div>
      )}
    </div>
  );
}

function Planning() {
  const [filters, setFilters] = useState({ semester: 'S1', level: '', roomId: '', lecturerId: '' });
  const [sessions, setSessions] = useState(null);
  const [roomList, setRoomList] = useState([]);
  const [courseList, setCourseList] = useState([]);
  const [editing, setEditing] = useState(null);
  const [error, setError] = useState(null);

  const load = useCallback(() => {
    timetable.search(filters).then(setSessions).catch((e) => setError(errorMessage(e)));
  }, [filters]);

  useEffect(() => { load(); }, [load]);
  useEffect(() => {
    roomsApi.list().then(setRoomList).catch(() => {});
    courses.list({ size: 200 }).then((page) => setCourseList(page.content ?? [])).catch(() => {});
  }, []);

  const lecturers = useMemo(() => {
    const map = new Map();
    courseList.filter((c) => c.lecturerId).forEach((c) => map.set(c.lecturerId, c.lecturerName));
    return [...map.entries()].sort((a, b) => a[1].localeCompare(b[1]));
  }, [courseList]);

  const set = (key) => (e) => setFilters((f) => ({ ...f, [key]: e.target.value }));
  const view = filters.roomId ? 'lecturer' : filters.lecturerId ? 'room' : 'both';

  return (
    <div className="page">
      <PageHeader
        title="Emploi du temps"
        description="Planifiez les séances par cours, par salle et par enseignant. Les conflits sont refusés à l'enregistrement."
        actions={<>
          <Link to="/salles" className="btn btn--secondary">Salles</Link>
          <Button icon="plus" onClick={() => setEditing({})}>Planifier une séance</Button>
        </>}
      />
      {error && <Alert>{error}</Alert>}

      <div className="panel panel--flush">
        <div className="toolbar">
          <select value={filters.semester} onChange={set('semester')} aria-label="Semestre">
            {SEMESTERS.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          <select value={filters.level} onChange={set('level')} aria-label="Niveau">
            <option value="">Tous les niveaux</option>
            {LEVELS.map((l) => <option key={l.value} value={l.value}>{l.label}</option>)}
          </select>
          <select value={filters.roomId} onChange={set('roomId')} aria-label="Salle">
            <option value="">Toutes les salles</option>
            {roomList.map((r) => <option key={r.id} value={r.id}>{r.code} · {r.name}</option>)}
          </select>
          <select value={filters.lecturerId} onChange={set('lecturerId')} aria-label="Enseignant">
            <option value="">Tous les enseignants</option>
            {lecturers.map(([id, name]) => <option key={id} value={id}>{name}</option>)}
          </select>
        </div>
        {!sessions ? <Spinner /> : sessions.length === 0 ? (
          <EmptyState icon="calendar" title="Aucune séance pour ces critères">
            Planifiez une séance ou élargissez les filtres.
          </EmptyState>
        ) : (
          <WeekGrid sessions={sessions} detail={view} onSelect={setEditing} />
        )}
      </div>

      {editing && (
        <SessionModal
          session={editing.id ? editing : null}
          courses={courseList.filter((c) => c.status !== 'ARCHIVED')}
          rooms={roomList.filter((r) => r.active)}
          onClose={() => setEditing(null)}
          onDone={() => { setEditing(null); load(); }}
        />
      )}
    </div>
  );
}

function SessionModal({ session, courses: courseList, rooms, onClose, onDone }) {
  const [form, setForm] = useState({
    courseId: session?.courseId ?? '',
    roomId: session?.roomId ?? '',
    dayOfWeek: session?.dayOfWeek ?? 'MONDAY',
    startTime: session?.startTime ?? '08:00',
    endTime: session?.endTime ?? '10:00',
    type: session?.type ?? 'CM'
  });
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);
  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));
  const course = courseList.find((c) => c.id === form.courseId);

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    const body = { roomId: form.roomId, dayOfWeek: form.dayOfWeek, startTime: form.startTime, endTime: form.endTime, type: form.type };
    try {
      if (session) await timetable.reschedule(session.id, body);
      else await timetable.schedule(form.courseId, body);
      onDone();
    } catch (err) {
      setError(conflictMessage(err));
      setSaving(false);
    }
  };

  const cancel = async () => {
    setSaving(true);
    try {
      await timetable.cancel(session.id);
      onDone();
    } catch (err) {
      setError(conflictMessage(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={session ? `Séance de ${session.courseCode}` : 'Planifier une séance'} onClose={onClose}>
      <form onSubmit={save} className="stack" id="session-form">
        {error && <Alert>{error}</Alert>}
        {!session && (
          <Field label="Cours" required hint={course ? `Enseignant : ${course.lecturerName ?? 'à affecter'} · ${course.capacity} places` : undefined}>
            <select value={form.courseId} onChange={set('courseId')} required>
              <option value="">Choisir un cours</option>
              {courseList.map((c) => <option key={c.id} value={c.id}>{c.code} · {c.title}</option>)}
            </select>
          </Field>
        )}
        <Field label="Salle" required>
          <select value={form.roomId} onChange={set('roomId')} required>
            <option value="">Choisir une salle</option>
            {rooms.map((r) => <option key={r.id} value={r.id}>{r.code} · {r.name} ({r.capacity} places)</option>)}
          </select>
        </Field>
        <div className="form-grid form-grid--two">
          <Field label="Jour" required>
            <select value={form.dayOfWeek} onChange={set('dayOfWeek')}>
              {DAYS.map((d) => <option key={d.value} value={d.value}>{d.label}</option>)}
            </select>
          </Field>
          <Field label="Type" required>
            <select value={form.type} onChange={set('type')}>
              {SESSION_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
            </select>
          </Field>
          <Field label="Début" required><input type="time" step="1800" min="07:00" max="19:30" value={form.startTime} onChange={set('startTime')} required /></Field>
          <Field label="Fin" required><input type="time" step="1800" min="07:30" max="20:00" value={form.endTime} onChange={set('endTime')} required /></Field>
        </div>
        <div className="modal__actions">
          {session && <Button type="button" variant="danger-ghost" onClick={cancel} disabled={saving}>Supprimer la séance</Button>}
          <Button type="button" variant="secondary" onClick={onClose}>Fermer</Button>
          <Button type="submit" loading={saving}>{session ? 'Enregistrer' : 'Planifier'}</Button>
        </div>
      </form>
    </Modal>
  );
}
