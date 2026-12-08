import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ADMISSION_LEVELS, ADMISSION_PROGRAMS, admissionError, admissions } from '../../api/admissions.js';
import { Alert, Button, Field } from '../../components/ui.jsx';
import { GENDERS } from '../../lib/format.js';
import PublicFrame from './PublicFrame.jsx';

const EMPTY = {
  firstName: '', lastName: '', email: '', phone: '', dateOfBirth: '', gender: '',
  previousDiploma: '', previousInstitution: '', graduationYear: '', average: '', program: '', level: 'L1'
};

/** Dépôt d'une demande d'admission, sans compte. */
export default function AdmissionPage() {
  const [form, setForm] = useState(EMPTY);
  const [fields, setFields] = useState({});
  const [error, setError] = useState(null);
  const [sending, setSending] = useState(false);
  const [receipt, setReceipt] = useState(null);
  const [copied, setCopied] = useState(false);
  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    setSending(true);
    setError(null);
    setFields({});
    try {
      setReceipt(await admissions.apply({
        ...form,
        phone: form.phone.trim() || null,
        gender: form.gender || null,
        graduationYear: Number(form.graduationYear),
        average: Number(String(form.average).replace(',', '.'))
      }));
      window.scrollTo(0, 0);
    } catch (err) {
      setFields(err.fields || {});
      setError(admissionError(err));
    } finally {
      setSending(false);
    }
  };

  if (receipt) {
    return (
      <PublicFrame title="Demande enregistrée" lead="La scolarité va examiner votre dossier.">
        <div className="site-card">
          <p className="site-mark">Votre numéro de dossier</p>
          <p className="site-code">{receipt.code}</p>
          <Button variant="secondary" onClick={() => navigator.clipboard?.writeText(receipt.code).then(() => setCopied(true))}>
            {copied ? 'Copié' : 'Copier le numéro'}
          </Button>
          <Alert tone="warning">
            Notez-le maintenant : il ne sera plus affiché. Il sert à suivre votre demande, puis à activer
            votre compte si vous êtes admis.
          </Alert>
          <p>
            La décision s'affiche sur la page de suivi, avec votre numéro de dossier et l'adresse
            {' '}<strong>{form.email}</strong>.
          </p>
          <Link to="/admission/suivi" className="site-link">Suivre ma demande</Link>
        </div>
      </PublicFrame>
    );
  }

  return (
    <PublicFrame wide title="Demande d'admission"
                 lead="Pour les candidats qui n'ont pas encore de matricule. Comptez cinq minutes.">
      <form className="site-card" onSubmit={submit} noValidate={false}>
        {error && <Alert>{error}</Alert>}

        <fieldset className="site-fieldset">
          <legend className="site-mark">Vous</legend>
          <div className="form-grid form-grid--two">
            <Field label="Prénom" required error={fields.firstName}><input value={form.firstName} onChange={set('firstName')} required maxLength={80} autoComplete="given-name" /></Field>
            <Field label="Nom" required error={fields.lastName}><input value={form.lastName} onChange={set('lastName')} required maxLength={80} autoComplete="family-name" /></Field>
            <Field label="Date de naissance" required error={fields.dateOfBirth}><input type="date" value={form.dateOfBirth} onChange={set('dateOfBirth')} required /></Field>
            <Field label="Sexe" error={fields.gender}>
              <select value={form.gender} onChange={set('gender')}>
                <option value="">Non précisé</option>
                {GENDERS.map((g) => <option key={g.value} value={g.value}>{g.label}</option>)}
              </select>
            </Field>
            <Field label="Adresse e-mail personnelle" required error={fields.email} hint="Elle sert à retrouver votre dossier.">
              <input type="email" value={form.email} onChange={set('email')} required maxLength={150} autoComplete="email" />
            </Field>
            <Field label="Téléphone" error={fields.phone}><input type="tel" value={form.phone} onChange={set('phone')} placeholder="+237 6 00 00 00 00" autoComplete="tel" /></Field>
          </div>
        </fieldset>

        <fieldset className="site-fieldset">
          <legend className="site-mark">Vos études précédentes</legend>
          <div className="form-grid form-grid--two">
            <Field label="Dernier diplôme obtenu" required error={fields.previousDiploma} hint="Ex. Baccalauréat C, GCE A-Level, Licence de physique">
              <input value={form.previousDiploma} onChange={set('previousDiploma')} required maxLength={120} />
            </Field>
            <Field label="Établissement" required error={fields.previousInstitution}><input value={form.previousInstitution} onChange={set('previousInstitution')} required maxLength={150} /></Field>
            <Field label="Année d'obtention" required error={fields.graduationYear}>
              <input type="number" min="1980" max={new Date().getFullYear()} value={form.graduationYear} onChange={set('graduationYear')} required />
            </Field>
            <Field label="Moyenne sur 20" required error={fields.average}>
              <input type="number" min="0" max="20" step="0.01" value={form.average} onChange={set('average')} required />
            </Field>
          </div>
        </fieldset>

        <fieldset className="site-fieldset">
          <legend className="site-mark">La formation demandée</legend>
          <div className="form-grid form-grid--two">
            <Field label="Département" required error={fields.program}>
              <select value={form.program} onChange={set('program')} required>
                <option value="">Choisir un département</option>
                {ADMISSION_PROGRAMS.map((p) => <option key={p} value={p}>{p}</option>)}
              </select>
            </Field>
            <Field label="Niveau d'entrée" required error={fields.level}>
              <select value={form.level} onChange={set('level')}>
                {ADMISSION_LEVELS.map((l) => <option key={l.value} value={l.value}>{l.label}</option>)}
              </select>
            </Field>
          </div>
        </fieldset>

        <div className="site-form-actions">
          <Button type="submit" loading={sending}>Envoyer ma demande</Button>
          <Link to="/admission/suivi">J'ai déjà déposé une demande</Link>
        </div>
      </form>
    </PublicFrame>
  );
}
