import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, query } from '../api/client.js';
import { LEVELS, PROGRAMS, fullName, initials } from '../lib/format.js';
import { Avatar, EmptyState, Spinner, StatusBadge } from './ui.jsx';

/** Parcours d'une promotion (niveau + filiere) sous forme de trombinoscope. */
export default function CohortBrowser({ initialLevel = 'M1', initialProgram = 'Génie Logiciel', title = 'Promotions' }) {
  const [level, setLevel] = useState(initialLevel);
  const [program, setProgram] = useState(initialProgram);
  const [page, setPage] = useState(null);

  useEffect(() => {
    setPage(null);
    api.get(`/students${query({ level, program, size: 12 })}`).then(setPage).catch(() => setPage({ content: [], totalElements: 0 }));
  }, [level, program]);

  return (
    <section className="section">
      <div className="section__head">
        <div>
          <h2>{title}</h2>
          <p>Choisissez un niveau et une filière pour parcourir les étudiants.</p>
        </div>
        <select value={program} onChange={(e) => setProgram(e.target.value)} aria-label="Filière" className="select-inline">
          <option value="">Toutes les filières</option>
          {PROGRAMS.map((p) => <option key={p} value={p}>{p}</option>)}
        </select>
      </div>
      <div className="pills" role="tablist">
        {LEVELS.map((l) => (
          <button key={l.value} role="tab" aria-selected={level === l.value} className={`pill ${level === l.value ? 'is-active' : ''}`}
            onClick={() => setLevel(l.value)}>{l.label}</button>
        ))}
      </div>
      {!page && <Spinner />}
      {page && page.content.length === 0 && (
        <EmptyState icon="students" title="Aucun étudiant dans cette promotion">Essayez un autre niveau ou une autre filière.</EmptyState>
      )}
      {page && page.content.length > 0 && (
        <>
          <div className="people">
            {page.content.map((s) => (
              <Link key={s.id} to={`/etudiants/${s.id}`} className="person-card">
                <Avatar text={initials(s)} size={48} />
                <strong>{fullName(s)}</strong>
                <span className="num">{s.matricule}</span>
                {s.status !== 'ACTIVE' && <StatusBadge value={s.status} />}
              </Link>
            ))}
          </div>
          {page.totalElements > page.content.length && (
            <Link className="section__more" to={`/etudiants?${new URLSearchParams({ level, ...(program ? { program } : {}) })}`}>
              Voir les {page.totalElements} étudiants de cette promotion
            </Link>
          )}
        </>
      )}
    </section>
  );
}
