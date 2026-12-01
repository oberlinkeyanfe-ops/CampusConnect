import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { homePath, useAuth } from '../auth/AuthContext.jsx';
import Icon from '../components/Icon.jsx';
import Logo from '../components/Logo.jsx';
import { Alert, Button, Field } from '../components/ui.jsx';

export default function LoginPage() {
  const { session, expired, login, register } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [mode, setMode] = useState('login');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  if (session) return <Navigate to={homePath(session.role)} replace />;

  const go = (s) => navigate(location.state?.from || homePath(s.role), { replace: true });

  const submit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);

    try {
      const result = mode === 'login'
        ? await login(email.trim(), password)
        : await register(firstName.trim(), lastName.trim(), email.trim(), password);

      go(result);
    } catch (err) {
      if (err.status === 401) {
        setError('Adresse email ou mot de passe incorrect.');
      } else if (err.status === 409) {
        setError('Cette adresse email est déjà utilisée.');
      } else if (err.status === 400) {
        setError(err.message || 'Vérifiez les informations saisies.');
      } else if ([0, 404, 502, 503, 504].includes(err.status)) {
        setError("Le service est momentanément indisponible. Réessayez.");
      } else {
        setError(err.message || 'Une erreur est survenue.');
      }
      setLoading(false);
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
          <h2>{mode === 'login' ? 'Connexion' : 'Créer un compte'}</h2>
          <p className="muted">
            {mode === 'login'
              ? 'Accédez à votre espace avec votre compte universitaire.'
              : 'Inscrivez-vous pour accéder à CampusConnect.'}
          </p>

          {expired && <Alert tone="warning">Votre session a expiré. Reconnectez-vous.</Alert>}
          {error && <Alert>{error}</Alert>}

          <form onSubmit={submit} className="stack">
            {mode === 'register' && (
              <>
                <Field label="Prénom">
                  <input autoComplete="given-name" required value={firstName} onChange={(e) => setFirstName(e.target.value)} />
                </Field>
                <Field label="Nom">
                  <input autoComplete="family-name" required value={lastName} onChange={(e) => setLastName(e.target.value)} />
                </Field>
              </>
            )}

            <Field label="Adresse email">
              <input type="email" autoComplete="username" required value={email} onChange={(e) => setEmail(e.target.value)} />
            </Field>

            <Field label="Mot de passe">
              <input
                type="password"
                autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                minLength={mode === 'register' ? 8 : undefined}
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
              {mode === 'register' && <small>8 caractères minimum.</small>}
            </Field>

            <Button type="submit" loading={loading} className="btn--block">
              {mode === 'login' ? 'Se connecter' : 'Créer mon compte'}
            </Button>
          </form>

          <div style={{ textAlign: 'center', marginTop: 20 }}>
            <button
              type="button"
              className="btn btn--ghost"
              onClick={() => {
                setMode(mode === 'login' ? 'register' : 'login');
                setError(null);
              }}
            >
              {mode === 'login'
                ? 'Pas de compte ? Créer un compte'
                : 'Déjà un compte ? Se connecter'}
            </button>
          </div>
        </div>
      </section>
    </div>
  );
}
