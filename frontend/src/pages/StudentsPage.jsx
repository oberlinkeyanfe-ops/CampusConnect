import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { api, query } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Icon from '../components/Icon.jsx';
import { Alert, Avatar, Button, Card, EmptyState, PageHeader, Pagination, Spinner, StatusBadge } from '../components/ui.jsx';
import { LEVELS, PROGRAMS, STATUSES, fullName, initials, levelLabel } from '../lib/format.js';

const PAGE_SIZE = 15;

export default function StudentsPage() {
  const { isAdmin } = useAuth();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const [search, setSearch] = useState(params.get('q') ?? '');
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  const filters = {
    q: params.get('q') ?? '',
    level: params.get('level') ?? '',
    status: params.get('status') ?? '',
    program: params.get('program') ?? '',
    page: Number(params.get('page') ?? 0)
  };

  useEffect(() => {
    setError(null);
    api.get(`/students${query({ ...filters, size: PAGE_SIZE })}`).then(setData).catch((e) => setError(e.message));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [params]);

  useEffect(() => {
    const timer = setTimeout(() => {
      if (search !== filters.q) update({ q: search });
    }, 300);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  const update = (changes) => {
    const next = { ...filters, page: 0, ...changes };
    const clean = Object.fromEntries(Object.entries(next).filter(([, v]) => v !== '' && v !== 0));
    setParams(clean);
  };

  const hasFilters = filters.q || filters.level || filters.status || filters.program;

  return (
    <div className="page">
      <PageHeader
        title="Étudiants"
        description="Recherchez un dossier par nom, matricule ou email."
        actions={isAdmin && <Button icon="plus" onClick={() => navigate('/etudiants/nouveau')}>Nouvel étudiant</Button>}
      />

      <Card padded={false}>
        <div className="toolbar">
          <div className="search">
            <Icon name="search" />
            <input type="search" placeholder="Nom, matricule ou email" value={search}
              onChange={(e) => setSearch(e.target.value)} aria-label="Rechercher un étudiant" />
          </div>
          <select value={filters.level} onChange={(e) => update({ level: e.target.value })} aria-label="Niveau">
            <option value="">Tous les niveaux</option>
            {LEVELS.map((l) => <option key={l.value} value={l.value}>{l.label}</option>)}
          </select>
          <select value={filters.program} onChange={(e) => update({ program: e.target.value })} aria-label="Filière">
            <option value="">Toutes les filières</option>
            {PROGRAMS.map((p) => <option key={p} value={p}>{p}</option>)}
          </select>
          <select value={filters.status} onChange={(e) => update({ status: e.target.value })} aria-label="Statut">
            <option value="">Tous les statuts</option>
            {STATUSES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          {hasFilters && <Button variant="ghost" onClick={() => { setSearch(''); setParams({}); }}>Réinitialiser</Button>}
        </div>

        {error && <div className="card__body"><Alert>{error}</Alert></div>}
        {!data && !error && <Spinner />}
        {data && data.content.length === 0 && (
          <EmptyState icon="search" title="Aucun étudiant trouvé">
            {hasFilters ? 'Modifiez ou réinitialisez les filtres.' : "Aucun dossier n'a encore été créé."}
          </EmptyState>
        )}
        {data && data.content.length > 0 && (
          <>
            <div className="table-wrap">
              <table className="table table--hover">
                <thead>
                  <tr><th>Étudiant</th><th>Matricule</th><th>Filière</th><th>Niveau</th><th>Statut</th></tr>
                </thead>
                <tbody>
                  {data.content.map((s) => (
                    <tr key={s.id} onClick={() => navigate(`/etudiants/${s.id}`)} tabIndex={0}
                      onKeyDown={(e) => e.key === 'Enter' && navigate(`/etudiants/${s.id}`)}>
                      <td>
                        <div className="person">
                          <Avatar text={initials(s)} size={34} />
                          <div><strong>{fullName(s)}</strong><span>{s.email}</span></div>
                        </div>
                      </td>
                      <td className="num">{s.matricule}</td>
                      <td>{s.program || '—'}</td>
                      <td>{levelLabel(s.level)}</td>
                      <td><StatusBadge value={s.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={data.page} size={data.size} totalPages={data.totalPages}
              totalElements={data.totalElements} onChange={(page) => update({ page })} />
          </>
        )}
      </Card>
    </div>
  );
}
