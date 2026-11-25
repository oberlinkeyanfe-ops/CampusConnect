import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import CohortBrowser from '../components/CohortBrowser.jsx';
import Hero from '../components/Hero.jsx';
import StudentSearch from '../components/StudentSearch.jsx';
import { greeting, today } from '../lib/format.js';

export default function LecturerHomePage() {
  const { session } = useAuth();
  return (
    <>
      <Hero eyebrow={today()} title={`${greeting()}, ${session.name}`}>
        <p>Retrouvez un étudiant par son nom ou son matricule pour consulter son profil et évaluer sa maturité dans vos cours.</p>
        <StudentSearch large />
      </Hero>

      <div className="container layout-split">
        <CohortBrowser title="Vos promotions" />
        <aside className="stack-lg">
          <section className="panel panel--soft">
            <h3>Évaluer selon le CMM</h3>
            <ol className="steps">
              <li>Ouvrez le profil de l'étudiant.</li>
              <li>Dans l'onglet <em>Maturité CMM</em>, choisissez votre cours.</li>
              <li>Notez chaque domaine clé sur 100 : le niveau se calcule seul.</li>
            </ol>
            <Link to="/referentiel-cmm" className="section__more">Consulter le référentiel</Link>
          </section>
        </aside>
      </div>
    </>
  );
}
