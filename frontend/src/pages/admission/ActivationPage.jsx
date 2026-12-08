import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { homePath, useAuth } from '../../auth/AuthContext.jsx';
import { Alert, Button, Field } from '../../components/ui.jsx';
import PublicFrame from './PublicFrame.jsx';

function message(error) {
  if (error?.status === 0) return 'Le serveur ne répond pas. Vérifiez votre connexion puis réessayez.';
  if (error?.status === 423) return 'Trop d\'essais. Demandez un nouveau code à la scolarité.';
  if (error?.status === 401) return 'Identifiant ou code incorrect, ou compte déjà activé. Si votre admission vient d\'être prononcée, réessayez dans une minute.';
  if (error?.status >= 500) return 'Le service démarre ou est indisponible. Réessayez dans une minute.';
  return error?.message || 'L\'activation a échoué. Réessayez.';
}

/** Première connexion : le titulaire choisit son mot de passe à l'aide de son code d'activation. */
export default function ActivationPage() {
  const { activate } = useAuth();
  const navigate = useNavigate();
  const { state } = useLocation();
  const [form, setForm] = useState({ identifier: state?.identifier ?? '', code: state?.code ?? '', password: '', confirm: '' });
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);
  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    if (form.password !== form.confirm) {
      setError('Les deux mots de passe ne sont pas identiques.');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const session = await activate(form.identifier.trim(), form.code.trim(), form.password);
      navigate(homePath(session.role), { replace: true });
    } catch (err) {
      setError(message(err));
      setSaving(false);
    }
  };

  return (
    <PublicFrame title="Activer mon compte"
                 lead="À faire une seule fois. Vous vous connecterez ensuite avec votre adresse institutionnelle ou votre matricule, et ce mot de passe.">
      <form className="site-card" onSubmit={submit}>
        {error && <Alert>{error}</Alert>}
        <Field label="Adresse institutionnelle ou matricule" required>
          <input value={form.identifier} onChange={set('identifier')} required autoComplete="username" placeholder="prenom@campus-connect.com" />
        </Field>
        <Field label="Code d'activation" required hint="Étudiant : votre numéro de dossier. Personnel : le code remis par la scolarité.">
          <input value={form.code} onChange={set('code')} required placeholder="XXXX-XXXX-XXXX" className="mono" autoComplete="one-time-code" />
        </Field>
        <Field label="Nouveau mot de passe" required hint="8 caractères au moins.">
          <input type="password" value={form.password} onChange={set('password')} required minLength={8} maxLength={72} autoComplete="new-password" />
        </Field>
        <Field label="Confirmer le mot de passe" required>
          <input type="password" value={form.confirm} onChange={set('confirm')} required minLength={8} maxLength={72} autoComplete="new-password" />
        </Field>
        <Button type="submit" loading={saving}>Activer et ouvrir mon espace</Button>
      </form>
    </PublicFrame>
  );
}
