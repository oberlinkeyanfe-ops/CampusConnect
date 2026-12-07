import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { courses, enrollments, errorMessage, semesterLabel, SEMESTERS } from '../../api/courses.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { CourseStatusBadge, SeatBar } from '../../components/CourseBits.jsx';
import Icon from '../../components/Icon.jsx';
import { Alert, Badge, Button, Card, EmptyState, PageHeader, Spinner } from '../../components/ui.jsx';
import { LEVELS, levelLabel } from '../../lib/format.js';

/** Catalogue des cours : consultation pour tous, inscription pour l'etudiant, gestion pour la scolarite. */
export default function CatalogPage() {
  const { isAdmin, isStudent } = useAuth();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const [search, setSearch] = useState(params.get('q') ?? '');
  const [data, setData] = useState(null);
  const [seats, setSeats] = useState({});
  const [mine, setMine] = useState({});
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [busy, setBusy] = useState(null);

  const filters = {
    q: params.get('q') ?? '',
    level: params.get('level') ?? '',
    semester: params.get('semester') ?? '',
    status: params.get('status') ?? (isAdmin ? '' : 'ACTIVE')
  };

  const loadSeats = useCallback((list) => {
    list.forEach((c) => enrollments.availability(c.id)
      .then((a) => setSeats((s) => ({ ...s, [c.id]: a })))
      .catch(() => {}));
  }, []);

  const loadMine = useCallback(() => {
    if (!isStudent) return Promise.resolve();
    return enrollments.mine('ACTIVE')
      .then((list) => setMine(Object.fromEntries(list.map((e) => [e.courseId, e]))))
      .catch(() => {});
  }, [isStudent]);

  useEffect(() => {
    setError(null);
    courses.list(filters).then((page) => { setData(page); loadSeats(page.content); }).catch((e) => setError(errorMessage(e)));
    loadMine();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [params]);

  useEffect(() => {
    const timer = setTimeout(() => { if (search !== filters.q) update({ q: search }); }, 300);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  const update = (changes) => {
    const next = { ...filters, ...changes };
    setParams(Object.fromEntries(Object.entries(next).filter(([, v]) => v !== '')));
  };

  const enroll = async (course) => {
    setBusy(course.id);
    setNotice(null);
    try {
      await enrollments.enroll(course.id);
      setNotice({ tone: 'success', text: `Inscription à ${course.code} enregistrée.` });
    } catch (e) {
      setNotice({ tone: 'error', text: `${course.code} : ${errorMessage(e)}` });
    } finally {
      setBusy(null);
      loadMine();
      loadSeats([course]);
    }
  };

  const hasFilters = filters.q || filters.level || filters.semester || (isAdmin && filters.status);

  return (
    <div className="page">
      <PageHeader
        title="Catalogue des cours"
        description={isStudent
          ? 'Choisissez vos cours : les places sont limitées, une inscription est confirmée dès que vous la validez.'
          : 'Les cours proposés par le département, leurs enseignants et le remplissage de chaque cours.'}
        actions={isAdmin && <Button icon="plus" onClick={() => navigate('/cours/nouveau')}>Nouveau cours</Button>}
      />

      {notice && <Alert tone={notice.tone}>{notice.text}</Alert>}

      <Card padded={false}>
        <div className="toolbar">
          <div className="search">
            <Icon name="search" />
            <input type="search" placeholder="Code, intitulé ou enseignant" value={search}
              onChange={(e) => setSearch(e.target.value)} aria-label="Rechercher un cours" />
          </div>
          <select value={filters.level} onChange={(e) => update({ level: e.target.value })} aria-label="Niveau">
            <option value="">Tous les niveaux</option>
            {LEVELS.map((l) => <option key={l.value} value={l.value}>{l.label}</option>)}
          </select>
          <select value={filters.semester} onChange={(e) => update({ semester: e.target.value })} aria-label="Semestre">
            <option value="">Tous les semestres</option>
            {SEMESTERS.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          {isAdmin && (
            <select value={filters.status} onChange={(e) => update({ status: e.target.value })} aria-label="Statut">
              <option value="">Ouverts et archivés</option>
              <option value="ACTIVE">Ouverts</option>
              <option value="ARCHIVED">Archivés</option>
            </select>
          )}
          {hasFilters && <Button variant="ghost" onClick={() => { setSearch(''); setParams({}); }}>Réinitialiser</Button>}
        </div>

        {error && <div className="card__body"><Alert>{error}</Alert></div>}
        {!data && !error && <Spinner />}
        {data && data.content.length === 0 && (
          <EmptyState icon="book" title="Aucun cours trouvé">
            {hasFilters ? 'Modifiez ou réinitialisez les filtres.' : "Aucun cours n'a encore été créé."}
          </EmptyState>
        )}
        {data && data.content.length > 0 && (
          <div className="table-wrap">
            <table className="table table--hover">
              <thead>
                <tr>
                  <th>Cours</th><th>Niveau</th><th>Crédits</th><th>Enseignant</th><th>Places</th>
                  {isStudent ? <th aria-label="Inscription" /> : <th>Statut</th>}
                </tr>
              </thead>
              <tbody>
                {data.content.map((c) => (
                  <tr key={c.id} onClick={() => navigate(`/cours/${c.id}`)} tabIndex={0}
                    onKeyDown={(e) => e.key === 'Enter' && navigate(`/cours/${c.id}`)}>
                    <td>
                      <div className="course-cell">
                        <span className="course-code">{c.code}</span>
                        <div><strong>{c.title}</strong><span>{semesterLabel(c.semester)}{c.program ? ` · ${c.program}` : ''}</span></div>
                      </div>
                    </td>
                    <td>{levelLabel(c.level)}</td>
                    <td className="num">{c.credits}</td>
                    <td>{c.lecturerName || <span className="muted">À affecter</span>}</td>
                    <td><SeatBar availability={seats[c.id]} compact /></td>
                    {isStudent ? (
                      <td className="cell-action" onClick={(e) => e.stopPropagation()}>
                        {mine[c.id] ? <Badge tone="success">Inscrit</Badge>
                          : seats[c.id]?.full ? <Badge tone="neutral">Complet</Badge>
                            : <Button variant="secondary" loading={busy === c.id} onClick={() => enroll(c)}>S'inscrire</Button>}
                      </td>
                    ) : <td><CourseStatusBadge status={c.status} /></td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}
