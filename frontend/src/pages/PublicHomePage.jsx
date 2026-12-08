import { Link } from 'react-router-dom';
import { homePath, useAuth } from '../auth/AuthContext.jsx';
import Logo from '../components/Logo.jsx';
import {
  ADMISSION_DOCUMENTS, ADMISSION_STEPS, CYCLES, DEPARTMENTS, FAQ, PHOTOS, SOURCES, SPACES,
  STAFF_BY_RANK, STAFF_TOTAL
} from '../lib/faculty.js';

const SECTIONS = [
  { id: 'formations', label: 'Formations' },
  { id: 'admission', label: 'Admission' },
  { id: 'enseignants', label: 'Enseignants' },
  { id: 'espaces', label: 'Espaces' },
  { id: 'campus', label: 'Campus' },
  { id: 'aide', label: 'Aide' }
];

const Arrow = () => (
  <svg className="site-arrow" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" aria-hidden="true">
    <path d="M4 12h15M13 6l6 6-6 6" />
  </svg>
);

/** Page publique : la Faculté des Sciences présentée avant toute connexion. */
export default function PublicHomePage() {
  const { session } = useAuth();
  const space = session ? homePath(session.role) : '/connexion';
  const largestRank = Math.max(...STAFF_BY_RANK.map((r) => r.count));

  const tiles = [
    { label: 'Futurs étudiants', href: '#admission', photo: PHOTOS.tiles.future },
    { label: 'Étudiants', to: space, photo: PHOTOS.tiles.students },
    { label: 'Enseignants', href: '#enseignants', photo: PHOTOS.tiles.teachers },
    { label: 'Vie de campus', href: '#campus', photo: PHOTOS.tiles.campus }
  ];

  return (
    <div className="site">
      <p className="site-notice">
        Projet académique INF4057, site de démonstration non officiel.
        Site de la faculté : <a href={SOURCES.faculty.url} rel="noreferrer">{SOURCES.faculty.label}</a>
      </p>

      <section className="site-hero">
        <img className="site-hero__photo" src={PHOTOS.hero.src} alt={PHOTOS.hero.alt} fetchpriority="high" />
        <header className="site-header">
          <Link to="/" className="site-header__brand" aria-label="CampusConnect, accueil">
            <Logo size={38} light subtitle="Faculté des Sciences" />
          </Link>
          <nav className="site-nav" aria-label="Rubriques">
            {SECTIONS.map((s) => <a key={s.id} href={`#${s.id}`}>{s.label}</a>)}
          </nav>
          <Link to={space} className="site-cta">{session ? 'Mon espace' : 'Se connecter'}</Link>
        </header>

        <div className="site-hero__bottom">
          <h1>La faculté où l'on apprend les sciences, de la licence au doctorat.</h1>
          <Link to="/admission" className="site-hero__box">
            <strong>Admission</strong>
            <span>Pas encore de matricule ? Déposez votre demande en ligne, la scolarité vous répond.</span>
            <em><Arrow /> Demander une admission</em>
          </Link>
        </div>
      </section>

      <main>
        <nav className="site-tiles" aria-label="Accès par profil">
          {tiles.map((tile) => {
            const body = (
              <>
                <span className="site-mark">{tile.label}</span>
                <img src={tile.photo.src} alt={tile.photo.alt} />
              </>
            );
            return tile.to
              ? <Link key={tile.label} to={tile.to}>{body}</Link>
              : <a key={tile.label} href={tile.href}>{body}</a>;
          })}
        </nav>

        <section id="espaces" className="site-band">
          <div className="site-wrap">
            <div className="site-band__card">
              <div>
                <h2>Trois espaces, un seul compte</h2>
                <p>Dossier, cours, notes et emploi du temps : chacun retrouve ce qui le concerne.</p>
                <Link to={space} className="site-link"><Arrow /> {session ? 'Ouvrir mon espace' : 'Se connecter ou créer un compte'}</Link>
              </div>
              <div className="site-band__spaces">
                {SPACES.map((item) => (
                  <article key={item.role}>
                    <h3 className="site-mark">{item.role}</h3>
                    <ul>{item.lines.map((line) => <li key={line}>{line}</li>)}</ul>
                  </article>
                ))}
              </div>
            </div>
          </div>
        </section>

        <section id="formations" className="site-section site-section--grey">
          <div className="site-wrap">
            <div className="site-head">
              <h2>Formations</h2>
              <a className="site-outline" href={SOURCES.faculty.url} rel="noreferrer"><Arrow /> Site officiel de la faculté</a>
            </div>
            <div className="site-columns">
              {CYCLES.map((cycle, index) => (
                <article key={cycle.title}>
                  <header><h3>{index + 1}<sup>{index === 0 ? 'er' : 'e'}</sup> cycle</h3><span>{cycle.length}</span></header>
                  <p className="site-columns__title">{cycle.title}</p>
                  <p>{cycle.text}</p>
                </article>
              ))}
            </div>

            <div className="site-head site-head--sub"><h3>Les dix départements</h3></div>
            <ul className="site-rows">
              {DEPARTMENTS.map((d) => (
                <li key={d.code}>
                  <strong>{d.name}</strong>
                  {d.selective && <em>Admission sélective</em>}
                  <span>{d.staff} enseignants</span>
                </li>
              ))}
            </ul>
          </div>
        </section>

        <section id="admission" className="site-section">
          <div className="site-wrap">
            <div className="site-head">
              <h2>Admission</h2>
              <span className="site-head__actions">
                <Link className="site-outline" to="/admission/suivi"><Arrow /> Suivre ma demande</Link>
                <Link className="site-outline site-outline--solid" to="/admission"><Arrow /> Demander une admission</Link>
              </span>
            </div>
            <p className="site-lead">
              Première année : baccalauréat, GCE A-Level ou diplôme admis en équivalence.
              Master : une licence.
            </p>
            <div className="site-admission">
              <ol className="site-steps">
                {ADMISSION_STEPS.map((step) => (
                  <li key={step.title}><strong>{step.title}</strong><span>{step.text}</span></li>
                ))}
              </ol>
              <aside className="site-docs">
                <img src={PHOTOS.admission.src} alt={PHOTOS.admission.alt} loading="lazy" />
                <h3 className="site-mark">Pièces à présenter à la scolarité</h3>
                <ul>{ADMISSION_DOCUMENTS.map((doc) => <li key={doc}>{doc}</li>)}</ul>
                <p className="site-note">
                  Les brevets de technicien ne sont pas recevables. Dates, montants et liste exacte des pièces
                  sont fixés chaque année par communiqué du Recteur : voir <a href={SOURCES.university.url} rel="noreferrer">{SOURCES.university.label}</a> et <a href={SOURCES.faculty.url} rel="noreferrer">{SOURCES.faculty.label}</a>.
                </p>
              </aside>
            </div>
          </div>
        </section>

        <section id="enseignants" className="site-section site-section--dark">
          <div className="site-wrap">
            <div className="site-head">
              <h2>Enseignants</h2>
              <a className="site-outline" href={SOURCES.faculty.url} rel="noreferrer"><Arrow /> Liste officielle</a>
            </div>
            <div className="site-teachers">
              <p className="site-big"><strong>{STAFF_TOTAL}</strong> enseignants permanents dans dix départements</p>
              <div className="site-ranks">
                {STAFF_BY_RANK.map((rank) => (
                  <div key={rank.label}>
                    <span className="site-mark">{rank.label}</span>
                    <span className="site-ranks__track"><i style={{ width: `${(rank.count / largestRank) * 100}%` }} /></span>
                    <strong>{rank.count}</strong>
                  </div>
                ))}
                <p className="site-note">{SOURCES.staffList}.</p>
              </div>
            </div>
          </div>
        </section>

        <section id="campus" className="site-section site-section--grey">
          <div className="site-wrap">
            <div className="site-head"><h2>Campus de Ngoa-Ekellé</h2></div>
            <ul className="site-gallery">
              {PHOTOS.campus.map((photo) => (
                <li key={photo.src}>
                  <img src={photo.src} alt={photo.alt} loading="lazy" />
                  <span className="site-mark">{photo.caption}</span>
                </li>
              ))}
            </ul>
          </div>
        </section>

        <section id="aide" className="site-section">
          <div className="site-wrap site-help">
            <div>
              <div className="site-head"><h2>Aide</h2></div>
              <div className="site-faq">
                {FAQ.map((item) => (
                  <details key={item.q}><summary>{item.q}</summary><p>{item.a}</p></details>
                ))}
              </div>
            </div>
            <aside className="site-contact">
              <h3 className="site-mark">Contacts officiels de la faculté</h3>
              <dl>
                <div><dt>Scolarité</dt><dd><a href="mailto:scolarite@facsciences.uy1.cm">scolarite@facsciences.uy1.cm</a></dd></div>
                <div><dt>Téléphone</dt><dd>(+237) 222 23 44 96</dd></div>
                <div><dt>Adresse</dt><dd>BP 812, Yaoundé, Cameroun</dd></div>
                <div><dt>Site</dt><dd><a href={SOURCES.faculty.url} rel="noreferrer">{SOURCES.faculty.label}</a></dd></div>
              </dl>
              <p className="site-note">Pour une question sur cette application, adressez-vous à l'équipe du projet.</p>
            </aside>
          </div>
        </section>
      </main>

      <footer className="site-footer">
        <div className="site-wrap site-footer__inner">
          <div>
            <Logo size={32} light subtitle="Faculté des Sciences" />
            <p>
              CampusConnect est un projet étudiant du cours INF4057 (Génie logiciel, Master 1).
              Il n'émane ni de la Faculté des Sciences ni de l'Université de Yaoundé I.
            </p>
          </div>
          <nav aria-label="Liens de pied de page">
            <Link to="/credits">Crédits photographiques</Link>
            <a href={SOURCES.faculty.url} rel="noreferrer">Site officiel de la faculté</a>
            <a href={SOURCES.university.url} rel="noreferrer">Université de Yaoundé I</a>
            <Link to="/connexion">Connexion</Link>
          </nav>
        </div>
      </footer>
    </div>
  );
}
