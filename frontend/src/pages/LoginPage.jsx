import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { homePath, useAuth } from '../auth/AuthContext.jsx';
import { describeError } from '../auth/webauthn.js';
import Icon from '../components/Icon.jsx';
import Logo from '../components/Logo.jsx';
import { Alert, Button, Field } from '../components/ui.jsx';
import { PHOTOS } from '../lib/faculty.js';

function passwordError(error) {
  if (error?.status === 0) return 'Le serveur ne répond pas. Vérifiez votre connexion puis réessayez.';
  if (error?.status === 401) return 'Identifiant ou mot de passe incorrect.';
  if (error?.status === 403) return 'Ce compte n\'est pas encore activé. Ouvrez « Activer mon compte » pour choisir votre mot de passe.';
  if (error?.status >= 500) return 'Le service démarre ou est indisponible. Réessayez dans une minute.';
  return error?.message || 'La demande a échoué. Réessayez.';
}

/** Connexion, création de compte et connexion biométrique (cet appareil ou téléphone). */
export default function LoginPage() {
  const { session, expired, login, register, enrollPasskey, loginWithPasskey, passkeySupported } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const mode = 'login';
  const [form, setForm] = useState({ firstName: '', lastName: '', email: '', password: '' });
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState('');
  const [justRegistered, setJustRegistered] = useState(false);

  if (session && !justRegistered) return <Navigate to={homePath(session.role)} replace />;

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));
  const go = (s) => navigate(location.state?.from || homePath(s.role), { replace: true });

  const submit = async (e) => {
    e.preventDefault();
    setBusy('password');
    setError(null);
    try {
      if (mode === 'login') {
        go(await login(form.email.trim(), form.password));
      } else {
        await register(form.firstName.trim(), form.lastName.trim(), form.email.trim(), form.password);
        setJustRegistered(true);
      }
    } catch (err) {
      setError(passwordError(err, mode));
    } finally {
      setBusy('');
    }
  };

  const biometricLogin = async (transport) => {
    if (!form.email.trim()) {
      setError("Saisissez d'abord votre adresse institutionnelle : elle sert à retrouver vos appareils enregistrés.");
      return;
    }
    setBusy(transport);
    setError(null);
    try {
      go(await loginWithPasskey(form.email.trim(), transport));
    } catch (err) {
      setError(describeError(err, 'login'));
    } finally {
      setBusy('');
    }
  };

  const enroll = async (transport) => {
    setBusy(transport);
    setError(null);
    try {
      await enrollPasskey(transport);
      go(session);
    } catch (err) {
      setError(describeError(err, 'enroll'));
      setBusy('');
    }
  };

  return (
    <div className="login">
      <section className="login__brand login__brand--photo">
        <img src={PHOTOS.login.src} alt={PHOTOS.login.alt} />
        <Link to="/" className="login__logo" aria-label="Retour à l'accueil"><Logo light size={40} subtitle="Portail universitaire" /></Link>
        <div className="login__pitch">
          <h1>Votre espace à la Faculté des Sciences</h1>
          <p>Dossier, cours, notes et emploi du temps.</p>
        </div>
        <Link to="/" className="login__footnote">Retour à l'accueil</Link>
      </section>

      <section className="login__panel">
        <div className="login__card">
          {justRegistered ? (
            <>
              <h2>Compte créé</h2>
              <p className="muted">
                Vous pouvez activer dès maintenant la connexion par empreinte ou reconnaissance faciale.
                C'est votre appareil qui vérifie : le site ne reçoit ni empreinte ni image.
              </p>
              {error && <Alert tone="warning">{error}</Alert>}
              {passkeySupported ? (
                <div className="biometric__choices">
                  <BiometricChoice icon="qr" title="Avec mon téléphone" text="Un QR code à scanner, puis l'empreinte du téléphone."
                                   loading={busy === 'phone'} disabled={!!busy} onClick={() => enroll('phone')} />
                  <BiometricChoice icon="fingerprint" title="Avec cet appareil" text="Capteur d'empreinte, caméra ou code de cet appareil."
                                   loading={busy === 'device'} disabled={!!busy} onClick={() => enroll('device')} />
                </div>
              ) : (
                <Alert tone="info">Ce navigateur ne prend pas en charge la connexion biométrique.</Alert>
              )}
              <Button variant="secondary" className="btn--block" disabled={!!busy} onClick={() => go(session)}>
                Plus tard
              </Button>
            </>
          ) : (
            <>
              <h2>Connexion</h2>
              {expired && <Alert tone="warning">Votre session a expiré. Reconnectez-vous.</Alert>}
              {error && <Alert>{error}</Alert>}

              <form onSubmit={submit} className="stack">
                <Field label="Adresse institutionnelle ou matricule" required>
                  <input value={form.email} onChange={set('email')} required
                         autoComplete="username webauthn" placeholder="prenom@campus-connect.com" />
                </Field>
                <Field label="Mot de passe" required>
                  <div className="password-field">
                    <input type={showPassword ? 'text' : 'password'} value={form.password} onChange={set('password')}
                           required autoComplete="current-password" />
                    <button type="button" className="password-toggle" onClick={() => setShowPassword((v) => !v)}>
                      {showPassword ? 'Masquer' : 'Afficher'}
                    </button>
                  </div>
                </Field>
                <Button type="submit" className="btn--block" loading={busy === 'password'} disabled={!!busy}>
                  Se connecter
                </Button>
              </form>

              {mode === 'login' && passkeySupported && (
                <div className="login__biometric">
                  <p className="login__or"><span>ou sans mot de passe</span></p>
                  <div className="biometric__choices">
                    <BiometricChoice icon="qr" title="Avec mon téléphone" text="QR code, puis empreinte ou visage."
                                     loading={busy === 'phone'} disabled={!!busy} onClick={() => biometricLogin('phone')} />
                    <BiometricChoice icon="fingerprint" title="Avec cet appareil" text="Capteur ou caméra de cet appareil."
                                     loading={busy === 'device'} disabled={!!busy} onClick={() => biometricLogin('device')} />
                  </div>
                  <p className="small muted">
                    À activer une première fois depuis votre espace, rubrique « Connexion biométrique ».
                  </p>
                </div>
              )}

              <ul className="login__links">
                <li><Link to="/activation">Première connexion ? Activer mon compte</Link></li>
                <li><Link to="/admission">Pas encore de matricule ? Demander une admission</Link></li>
                <li><Link to="/admission/suivi">Suivre ma demande d'admission</Link></li>
              </ul>
            </>
          )}
        </div>
      </section>
    </div>
  );
}

function BiometricChoice({ icon, title, text, loading, ...props }) {
  return (
    <button type="button" className="biometric__choice" aria-busy={loading || undefined} {...props}>
      <Icon name={icon} />
      <span><strong>{loading ? 'En attente de votre appareil…' : title}</strong><small>{text}</small></span>
    </button>
  );
}
