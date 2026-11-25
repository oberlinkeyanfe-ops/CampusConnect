import { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import { CourseMaturityList, MaturitySummary } from '../components/Maturity.jsx';
import { Alert, Card, PageHeader, Spinner } from '../components/ui.jsx';

export default function MyMaturityPage() {
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    api.get('/students/me/cmm').then(setProfile).catch((e) => setError(e.message));
  }, []);

  if (error) return <div className="page"><Alert>{error}</Alert></div>;
  if (!profile) return <div className="page"><Spinner /></div>;

  return (
    <div className="page">
      <PageHeader
        title="Ma maturité CMM"
        description="Niveau de maîtrise de vos pratiques de Génie Logiciel, cours par cours, évalué par vos enseignants."
      />
      <div className="stack">
        <Card><MaturitySummary profile={profile} /></Card>
        <Card title="Détail par cours" subtitle="Cliquez sur un cours pour voir vos scores par domaine clé.">
          <CourseMaturityList courses={profile.courses} />
        </Card>
      </div>
    </div>
  );
}
