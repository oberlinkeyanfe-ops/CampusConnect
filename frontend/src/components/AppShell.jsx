import { useEffect, useRef, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { admissions } from '../api/admissions.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { ROLES } from '../lib/format.js';
import Icon from './Icon.jsx';
import Logo from './Logo.jsx';
import StudentSearch from './StudentSearch.jsx';
import { Avatar } from './ui.jsx';

const NAV = {
  ADMIN: [
    { to: '/scolarite', label: 'Accueil' },
    { to: '/admissions', label: 'Admissions', badge: true },
    { to: '/etudiants', label: 'Dossiers étudiants' },
    { to: '/cours', label: 'Cours' },
    { to: '/emploi-du-temps', label: 'Emploi du temps' },
    { to: '/comptes', label: 'Comptes' },
    { to: '/referentiel-cmm', label: 'Référentiel CMM' }
  ],
  LECTURER: [
    { to: '/enseignant', label: 'Accueil' },
    { to: '/mes-cours', label: 'Mes cours' },
    { to: '/emploi-du-temps', label: 'Emploi du temps' },
    { to: '/etudiants', label: 'Étudiants' },
    { to: '/referentiel-cmm', label: 'Référentiel CMM' }
  ],
  STUDENT: [
    { to: '/mon-espace', label: 'Mon espace' },
    { to: '/cours', label: 'Cours' },
    { to: '/mes-inscriptions', label: 'Mes inscriptions' },
    { to: '/emploi-du-temps', label: 'Emploi du temps' },
    { to: '/ma-maturite', label: 'Ma maturité' },
    { to: '/referentiel-cmm', label: 'Référentiel CMM' }
  ]
};

const homeOf = { ADMIN: '/scolarite', LECTURER: '/enseignant', STUDENT: '/mon-espace' };

export default function AppShell() {
  const { session, isStaff, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [menu, setMenu] = useState(false);
  const menuRef = useRef(null);
  const [pending, setPending] = useState(0);

  // Nouvelles demandes d'admission : relevé à l'arrivée, toutes les minutes, et après chaque décision.
  useEffect(() => {
    if (session.role !== 'ADMIN') return undefined;
    const refresh = () => admissions.pendingCount().then(setPending).catch(() => {});
    refresh();
    const timer = setInterval(refresh, 60000);
    window.addEventListener('admissions-changed', refresh);
    return () => { clearInterval(timer); window.removeEventListener('admissions-changed', refresh); };
  }, [session.role]);
  const initials = (session.name || session.email || '?')
    .split(/[\s.@]+/).filter(Boolean).slice(0, 2).map((p) => p[0].toUpperCase()).join('');
  const isHome = ['/scolarite', '/enseignant'].includes(location.pathname);

  useEffect(() => {
    const close = (e) => menuRef.current && !menuRef.current.contains(e.target) && setMenu(false);
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, []);

  useEffect(() => { window.scrollTo(0, 0); setMenu(false); }, [location.pathname]);

  return (
    <div className="app">
      <header className="topbar">
        <div className="topbar__inner">
          <NavLink to={homeOf[session.role] ?? "/"} className="topbar__brand" aria-label="Accueil"><Logo size={34} /></NavLink>
          <nav className="topbar__nav" aria-label="Navigation principale">
            {NAV[session.role]?.map((item) => (
              <NavLink key={item.to} to={item.to} className={({ isActive }) => `topnav ${isActive ? 'is-active' : ''}`}>
                {item.label}
                {item.badge && pending > 0 && <span className="topnav__badge" aria-label={`${pending} à traiter`}>{pending}</span>}
              </NavLink>
            ))}
          </nav>
          <div className="topbar__right">
            {isStaff && !isHome && <div className="topbar__search"><StudentSearch placeholder="Rechercher : nom ou matricule" /></div>}
            <div className="usermenu" ref={menuRef}>
              <button className="usermenu__button" onClick={() => setMenu(!menu)} aria-expanded={menu}>
                <Avatar text={initials} size={34} />
                <span className="usermenu__name">
                  <strong>{session.name}</strong>
                  <span>{ROLES[session.role] ?? session.role}</span>
                </span>
              </button>
              {menu && (
                <div className="usermenu__panel">
                  <div className="usermenu__head">
                    <strong>{session.name}</strong>
                    <span>{session.email}</span>
                  </div>
                  <button onClick={() => { logout(); navigate('/connexion'); }}>
                    <Icon name="logout" size={16} /> Se déconnecter
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>
      </header>
      <main className="main">
        <Outlet />
      </main>
      <footer className="footer">
        <span>CampusConnect · Service Étudiant</span>
        <span>Projet académique INF4057, site non officiel</span>
      </footer>
    </div>
  );
}
