import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { courses, enrollments, errorMessage, mark, semesterLabel } from '../../api/courses.js';
import { FinalMark } from '../../components/CourseBits.jsx';
import { Alert, Badge, Button, Card, EmptyState, Modal, PageHeader, Spinner } from '../../components/ui.jsx';
import { formatDate } from '../../lib/format.js';

/** Espace etudiant : inscriptions en cours, releve de notes et historique des annulations. */
export default function MyEnrollmentsPage() {
  const navigate = useNavigate();
  const [list, setList] = useState(null);
  const [grades, setGrades] = useState(null);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [cancelling, setCancelling] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    enrollments.mine().then(setList).catch((e) => setError(errorMessage(e)));
    courses.myGrades().then(setGrades).catch(() => setGrades({ courses: [] }));
  }, []);

  useEffect(() => { load(); }, [load]);

  const cancel = async () => {
    setBusy(true);
    try {
      await enrollments.cancel(cancelling.id);
      setNotice({ tone: 'success', text: `Inscription à ${cancelling.courseCode} annulée.` });
    } catch (e) {
      setNotice({ tone: 'error', text: errorMessage(e) });
    } finally {
      setBusy(false);
      setCancelling(null);
      load();
    }
  };

  if (error) return <div className="page"><Alert>{error}</Alert></div>;
  if (!list || !grades) return <div className="page"><Spinner /></div>;

  const active = list.filter((e) => e.status === 'ACTIVE');
  const cancelled = list.filter((e) => e.status === 'CANCELLED');
  const gradeOf = Object.fromEntries(grades.courses.map((g) => [g.courseId, g]));

  return (
    <div className="page">
      <PageHeader
        title="Mes inscriptions"
        description="Les cours auxquels vous êtes inscrit, vos notes et votre moyenne pondérée par les crédits."
        actions={<Button icon="plus" onClick={() => navigate('/cours')}>S'inscrire à un cours</Button>}
      />
      {notice && <Alert tone={notice.tone}>{notice.text}</Alert>}

      <div className="figures figures--flat">
        <div><strong>{active.length}</strong><span>cours suivi{active.length > 1 ? 's' : ''}</span></div>
        <div><strong>{grades.weightedAverage != null ? mark(grades.weightedAverage) : '—'}</strong><span>moyenne pondérée sur 20</span></div>
        <div><strong>{grades.creditsEarned ?? 0}</strong><span>crédits validés</span></div>
        <div><strong>{grades.creditsAttempted ?? 0}</strong><span>crédits évalués</span></div>
      </div>

      <Card title="Cours en cours" padded={active.length === 0}>
        {active.length === 0 ? (
          <EmptyState icon="book" title="Aucune inscription">
            Parcourez le <Link to="/cours">catalogue</Link> pour choisir vos cours.
          </EmptyState>
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Cours</th><th className="num">Crédits</th><th className="num">CC</th><th className="num">TP</th><th className="num">Examen</th><th>Note finale</th><th aria-label="Actions" /></tr>
              </thead>
              <tbody>
                {active.map((e) => {
                  const g = gradeOf[e.courseId];
                  return (
                    <tr key={e.id}>
                      <td>
                        <Link to={`/cours/${e.courseId}`} className="course-cell">
                          <span className="course-code">{e.courseCode}</span>
                          <div><strong>{e.courseTitle}</strong><span>{g ? semesterLabel(g.semester) : `Inscrit le ${formatDate(e.enrolledAt)}`}</span></div>
                        </Link>
                      </td>
                      <td className="num">{g?.credits ?? '—'}</td>
                      <td className="num">{mark(g?.continuousAssessment)}</td>
                      <td className="num">{mark(g?.practicalWork)}</td>
                      <td className="num">{mark(g?.exam)}</td>
                      <td><FinalMark value={g?.finalMark} band={g?.band} mention={g?.mention} passed={g?.passed} /></td>
                      <td className="cell-action"><button className="link link--danger" onClick={() => setCancelling(e)}>Annuler</button></td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {cancelled.length > 0 && (
        <Card title="Inscriptions annulées" padded={false}>
          <div className="table-wrap">
            <table className="table table--compact">
              <tbody>
                {cancelled.map((e) => (
                  <tr key={e.id}>
                    <td><span className="course-code">{e.courseCode}</span> {e.courseTitle}</td>
                    <td className="cell-action"><Badge tone="neutral">Annulée le {formatDate(e.cancelledAt)}</Badge></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {cancelling && (
        <Modal title="Annuler l'inscription" onClose={() => setCancelling(null)} footer={<>
          <Button variant="secondary" onClick={() => setCancelling(null)}>Garder mon inscription</Button>
          <Button variant="danger" loading={busy} onClick={cancel}>Annuler l'inscription</Button>
        </>}>
          <p>Votre place à <strong>{cancelling.courseCode}</strong> sera libérée et pourra être prise par un autre étudiant.</p>
        </Modal>
      )}
    </div>
  );
}
