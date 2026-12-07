import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { api } from '../api/client.js';
import Logo from '../components/Logo.jsx';
import { CourseMaturityList, MaturityBadge, MaturitySummary } from '../components/Maturity.jsx';
import { Skills, Timeline } from '../components/Portfolio.jsx';
import StudentPhoto from '../components/StudentPhoto.jsx';
import { Alert, Avatar, Spinner } from '../components/ui.jsx';
import { initials, levelLabel } from '../lib/format.js';

/** Page ouverte par le scan du QR code : profil de competences public, sans donnees personnelles. */
export default function PublicProfilePage() {
  const { token } = useParams();
  const [profile, setProfile] = useState(null);
  const [portfolio, setPortfolio] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    api.get(`/students/public/cmm/${token}`, { auth: false })
      .then(setProfile)
      .catch((e) => setError(e.status === 404 || e.status === 400 ? 'Ce QR code ne correspond à aucun profil actif.' : e.message));
    api.get(`/students/public/portfolio/${token}`, { auth: false }).then(setPortfolio).catch(() => {});
  }, [token]);

  return (
    <div className="public">
      <header className="public__header"><Logo size={32} subtitle="Profil de compétences" /></header>
      {error && <div className="container"><Alert>{error}</Alert></div>}
      {!profile && !error && <Spinner />}
      {profile && (
        <>
          <section className="public__cover">
            <div className="container public__identity">
              <StudentPhoto student={profile.student} publicToken={token} width={92} />
              <div>
                <span className="verified">Profil CampusConnect, site de démonstration</span>
                <h1>{profile.student.firstName} {profile.student.lastName}</h1>
                {portfolio?.headline && <p className="public__headline">{portfolio.headline}</p>}
                <p className="public__meta">
                  <span className="mono">{profile.student.matricule}</span>
                  <span>{levelLabel(profile.student.level)}</span>
                  {profile.student.program && <span>{profile.student.program}</span>}
                </p>
              </div>
              <div className="public__level">
                <span className="public__level-label">Maturité globale</span>
                <MaturityBadge level={profile.overallLevel} />
              </div>
            </div>
          </section>

          <div className="container layout-split">
            <div className="stack-lg">
              {portfolio && (portfolio.bio || portfolio.skills.length > 0) && (
                <section className="panel">
                  <h3 className="panel__heading">À propos</h3>
                  {portfolio.bio && <p className="presentation__bio">{portfolio.bio}</p>}
                  <Skills skills={portfolio.skills} />
                </section>
              )}
              <section className="panel">
                <h3 className="panel__heading">Maturité par cours de Génie Logiciel</h3>
                <CourseMaturityList courses={profile.courses} />
              </section>
            </div>
            <div className="stack-lg">
              <section className="panel panel--soft"><MaturitySummary profile={profile} vertical /></section>
              {portfolio && portfolio.experiences.length > 0 && (
                <section className="panel">
                  <h3 className="panel__heading">Parcours</h3>
                  <Timeline experiences={portfolio.experiences} />
                </section>
              )}
            </div>
          </div>
        </>
      )}
      <footer className="footer"><span>CampusConnect, projet académique INF4057. Site non officiel.</span></footer>
    </div>
  );
}
