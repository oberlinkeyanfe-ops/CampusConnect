import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, query } from '../api/client.js';
import CohortBrowser from '../components/CohortBrowser.jsx';
import Hero from '../components/Hero.jsx';
import StudentSearch from '../components/StudentSearch.jsx';
import { Avatar, Button, StatusBadge } from '../components/ui.jsx';
import { fullName, initials, levelLabel, today } from '../lib/format.js';

export default function AdminHomePage() {
  const navigate = useNavigate();
  const [stats, setStats] = useState(null);
  const [watch, setWatch] = useState([]);

  useEffect(() => {
    api.get('/students/stats').then(setStats).catch(() => {});
    api.get(`/students${query({ status: 'SUSPENDED', size: 5 })}`).then((p) => setWatch(p.content)).catch(() => {});
  }, []);

  const count = (levels) => (stats ? levels.reduce((sum, l) => sum + (stats.byLevel[l] ?? 0), 0) : '…');

  return (
    <>
      <Hero eyebrow={today()} title="Service de la scolarité">
        <p>Inscrivez, retrouvez et tenez à jour les dossiers des étudiants. Un matricule complet ouvre directement le dossier.</p>
        <StudentSearch large />
        <div className="hero__actions">
          <Button variant="light" icon="plus" onClick={() => navigate('/etudiants/nouveau')}>Inscrire un étudiant</Button>
          <Link to="/etudiants" className="hero__link">Tous les dossiers</Link>
        </div>
      </Hero>

      <div className="container">
        <div className="figures">
          <div><strong>{stats?.total ?? '…'}</strong><span>étudiants inscrits</span></div>
          <div><strong>{count(['L1', 'L2', 'L3'])}</strong><span>en Licence</span></div>
          <div><strong>{count(['M1', 'M2'])}</strong><span>en Master</span></div>
          <div><strong>{count(['D'])}</strong><span>en Doctorat</span></div>
        </div>
      </div>

      <div className="container layout-split">
        <CohortBrowser />
        <aside className="stack-lg">
          <section className="panel panel--soft">
            <h3>Dossiers à suivre</h3>
            {watch.length === 0 ? (
              <p className="muted small">Aucun dossier suspendu pour le moment.</p>
            ) : (
              <ul className="watch">
                {watch.map((s) => (
                  <li key={s.id}>
                    <Link to={`/etudiants/${s.id}`}>
                      <Avatar text={initials(s)} size={32} />
                      <span className="watch__who"><strong>{fullName(s)}</strong><span>{s.matricule} · {levelLabel(s.level)}</span></span>
                      <StatusBadge value={s.status} />
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </aside>
      </div>
    </>
  );
}
