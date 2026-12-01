import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Icon from '../components/Icon.jsx';
import Hero from '../components/Hero.jsx';
import { MaturityBadge } from '../components/Maturity.jsx';
import { Presentation, Timeline } from '../components/Portfolio.jsx';
import StudentCard from '../components/StudentCard.jsx';
import { Alert, Button, Field, InfoList, Spinner } from '../components/ui.jsx';
import { GENDERS, formatDate, genderLabel, greeting, today } from '../lib/format.js';

export default function StudentHomePage() {
  const [student, setStudent] = useState(null);
  const [portfolio, setPortfolio] = useState(null);
  const [cmm, setCmm] = useState(null);
  const [error, setError] = useState(null);

  const loadPortfolio = useCallback(() => api.get('/students/me/portfolio').then(setPortfolio), []);

  useEffect(() => {
    api.get('/students/me').then(setStudent).catch((e) => setError(
      e.status === 404 ? "Aucun dossier étudiant n'est encore rattaché à votre compte. Il est créé automatiquement après votre inscription." : e.message
    ));
    loadPortfolio().catch(() => {});
    api.get('/students/me/cmm').then(setCmm).catch(() => {});
  }, [loadPortfolio]);

  if (error) return <div className="container"><Alert tone="warning">{error}</Alert></div>;
  if (!student || !portfolio) return <div className="container"><Spinner /></div>;

  return (
    <>
      <Hero eyebrow={today()} title={greeting(student.firstName)} aside={<StudentCard student={student} />}>
        <p>Bienvenue dans votre espace. Tenez votre profil à jour : votre présentation et votre parcours accompagnent votre QR code, et vos enseignants suivent ici votre progression en Génie Logiciel.</p>
      </Hero>

      <div className="container layout-split">
        <div className="stack-lg">
          <section className="section">
            <div className="section__head"><div><h2>Ma présentation</h2><p>Ce que les autres découvrent en premier sur votre profil.</p></div></div>
            <div className="panel"><Presentation portfolio={portfolio} editable onSaved={setPortfolio} /></div>
          </section>
          <section className="section">
            <div className="section__head"><div><h2>Mon parcours</h2><p>Projets, stages, engagements et certifications.</p></div></div>
            <div className="panel"><Timeline experiences={portfolio.experiences} editable onChange={loadPortfolio} /></div>
          </section>
        </div>

        <aside className="stack-lg">
          <section className="panel panel--soft">
            <div className="panel__title">
              <h3>Ma progression</h3>
              {cmm && <MaturityBadge level={cmm.overallLevel} />}
            </div>
            {!cmm ? <Spinner /> : (
              <ul className="mini-courses">
                {[...cmm.courses].sort((a, b) => (a.courseCode === 'INF4057' ? -1 : b.courseCode === 'INF4057' ? 1 : a.courseCode.localeCompare(b.courseCode))).map((c) => (
                  <li key={c.courseCode}>
                    <span><strong>{c.courseCode}</strong>{c.courseTitle}</span>
                    {c.lastAssessedAt ? <MaturityBadge level={c.level} compact /> : <span className="small muted">À venir</span>}
                  </li>
                ))}
              </ul>
            )}
            <Link to="/ma-maturite" className="section__more">Voir le détail de ma maturité</Link>
          </section>
          <PasskeySettings />
          <Coordinates student={student} onSaved={setStudent} />
        </aside>
      </div>
    </>
  );
}

function Coordinates({ student, onSaved }) {
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState({});
  const [errors, setErrors] = useState({});
  const [saving, setSaving] = useState(false);

  const start = () => {
    setForm({ phone: student.phone ?? '', dateOfBirth: student.dateOfBirth ?? '', gender: student.gender ?? '' });
    setErrors({});
    setEditing(true);
  };

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      onSaved(await api.patch('/students/me', { phone: form.phone.trim() || null, dateOfBirth: form.dateOfBirth || null, gender: form.gender || null }));
      setEditing(false);
    } catch (err) {
      setErrors(err.fields || {});
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="panel">
      <div className="panel__title">
        <h3>Mes coordonnées</h3>
        {!editing && <button className="link" onClick={start}>Modifier</button>}
      </div>
      {!editing ? (
        <InfoList items={[
          ['Email', student.email],
          ['Téléphone', student.phone],
          ['Naissance', formatDate(student.dateOfBirth)],
          ['Sexe', genderLabel(student.gender)]
        ]} />
      ) : (
        <form onSubmit={save} className="stack">
          <Field label="Téléphone" error={errors.phone} hint="Exemple : +237 690 12 34 56">
            <input type="tel" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} />
          </Field>
          <Field label="Date de naissance" error={errors.dateOfBirth}>
            <input type="date" value={form.dateOfBirth} max={new Date().toISOString().slice(0, 10)} onChange={(e) => setForm({ ...form, dateOfBirth: e.target.value })} />
          </Field>
          <Field label="Sexe" error={errors.gender}>
            <select value={form.gender} onChange={(e) => setForm({ ...form, gender: e.target.value })}>
              <option value="">Non renseigné</option>
              {GENDERS.map((g) => <option key={g.value} value={g.value}>{g.label}</option>)}
            </select>
          </Field>
          <div className="form-actions">
            <Button type="button" variant="ghost" onClick={() => setEditing(false)}>Annuler</Button>
            <Button type="submit" loading={saving}>Enregistrer</Button>
          </div>
        </form>
      )}
      <p className="small muted note">Votre nom, votre filière et votre niveau sont gérés par la scolarité.</p>
    </section>
  );
}


function PasskeySettings() {
  const { enrollPasskey, passkeySupported } = useAuth();
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);
  const [error, setError] = useState('');

  const activate = async () => {
    setLoading(true);
    setError('');
    setSuccess(false);

    try {
      await enrollPasskey();
      setSuccess(true);
    } catch (err) {
      setError(
        err.name === 'NotAllowedError'
          ? "Configuration annulée ou expirée. Vous pouvez réessayer."
          : err.message || "Impossible d'enregistrer votre passkey."
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <section className="panel panel--soft">
      <div className="panel__title">
        <h3>Sécurité de mon compte</h3>
        <Icon name="shield" size={22} />
      </div>

      <p className="small muted">
        Renforcez la sécurité de votre compte avec une passkey.
        Utilisez votre empreinte digitale, votre visage ou le
        verrouillage de votre appareil selon ses capacités.
      </p>

      {!passkeySupported ? (
        <Alert tone="warning">
          Votre navigateur ou cet appareil ne prend pas en charge
          les passkeys. Essayez avec un navigateur compatible et une
          connexion sécurisée.
        </Alert>
      ) : (
        <div className="stack">
          <Button
            type="button"
            className="btn--block"
            loading={loading}
            disabled={loading}
            onClick={activate}
          >
            <Icon name="fingerprint" size={19} />
            {loading ? "Configuration en cours..." : "Ajouter une empreinte"}
          </Button>

          <Button
            type="button"
            variant="secondary"
            className="btn--block"
            loading={loading}
            disabled={loading}
            onClick={activate}
          >
            <Icon name="scanFace" size={19} />
            {loading ? "Configuration en cours..." : "Ajouter la reconnaissance faciale"}
          </Button>

          {success && (
            <p className="small" role="status" style={{ color: 'var(--success, #16803c)' }}>
              <Icon name="check-circle" size={16} />
              Votre passkey a été enregistrée avec succès !
            </p>
          )}

          {error && <Alert tone="warning">{error}</Alert>}
        </div>
      )}

      <p className="small muted note">
        Votre empreinte ou votre visage restent sur votre appareil.
        CampusConnect ne reçoit pas vos données biométriques.
      </p>
    </section>
  );
}
