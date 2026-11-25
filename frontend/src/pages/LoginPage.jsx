import { useEffect, useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api/client.js';
import { homePath, useAuth } from '../auth/AuthContext.jsx';
import Icon from '../components/Icon.jsx';
import Logo from '../components/Logo.jsx';
import { Alert, Avatar, Button, Field } from '../components/ui.jsx';
import { ROLES } from '../lib/format.js';

export default function LoginPage() {
  const { session, expired, login, demoLogin } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);
  const [accounts, setAccounts] = useState([]);
  const [pending, setPending] = useState(null);

  useEffect(() => {
    api.get('/demo/accounts', { auth: false }).then(setAccounts).catch(() => setAccounts([]));
  }, []);

  if (session) return <Navigate to={homePath(session.role)} replace />;

  const go = (s) => navigate(location.state?.from || homePath(s.role), { replace: true });

  const submit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      go(await login(email.trim(), password));
    } catch (err) {
      if (err.status === 401) setError('Adresse email ou mot de passe incorrect.');
      else if ([0, 404, 502, 503, 504].includes(err.status)) {
        setError("Le service d'authentification n'est pas encore joignable. Utilisez l'accès de démonstration en attendant son intégration.");
      } else setError(err.message);
      setLoading(false);
    }
  };

  const chooseDemo = async (account) => {
    setPending(account.userId);
    setError(null);
    try {
      go(await demoLogin(account.userId));
    } catch (err) {
      setError(err.message);
      setPending(null);
    }
  };

  return (
    <div className="login">
      <section className="login__brand">
        <Logo light size={44} />
        <div className="login__pitch">
          <h1>Le parcours de chaque étudiant, en un seul endroit.</h1>
          <p>Profils et matricules, suivi de la maturité des compétences en Génie Logiciel selon le modèle CMM, et profil public partageable par QR code.</p>
          <ul>
            <li><Icon name="students" /> Gestion des dossiers étudiants</li>
            <li><Icon name="maturity" /> Évaluation CMM par cours</li>
            <li><Icon name="qr" /> Profil public par QR code</li>
          </ul>
        </div>
        <span className="login__footnote">Université de Yaoundé I · INF4057</span>
      </section>

      <section className="login__panel">
        <div className="login__card">
          <h2>Connexion</h2>
          <p className="muted">Accédez à votre espace avec votre compte universitaire.</p>
          {expired && <Alert tone="warning">Votre session a expiré. Reconnectez-vous.</Alert>}
          {error && <Alert>{error}</Alert>}

          <form onSubmit={submit} className="stack">
            <Field label="Adresse email">
              <input type="email" autoComplete="username" required value={email} onChange={(e) => setEmail(e.target.value)} />
            </Field>
            <Field label="Mot de passe">
              <input type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
            </Field>
            <Button type="submit" loading={loading} className="btn--block">Se connecter</Button>
          </form>

          {accounts.length > 0 && (
            <div className="demo">
              <div className="demo__title">
                <span>Accès de démonstration</span>
                <small>en attendant l'Auth Service</small>
              </div>
              <ul className="demo__list">
                {accounts.map((a) => (
                  <li key={a.userId}>
                    <button className="demo__account" onClick={() => chooseDemo(a)} disabled={pending !== null}>
                      <Avatar text={a.displayName.split(' ').map((p) => p[0]).slice(0, 2).join('').toUpperCase()} size={34} />
                      <span className="demo__who">
                        <strong>{a.displayName}</strong>
                        <span>{ROLES[a.role]} · {a.detail}</span>
                      </span>
                      {pending === a.userId ? <span className="spinner spinner--sm" /> : <Icon name="next" />}
                    </button>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
