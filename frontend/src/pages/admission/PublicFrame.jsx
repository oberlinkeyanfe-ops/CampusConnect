import { Link } from 'react-router-dom';
import Logo from '../../components/Logo.jsx';

/** Cadre des pages ouvertes aux candidats : en-tête du site public, contenu centré. */
export default function PublicFrame({ title, lead, children, wide = false }) {
  return (
    <div className="site">
      <header className="site-header site-header--solid">
        <Link to="/" className="site-header__brand" aria-label="Accueil"><Logo size={38} light subtitle="Faculté des Sciences" /></Link>
        <nav className="site-nav" aria-label="Admission">
          <Link to="/admission">Demande d'admission</Link>
          <Link to="/admission/suivi">Suivre ma demande</Link>
          <Link to="/activation">Activer mon compte</Link>
        </nav>
        <Link to="/connexion" className="site-cta">Se connecter</Link>
      </header>
      <main className="site-section site-section--grey site-form-page">
        <div className={`site-wrap ${wide ? 'site-wrap--form-wide' : 'site-wrap--form'}`}>
          <div className="site-head"><h2>{title}</h2></div>
          {lead && <p className="site-lead">{lead}</p>}
          {children}
        </div>
      </main>
    </div>
  );
}
