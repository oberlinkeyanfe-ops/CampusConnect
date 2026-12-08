import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ADMISSION_STATUS, admissionError, admissions } from '../../api/admissions.js';
import { Alert, Badge, Button, Field } from '../../components/ui.jsx';
import { formatDate, levelLabel } from '../../lib/format.js';
import PublicFrame from './PublicFrame.jsx';

/** Suivi d'une demande : la décision de la scolarité s'affiche ici. */
export default function AdmissionTrackPage() {
  const [code, setCode] = useState('');
  const [email, setEmail] = useState('');
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      setResult(await admissions.track(code.trim(), email.trim()));
    } catch (err) {
      setResult(null);
      setError(admissionError(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <PublicFrame title="Suivre ma demande" lead="Avec le numéro de dossier reçu au dépôt et votre adresse e-mail personnelle.">
      <form className="site-card" onSubmit={submit}>
        {error && <Alert>{error}</Alert>}
        <Field label="Numéro de dossier" required>
          <input value={code} onChange={(e) => setCode(e.target.value)} required placeholder="XXXX-XXXX-XXXX" autoCapitalize="characters" className="mono" />
        </Field>
        <Field label="Adresse e-mail personnelle" required>
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="email" />
        </Field>
        <Button type="submit" loading={loading}>Voir l'état de ma demande</Button>
      </form>

      {result && (
        <div className="site-card site-result" aria-live="polite">
          <p className="site-result__head">
            <Badge tone={ADMISSION_STATUS[result.status].tone}>{ADMISSION_STATUS[result.status].label}</Badge>
            <span>{result.program}, {levelLabel(result.level)} · déposée le {formatDate(result.submittedAt)}</span>
          </p>

          {result.status === 'PENDING' && (
            <p>Bonjour {result.firstName}, votre dossier est en cours d'examen par la scolarité. Revenez sur cette page pour connaître la décision.</p>
          )}

          {result.status === 'REJECTED' && (
            <>
              <p>Bonjour {result.firstName}, votre demande n'a pas été retenue.</p>
              <p className="site-mark">Motif</p>
              <p className="site-quote">{result.reason}</p>
              <p>Vous pouvez déposer une <Link to="/admission">nouvelle demande</Link>.</p>
            </>
          )}

          {result.status === 'ACCEPTED' && (
            <>
              <p>Félicitations {result.firstName}, vous êtes admis. Voici vos identifiants.</p>
              <dl className="site-ids">
                <div><dt>Matricule</dt><dd className="mono">{result.matricule}</dd></div>
                <div><dt>Adresse institutionnelle</dt><dd className="mono">{result.institutionalEmail}</dd></div>
              </dl>
              <p>
                Dernière étape : choisissez votre mot de passe. Votre numéro de dossier sert de code d'activation.
              </p>
              <Link className="btn btn--primary" to="/activation"
                    state={{ identifier: result.institutionalEmail, code: code.trim() }}>
                Activer mon compte
              </Link>
            </>
          )}
        </div>
      )}
    </PublicFrame>
  );
}
