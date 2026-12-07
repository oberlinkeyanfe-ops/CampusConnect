import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Logo from '../components/Logo.jsx';

/** Auteurs, licences et sources de chaque photographie affichée sur le site. */
export default function CreditsPage() {
  const [credits, setCredits] = useState([]);

  useEffect(() => {
    fetch('/photos/credits.json').then((r) => r.json()).then(setCredits).catch(() => setCredits([]));
  }, []);

  return (
    <div className="site">
      <header className="site-header site-header--solid">
        <Link to="/" className="site-header__brand" aria-label="Accueil"><Logo size={38} light subtitle="Faculté des Sciences" /></Link>
        <Link to="/" className="site-cta">Retour à l'accueil</Link>
      </header>
      <main className="site-section">
        <div className="site-wrap site-wrap--narrow">
          <div className="site-head"><h2>Crédits photographiques</h2></div>
          <p className="site-lead">
            Les photographies sous licence Creative Commons proviennent de Wikimedia Commons et sont
            réutilisées avec mention de l'auteur, sous la même licence.
          </p>
          <ul className="site-credits">
            {credits.map((credit) => (
              <li key={credit.file}>
                <img src={`/photos/${credit.file}`} alt="" loading="lazy" />
                <div>
                  <strong>{credit.title}</strong>
                  <span>{credit.author}</span>
                  <span>
                    {credit.licenseUrl ? <a href={credit.licenseUrl} rel="noreferrer">{credit.license}</a> : credit.license}
                    {credit.source && <> · <a href={credit.source} rel="noreferrer">Fichier d'origine</a></>}
                  </span>
                  <span className="muted">{credit.changes}</span>
                </div>
              </li>
            ))}
          </ul>
        </div>
      </main>
    </div>
  );
}
