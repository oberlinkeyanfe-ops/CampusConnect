import { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import { MaturityBadge } from '../components/Maturity.jsx';
import { Alert, Card, PageHeader, Spinner } from '../components/ui.jsx';

export default function CmmModelPage() {
  const [model, setModel] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    api.get('/students/cmm/model').then(setModel).catch((e) => setError(e.message));
  }, []);

  if (error) return <div className="page"><Alert>{error}</Alert></div>;
  if (!model) return <div className="page"><Spinner /></div>;

  return (
    <div className="page">
      <PageHeader
        title="Référentiel CMM"
        description={`Modèle de maturité des compétences (Capability Maturity Model) appliqué aux cours de Génie Logiciel. Un domaine clé est satisfait à partir de ${model.satisfactionThreshold}/100 ; un niveau n'est atteint que si tous ses domaines et ceux des niveaux inférieurs sont satisfaits.`}
      />
      <div className="levels">
        {model.levels.map((level) => (
          <Card key={level.code} className="level-card">
            <div className="level-card__head">
              <MaturityBadge level={level.rank} />
            </div>
            <p className="muted">{level.description}</p>
            {level.keyProcessAreas.length > 0 ? (
              <ul className="kpa-list">
                {level.keyProcessAreas.map((k) => (
                  <li key={k.code}><strong>{k.title}</strong><span>{k.description}</span></li>
                ))}
              </ul>
            ) : <p className="small muted">Niveau de départ : aucune pratique exigée.</p>}
          </Card>
        ))}
      </div>
      <Card title="Cours évalués">
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Code</th><th>Intitulé</th><th>Contenu</th></tr></thead>
            <tbody>
              {[...model.courses].sort((a, b) => (a.code === 'INF4057' ? -1 : b.code === 'INF4057' ? 1 : a.code.localeCompare(b.code))).map((c) => (
                <tr key={c.code}><td className="num">{c.code}</td><td><strong>{c.title}</strong></td><td className="muted">{c.description}</td></tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
    </div>
  );
}
