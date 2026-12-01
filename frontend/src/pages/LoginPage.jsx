import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { homePath, useAuth } from '../auth/AuthContext.jsx';
import Icon from '../components/Icon.jsx';
import Logo from '../components/Logo.jsx';
import { Alert, Button, Field } from '../components/ui.jsx';


function getAuthErrorMessage(err, action) {
  if (err?.name === 'NotAllowedError') {
    return action === 'enroll'
      ? "Activation annulée ou expirée. Tu peux continuer sans passkey."
      : "Authentification annulée ou expirée. Réessaie.";
  }

  if (err?.name === 'SecurityError') {
    return "La configuration de sécurité de cet appareil ou de ce site empêche cette passkey.";
  }

  if (err?.name === 'NotSupportedError') {
    return "Cet appareil ou navigateur ne prend pas en charge cette méthode.";
  }

  if (err?.name === 'InvalidStateError') {
    return "Cette passkey est peut-être déjà enregistrée sur cet appareil.";
  }

  if (err?.status === 0) {
    return "Impossible de joindre CampusConnect. Vérifie ta connexion Internet.";
  }

  if (action === 'passkey-login' && err?.status === 401) {
    return "Aucune passkey valide n'est disponible pour ce compte. Connecte-toi avec ton mot de passe.";
  }

  if (action === 'password-login' && err?.status === 401) {
    return "Adresse email ou mot de passe incorrect.";
  }

  if (action === 'register' && err?.status === 409) {
    return "Cette adresse email est déjà utilisée. Connecte-toi ou utilise une autre adresse.";
  }

  if (err?.status === 400) {
    return err.message || "Les informations saisies sont invalides. Vérifie les champs.";
  }

  if (err?.status === 403) {
    return "Accès refusé. Vérifie ton compte ou reconnecte-toi.";
  }

  if (err?.status === 404) {
    return "Le service demandé est introuvable. Contacte l'administrateur si le problème persiste.";
  }

  if (err?.status >= 500) {
    return "Le serveur rencontre un problème. Réessaie dans quelques instants.";
  }

  return err?.message || "Une erreur inattendue est survenue. Réessaie.";
}

export default function LoginPage() {
  const { session, expired, login, register, enrollPasskey, loginWithPasskey, passkeySupported } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [mode, setMode] = useState('login');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);
  const [registrationOffer, setRegistrationOffer] = useState(false);

  if (session && !registrationOffer) return <Navigate to={homePath(session.role)} replace />;

  const go = (s) => navigate(location.state?.from || homePath(s.role), { replace: true });

  const submit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);

    try {
      const result = mode === 'login'
        ? await login(email.trim(), password)
        : await register(firstName.trim(), lastName.trim(), email.trim(), password);

      if (mode === 'register') {
        setRegistrationOffer(true);
      } else {
        go(result);
      }
      setLoading(false);
    } catch (err) {
      setError(getAuthErrorMessage(
        err,
        mode === 'login' ? 'password-login' : 'register'
      ));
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
          {error && <Alert title="Problème détecté">{error}</Alert>}

          <form onSubmit={submit} className="stack" style={{ display: registrationOffer ? "none" : undefined }}>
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
              <div className="password-field">
                <input
                  type={showPassword ? 'text' : 'password'}
                  autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                  minLength={mode === 'register' ? 8 : undefined}
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <button
                  type="button"
                  className="password-toggle"
                  onClick={() => setShowPassword((visible) => !visible)}
                  aria-label={showPassword ? 'Masquer le mot de passe' : 'Afficher le mot de passe'}
                  aria-pressed={showPassword}
                >
                  <Icon name={showPassword ? 'eyeOff' : 'eye'} size={19} />
                </button>
              </div>
              {mode === 'register' && <small>8 caractères minimum.</small>}
            </Field>

            <Button type="submit" loading={loading} className="btn--block">
              {mode === 'login' ? 'Se connecter' : 'Créer mon compte'}
            </Button>
          </form>

          {mode === 'login' && !registrationOffer && (
            <button
              type="button"
              className="btn btn--block"
              style={{ marginTop: 12 }}
              disabled={loading || !passkeySupported || !email.trim()}
              onClick={async () => {
                setLoading(true);
                setError(null);
                try {
                  const result = await loginWithPasskey(email.trim());
                  go(result);
                } catch (err) {
                  setError(getAuthErrorMessage(err, 'passkey-login'));
                  setLoading(false);
                }
              }}
            >
              <Icon name="fingerprint" /> Se connecter avec une passkey
            </button>
          )}

          {registrationOffer && (
            <div className="stack" style={{ marginTop: 20 }}>
              <h3>Votre compte est créé !</h3>
              <p className="muted">
                Voulez-vous activer la connexion biométrique sur cet appareil ?
                Vous pourrez ensuite utiliser votre empreinte ou la reconnaissance faciale
                si votre appareil les prend en charge.
              </p>
              {passkeySupported ? (
                <Button
                  type="button"
                  className="btn--block"
                  loading={loading}
                  onClick={async () => {
                    setLoading(true);
                    setError(null);
                    try {
                      await enrollPasskey();
                      go(session);
                    } catch (err) {
                      setError(getAuthErrorMessage(err, 'enroll'));
                      setLoading(false);
                    }
                  }}
                >
                  <Icon name="fingerprint" /> Activer la biométrie
                </Button>
              ) : (
                <Alert tone="warning">
                  Cet appareil ou ce navigateur ne prend pas en charge les passkeys.
                </Alert>
              )}
              <Button
                type="button"
                className="btn--block"
                disabled={loading}
                onClick={() => go(session)}
              >
                Plus tard, continuer sans biométrie
              </Button>
              <small className="muted">
                La biométrie est vérifiée par votre appareil. CampusConnect ne reçoit
                ni votre empreinte ni votre visage.
              </small>
            </div>
          )}

          <div style={{ textAlign: "center", marginTop: 20, display: registrationOffer ? "none" : undefined }}>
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
