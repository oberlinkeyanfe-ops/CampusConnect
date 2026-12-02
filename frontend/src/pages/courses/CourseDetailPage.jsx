import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client.js';
import { courses, enrollments, errorMessage, mark, semesterLabel } from '../../api/courses.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { CourseStatusBadge, Distribution, FinalMark, SeatBar } from '../../components/CourseBits.jsx';
import Icon from '../../components/Icon.jsx';
import { Alert, Badge, Button, EmptyState, Field, InfoList, Modal, Spinner } from '../../components/ui.jsx';
import { formatDate, levelLabel, MATRICULE_PATTERN } from '../../lib/format.js';

export default function CourseDetailPage() {
  const { id } = useParams();
  const { session, isAdmin, isStudent } = useAuth();
  const [course, setCourse] = useState(null);
  const [seats, setSeats] = useState(null);
  const [error, setError] = useState(null);

  const loadCourse = useCallback(() => courses.get(id).then(setCourse).catch((e) => setError(errorMessage(e))), [id]);
  const loadSeats = useCallback(() => enrollments.availability(id).then(setSeats).catch(() => {}), [id]);

  useEffect(() => { loadCourse(); loadSeats(); }, [loadCourse, loadSeats]);

  if (error) return <div className="page"><BackLink /><Alert>{error}</Alert></div>;
  if (!course) return <div className="page"><Spinner /></div>;

  const manages = isAdmin || (session.role === 'LECTURER' && course.lecturerId === session.userId);

  return (
    <div className="page">
      <BackLink />
      <header className="profile-head profile-head--cover">
        <div className="profile-head__main">
          <span className="course-code course-code--large">{course.code}</span>
          <h1>{course.title}</h1>
          <div className="profile-head__meta">
            <span>{levelLabel(course.level)}</span>
            <span>{semesterLabel(course.semester)}</span>
            <span>{course.credits} crédits</span>
            <span>{course.lecturerName ? `Enseignant : ${course.lecturerName}` : 'Enseignant à affecter'}</span>
            <CourseStatusBadge status={course.status} />
          </div>
        </div>
        <div className="course-head__seats"><SeatBar availability={seats} /></div>
      </header>

      {isStudent && <StudentEnrollment course={course} seats={seats} onChange={loadSeats} />}
      {isAdmin && <AdminTools course={course} onCourseChange={setCourse} onSeatsChange={loadSeats} />}
      {manages ? <ManagerView course={course} onSeatsChange={loadSeats} /> : !isStudent && (
        <Alert tone="info">Les notes de ce cours sont gérées par son enseignant{course.lecturerName ? ` (${course.lecturerName})` : ''}.</Alert>
      )}
      {course.description && (
        <section className="panel">
          <h3>Présentation du cours</h3>
          <p>{course.description}</p>
        </section>
      )}
    </div>
  );
}

function BackLink() {
  const { session } = useAuth();
  const to = session.role === 'LECTURER' ? '/mes-cours' : '/cours';
  return <Link to={to} className="back-link"><Icon name="back" size={16} /> {session.role === 'LECTURER' ? 'Mes cours' : 'Catalogue des cours'}</Link>;
}

/* ---------- Etudiant : s'inscrire, annuler, voir sa note ---------- */

function StudentEnrollment({ course, seats, onChange }) {
  const [enrollment, setEnrollment] = useState(undefined);
  const [grade, setGrade] = useState(null);
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);
  const [confirm, setConfirm] = useState(false);

  const load = useCallback(() => {
    enrollments.mine('ACTIVE').then((list) => setEnrollment(list.find((e) => e.courseId === course.id) ?? null)).catch(() => setEnrollment(null));
    courses.myGrades().then((g) => setGrade(g.courses.find((c) => c.courseId === course.id) ?? null)).catch(() => {});
  }, [course.id]);

  useEffect(() => { load(); }, [load]);

  const run = async (action, success) => {
    setBusy(true);
    setMessage(null);
    try {
      await action();
      setMessage({ tone: 'success', text: success });
    } catch (e) {
      setMessage({ tone: 'error', text: errorMessage(e) });
    } finally {
      setBusy(false);
      setConfirm(false);
      load();
      onChange();
    }
  };

  if (enrollment === undefined) return <Spinner />;

  return (
    <section className="panel enroll-panel">
      {message && <Alert tone={message.tone}>{message.text}</Alert>}
      {enrollment ? (
        <div className="enroll-panel__row">
          <div>
            <h3>Vous êtes inscrit à ce cours</h3>
            <p className="muted">Inscription du {formatDate(enrollment.enrolledAt)}.</p>
          </div>
          <Button variant="danger-ghost" onClick={() => setConfirm(true)}>Annuler mon inscription</Button>
        </div>
      ) : (
        <div className="enroll-panel__row">
          <div>
            <h3>{course.status === 'ARCHIVED' ? 'Ce cours est archivé' : seats?.full ? 'Ce cours est complet' : 'Inscrivez-vous à ce cours'}</h3>
            <p className="muted">{course.status === 'ARCHIVED' ? "Il n'accepte plus d'inscriptions."
              : seats?.full ? 'Toutes les places sont prises. Une place peut se libérer si un étudiant annule.'
                : 'Votre place est réservée dès que vous validez.'}</p>
          </div>
          <Button icon="check" loading={busy} disabled={course.status === 'ARCHIVED' || seats?.full}
            onClick={() => run(() => enrollments.enroll(course.id), `Inscription à ${course.code} enregistrée.`)}>
            S'inscrire
          </Button>
        </div>
      )}
      {enrollment && grade?.finalMark != null && (
        <div className="my-grade">
          <InfoList items={[
            ['Contrôle continu', `${mark(grade.continuousAssessment)} / 20`],
            ['Travaux pratiques', `${mark(grade.practicalWork)} / 20`],
            ['Examen', `${mark(grade.exam)} / 20`]
          ]} />
          <div className="my-grade__final">
            <span className="eyebrow">Note finale</span>
            <FinalMark value={grade.finalMark} band={grade.band} mention={grade.mention} passed={grade.passed} />
            <span className="small muted">{grade.mention} · {grade.passed ? 'cours validé' : 'cours non validé'}</span>
          </div>
        </div>
      )}
      {confirm && (
        <Modal title="Annuler l'inscription" onClose={() => setConfirm(false)} footer={<>
          <Button variant="secondary" onClick={() => setConfirm(false)}>Garder mon inscription</Button>
          <Button variant="danger" loading={busy} onClick={() => run(() => enrollments.cancel(enrollment.id), `Inscription à ${course.code} annulée.`)}>Annuler l'inscription</Button>
        </>}>
          <p>Votre place à <strong>{course.code}</strong> sera libérée et pourra être prise par un autre étudiant. Si le cours devient complet, vous ne pourrez plus vous réinscrire.</p>
        </Modal>
      )}
    </section>
  );
}

/* ---------- Enseignant du cours et scolarite : inscrits, notes, performance ---------- */

function ManagerView({ course, onSeatsChange }) {
  const { isAdmin } = useAuth();
  const [tab, setTab] = useState('students');
  const [roster, setRoster] = useState(null);
  const [performance, setPerformance] = useState(null);
  const [error, setError] = useState(null);
  const [editing, setEditing] = useState(null);
  const [cancelling, setCancelling] = useState(null);

  const load = useCallback(() => {
    setError(null);
    enrollments.forCourse(course.id).then((p) => setRoster(p.content)).catch((e) => setError(errorMessage(e)));
    courses.performance(course.id).then(setPerformance).catch((e) => setError(errorMessage(e)));
  }, [course.id]);

  useEffect(() => { load(); }, [load]);

  // Inscrits (source : Enrollment Service) completes par leurs notes (source : Course Service)
  const rows = useMemo(() => {
    if (!roster) return null;
    const grades = Object.fromEntries((performance?.students ?? []).map((s) => [s.studentId, s]));
    return roster.map((e) => ({ enrollment: e, grade: grades[e.studentId] ?? null }))
      .sort((a, b) => (b.grade?.finalMark ?? -1) - (a.grade?.finalMark ?? -1)
        || (a.enrollment.studentName ?? '').localeCompare(b.enrollment.studentName ?? ''));
  }, [roster, performance]);

  return (
    <section className="section">
      <div className="tabs" role="tablist">
        <button role="tab" aria-selected={tab === 'students'} className={`tab ${tab === 'students' ? 'is-active' : ''}`} onClick={() => setTab('students')}>
          Étudiants et notes{roster ? ` (${roster.length})` : ''}
        </button>
        <button role="tab" aria-selected={tab === 'performance'} className={`tab ${tab === 'performance' ? 'is-active' : ''}`} onClick={() => setTab('performance')}>
          Performance du cours
        </button>
      </div>
      {error && <Alert>{error}</Alert>}

      {tab === 'students' && (!rows ? <Spinner /> : rows.length === 0 ? (
        <EmptyState icon="students" title="Aucun étudiant inscrit">Les étudiants apparaissent ici dès qu'ils s'inscrivent au cours.</EmptyState>
      ) : (
        <div className="card">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Rang</th><th>Étudiant</th><th className="num">CC</th><th className="num">TP</th><th className="num">Examen</th><th>Note finale</th><th aria-label="Actions" /></tr>
              </thead>
              <tbody>
                {rows.map(({ enrollment: e, grade: g }) => (
                  <tr key={e.id}>
                    <td className="num">{g?.rank ?? '—'}</td>
                    <td><div className="person"><div><strong>{e.studentName}</strong><span>{e.matricule}</span></div></div></td>
                    <td className="num">{mark(g?.continuousAssessment)}</td>
                    <td className="num">{mark(g?.practicalWork)}</td>
                    <td className="num">{mark(g?.exam)}</td>
                    <td><FinalMark value={g?.finalMark} band={g?.band} mention={g?.mention} passed={g?.passed} /></td>
                    <td className="cell-action row-actions">
                      <button className="link" onClick={() => setEditing({ enrollment: e, grade: g })}>{g?.finalMark != null ? 'Modifier' : 'Noter'}</button>
                      {isAdmin && <button className="link link--danger" onClick={() => setCancelling(e)}>Désinscrire</button>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      ))}

      {tab === 'performance' && (!performance ? <Spinner /> : <PerformancePanel performance={performance} />)}

      {editing && <GradeModal course={course} target={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); load(); }} />}
      {cancelling && (
        <CancelModal enrollment={cancelling} course={course} onClose={() => setCancelling(null)}
          onDone={() => { setCancelling(null); load(); onSeatsChange(); }} />
      )}
    </section>
  );
}

function PerformancePanel({ performance: p }) {
  if (p.graded === 0) {
    return <EmptyState icon="maturity" title="Pas encore de notes">Les indicateurs s'affichent dès la première note saisie ({p.enrolled} inscrit{p.enrolled > 1 ? 's' : ''}).</EmptyState>;
  }
  return (
    <>
      <div className="figures figures--flat">
        <div><strong>{mark(p.average)}</strong><span>moyenne du cours</span></div>
        <div><strong>{mark(p.median)}</strong><span>médiane</span></div>
        <div><strong>{mark(p.passRate)} %</strong><span>de réussite (seuil {mark(p.passMark)}/20)</span></div>
        <div><strong>{p.atRisk}</strong><span>étudiant{p.atRisk > 1 ? 's' : ''} en difficulté</span></div>
      </div>
      <div className="grid-2">
        <section className="card">
          <header className="card__header"><div><h2 className="card__title">Répartition des mentions</h2>
            <p className="card__subtitle">{p.graded} étudiant{p.graded > 1 ? 's' : ''} noté{p.graded > 1 ? 's' : ''} sur {p.enrolled} inscrit{p.enrolled > 1 ? 's' : ''}</p></div></header>
          <div className="card__body"><Distribution distribution={p.distribution} graded={p.graded} /></div>
        </section>
        <section className="card">
          <header className="card__header"><div><h2 className="card__title">Écarts</h2>
            <p className="card__subtitle">Note la plus basse et la plus haute</p></div></header>
          <div className="card__body">
            <InfoList items={[['Note minimale', `${mark(p.min)} / 20`], ['Note maximale', `${mark(p.max)} / 20`], ['Non notés', String(p.enrolled - p.graded)]]} />
            {p.atRisk > 0 && (
              <ul className="watch">
                {p.students.filter((s) => s.passed === false).map((s) => (
                  <li key={s.studentId} className="watch__row">
                    <span className="watch__who"><strong>{s.studentName}</strong><span>{s.matricule}</span></span>
                    <Badge tone="warning">{mark(s.finalMark)} / 20</Badge>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>
      </div>
    </>
  );
}

function GradeModal({ course, target, onClose, onSaved }) {
  const { enrollment, grade } = target;
  const [form, setForm] = useState({
    continuousAssessment: grade?.continuousAssessment ?? '',
    practicalWork: grade?.practicalWork ?? '',
    exam: grade?.exam ?? '',
    comment: grade?.comment ?? ''
  });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const toNumber = (v) => (v === '' ? null : Number(String(v).replace(',', '.')));
      await courses.recordGrade(course.id, enrollment.studentId, {
        continuousAssessment: toNumber(form.continuousAssessment),
        practicalWork: toNumber(form.practicalWork),
        exam: toNumber(form.exam),
        comment: form.comment.trim() || null
      });
      onSaved();
    } catch (err) {
      setErrors(err.fields || {});
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const input = (name, label) => (
    <Field label={label} error={errors[name]} required>
      <input type="text" inputMode="decimal" value={form[name]} placeholder="sur 20"
        onChange={(ev) => setForm({ ...form, [name]: ev.target.value })} />
    </Field>
  );

  return (
    <Modal title={`Notes de ${enrollment.studentName}`} onClose={onClose} footer={<>
      <Button variant="secondary" onClick={onClose}>Annuler</Button>
      <Button type="submit" form="grade-form" loading={saving}>Enregistrer</Button>
    </>}>
      <form id="grade-form" onSubmit={save} className="stack">
        <p className="muted small">{enrollment.matricule} · {course.code}. Note finale = 30 % contrôle continu + 20 % TP + 50 % examen.</p>
        {error && <Alert>{error}</Alert>}
        <div className="form-grid form-grid--3">
          {input('continuousAssessment', 'Contrôle continu')}
          {input('practicalWork', 'Travaux pratiques')}
          {input('exam', 'Examen')}
        </div>
        <Field label="Commentaire" error={errors.comment} hint="Visible par l'étudiant (500 caractères au plus).">
          <textarea rows={3} maxLength={500} value={form.comment} onChange={(ev) => setForm({ ...form, comment: ev.target.value })} />
        </Field>
      </form>
    </Modal>
  );
}

function CancelModal({ enrollment, course, onClose, onDone }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const run = async () => {
    setBusy(true);
    try {
      await enrollments.cancel(enrollment.id);
      onDone();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };
  return (
    <Modal title="Désinscrire l'étudiant" onClose={onClose} footer={<>
      <Button variant="secondary" onClick={onClose}>Annuler</Button>
      <Button variant="danger" loading={busy} onClick={run}>Désinscrire</Button>
    </>}>
      {error && <Alert>{error}</Alert>}
      <p><strong>{enrollment.studentName}</strong> ({enrollment.matricule}) ne sera plus inscrit à {course.code}. Sa place sera libérée ; ses notes restent conservées.</p>
    </Modal>
  );
}

/* ---------- Scolarite : modifier, affecter, inscrire, archiver, supprimer ---------- */

function AdminTools({ course, onCourseChange, onSeatsChange }) {
  const navigate = useNavigate();
  const [modal, setModal] = useState(null);
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);

  const toggleArchive = async () => {
    setBusy(true);
    setMessage(null);
    try {
      const { title, description, credits, semester, level, program, capacity } = course;
      onCourseChange(await courses.update(course.id, {
        title, description, credits, semester, level, program, capacity,
        status: course.status === 'ARCHIVED' ? 'ACTIVE' : 'ARCHIVED'
      }));
    } catch (e) {
      setMessage({ tone: 'error', text: errorMessage(e) });
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      {message && <Alert tone={message.tone}>{message.text}</Alert>}
      <div className="admin-tools">
        <Button variant="secondary" icon="edit" onClick={() => navigate(`/cours/${course.id}/modifier`)}>Modifier</Button>
        <Button variant="secondary" icon="user" onClick={() => setModal('lecturer')}>{course.lecturerId ? "Changer d'enseignant" : 'Affecter un enseignant'}</Button>
        <Button variant="secondary" icon="plus" disabled={course.status === 'ARCHIVED'} onClick={() => setModal('enroll')}>Inscrire un étudiant</Button>
        <Button variant="ghost" loading={busy} onClick={toggleArchive}>{course.status === 'ARCHIVED' ? 'Rouvrir le cours' : 'Archiver'}</Button>
        <Button variant="danger-ghost" icon="trash" onClick={() => setModal('delete')}>Supprimer</Button>
      </div>
      {modal === 'lecturer' && <LecturerModal course={course} onClose={() => setModal(null)} onSaved={(c) => { onCourseChange(c); setModal(null); }} />}
      {modal === 'enroll' && (
        <EnrollStudentModal course={course} onClose={() => setModal(null)}
          onDone={(text) => { setModal(null); setMessage({ tone: 'success', text }); onSeatsChange(); }} />
      )}
      {modal === 'delete' && <DeleteModal course={course} onClose={() => setModal(null)} onDeleted={() => navigate('/cours')} />}
    </>
  );
}

function LecturerModal({ course, onClose, onSaved }) {
  const [known, setKnown] = useState([]);
  const [form, setForm] = useState({ lecturerId: course.lecturerId ?? '', lecturerName: course.lecturerName ?? '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);

  // Enseignants deja affectes a d'autres cours, proposes en raccourci
  useEffect(() => {
    courses.list({ size: 200 }).then((page) => {
      const map = new Map();
      page.content.filter((c) => c.lecturerId).forEach((c) => map.set(c.lecturerId, c.lecturerName));
      setKnown([...map.entries()].map(([lecturerId, lecturerName]) => ({ lecturerId, lecturerName })));
    }).catch(() => {});
  }, []);

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      onSaved(await courses.assignLecturer(course.id, form.lecturerId.trim(), form.lecturerName.trim()));
    } catch (err) {
      setErrors(err.fields || {});
      setError(errorMessage(err));
      setSaving(false);
    }
  };

  const remove = async () => {
    setSaving(true);
    try {
      onSaved(await courses.unassignLecturer(course.id));
    } catch (err) {
      setError(errorMessage(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={`Enseignant de ${course.code}`} onClose={onClose} footer={<>
      {course.lecturerId && <Button variant="danger-ghost" onClick={remove} disabled={saving}>Retirer l'enseignant</Button>}
      <Button variant="secondary" onClick={onClose}>Annuler</Button>
      <Button type="submit" form="lecturer-form" loading={saving}>Affecter</Button>
    </>}>
      <form id="lecturer-form" onSubmit={save} className="stack">
        {error && <Alert>{error}</Alert>}
        {known.length > 0 && (
          <div>
            <span className="field__label">Enseignants connus</span>
            <div className="pills">
              {known.map((k) => (
                <button type="button" key={k.lecturerId} className={`pill ${form.lecturerId === k.lecturerId ? 'is-active' : ''}`}
                  onClick={() => setForm({ lecturerId: k.lecturerId, lecturerName: k.lecturerName })}>{k.lecturerName}</button>
              ))}
            </div>
          </div>
        )}
        <Field label="Nom affiché" error={errors.lecturerName} required>
          <input value={form.lecturerName} onChange={(e) => setForm({ ...form, lecturerName: e.target.value })} placeholder="Pr. Nkoulou" />
        </Field>
        <Field label="Identifiant du compte enseignant" error={errors.lecturerId} required
          hint="Identifiant (UUID) du compte de l'enseignant dans l'Auth Service : c'est lui qui pourra noter ce cours.">
          <input value={form.lecturerId} onChange={(e) => setForm({ ...form, lecturerId: e.target.value })} className="mono" />
        </Field>
      </form>
    </Modal>
  );
}

function EnrollStudentModal({ course, onClose, onDone }) {
  const [matricule, setMatricule] = useState('');
  const [student, setStudent] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const find = async (e) => {
    e.preventDefault();
    setError(null);
    setStudent(null);
    if (!MATRICULE_PATTERN.test(matricule.trim())) {
      setError('Matricule au format 26CC00001.');
      return;
    }
    setBusy(true);
    try {
      setStudent(await api.get(`/students/matricule/${encodeURIComponent(matricule.trim().toUpperCase())}`));
    } catch (err) {
      setError(err.status === 404 ? 'Aucun étudiant avec ce matricule.' : errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const enroll = async () => {
    setBusy(true);
    setError(null);
    try {
      await enrollments.enroll(course.id, student.userId);
      onDone(`${student.firstName} ${student.lastName} est inscrit à ${course.code}.`);
    } catch (err) {
      setError(errorMessage(err).replace('Vous êtes', "L'étudiant est"));
      setBusy(false);
    }
  };

  return (
    <Modal title={`Inscrire un étudiant à ${course.code}`} onClose={onClose} footer={<>
      <Button variant="secondary" onClick={onClose}>Annuler</Button>
      <Button onClick={enroll} loading={busy && !!student} disabled={!student || !student.userId}>Inscrire</Button>
    </>}>
      <form onSubmit={find} className="stack">
        <Field label="Matricule de l'étudiant">
          <div className="inline-form">
            <input value={matricule} onChange={(e) => setMatricule(e.target.value)} placeholder="26CC00001" autoFocus />
            <Button type="submit" variant="secondary" icon="search" loading={busy && !student}>Rechercher</Button>
          </div>
        </Field>
        {error && <Alert>{error}</Alert>}
        {student && (
          student.userId ? (
            <Alert tone="info" title={`${student.firstName} ${student.lastName}`}>{student.matricule} · {levelLabel(student.level)} · {student.email}</Alert>
          ) : (
            <Alert tone="warning">Ce dossier n'est rattaché à aucun compte : l'étudiant doit d'abord créer son compte pour pouvoir être inscrit.</Alert>
          )
        )}
      </form>
    </Modal>
  );
}

function DeleteModal({ course, onClose, onDeleted }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const run = async () => {
    setBusy(true);
    try {
      await courses.remove(course.id);
      onDeleted();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };
  return (
    <Modal title="Supprimer le cours" onClose={onClose} footer={<>
      <Button variant="secondary" onClick={onClose}>Annuler</Button>
      <Button variant="danger" loading={busy} onClick={run}>Supprimer définitivement</Button>
    </>}>
      {error && <Alert>{error}</Alert>}
      <p>Le cours <strong>{course.code} – {course.title}</strong> et ses notes seront supprimés définitivement. Un cours qui a des inscrits ne peut pas être supprimé : archivez-le.</p>
    </Modal>
  );
}
