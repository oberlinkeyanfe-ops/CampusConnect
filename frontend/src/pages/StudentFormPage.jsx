import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client.js';
import Icon from '../components/Icon.jsx';
import { Alert, Button, Card, Field, PageHeader, Spinner } from '../components/ui.jsx';
import { GENDERS, LEVELS, PROGRAMS, STATUSES, fullName } from '../lib/format.js';

const EMPTY = {
  firstName: '', lastName: '', email: '', phone: '', dateOfBirth: '',
  gender: '', program: 'Génie Logiciel', level: 'L1', status: 'ACTIVE'
};

export default function StudentFormPage() {
  const { id } = useParams();
  const editing = Boolean(id);
  const navigate = useNavigate();
  const [form, setForm] = useState(editing ? null : EMPTY);
  const [original, setOriginal] = useState(null);
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!editing) return;
    api.get(`/students/${id}`).then((s) => {
      setOriginal(s);
      setForm({
        firstName: s.firstName, lastName: s.lastName, email: s.email, phone: s.phone ?? '',
        dateOfBirth: s.dateOfBirth ?? '', gender: s.gender ?? '', program: s.program ?? '',
        level: s.level, status: s.status
      });
    }).catch((e) => setError(e.message));
  }, [editing, id]);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setSaving(true);
    setErrors({});
    setError(null);
    const common = {
      firstName: form.firstName.trim(),
      lastName: form.lastName.trim(),
      phone: form.phone.trim() || null,
      dateOfBirth: form.dateOfBirth || null,
      gender: form.gender || null,
      program: form.program || null,
      level: form.level
    };
    try {
      const saved = editing
        ? await api.put(`/students/${id}`, { ...common, status: form.status })
        : await api.post('/students', { ...common, email: form.email.trim() });
      navigate(`/etudiants/${saved.id}`, { replace: true, state: { notice: editing ? 'Dossier mis à jour.' : `Dossier créé. Matricule attribué : ${saved.matricule}.` } });
    } catch (err) {
      setErrors(err.fields || {});
      setError(err.status === 409 ? 'Cette adresse email est déjà utilisée par un autre étudiant.' : err.message);
      setSaving(false);
    }
  };

  if (!form) return <div className="page">{error ? <Alert>{error}</Alert> : <Spinner />}</div>;

  return (
    <div className="page page--narrow">
      <PageHeader
        back={<Link className="back-link" to={editing ? `/etudiants/${id}` : '/etudiants'}><Icon name="back" size={16} /> Retour</Link>}
        title={editing ? `Modifier le dossier de ${fullName(original)}` : 'Inscrire un étudiant'}
        description={editing
          ? `Matricule ${original.matricule}. L'adresse email est liée au compte et ne se modifie pas ici.`
          : 'Le matricule est attribué automatiquement à la création.'}
      />
      {error && <Alert>{error}</Alert>}

      <form onSubmit={submit} className="form-sheet">
        <Card title="Identité">
          <div className="form-grid">
            <Field label="Prénom" required error={errors.firstName}>
              <input value={form.firstName} onChange={set('firstName')} required maxLength={80} />
            </Field>
            <Field label="Nom" required error={errors.lastName}>
              <input value={form.lastName} onChange={set('lastName')} required maxLength={80} />
            </Field>
            <Field label="Date de naissance" error={errors.dateOfBirth}>
              <input type="date" value={form.dateOfBirth} onChange={set('dateOfBirth')} max={new Date().toISOString().slice(0, 10)} />
            </Field>
            <Field label="Sexe" error={errors.gender}>
              <select value={form.gender} onChange={set('gender')}>
                <option value="">Non renseigné</option>
                {GENDERS.map((g) => <option key={g.value} value={g.value}>{g.label}</option>)}
              </select>
            </Field>
          </div>
        </Card>

        <Card title="Coordonnées">
          <div className="form-grid">
            <Field label="Adresse email" required={!editing} error={errors.email}>
              <input type="email" value={form.email} onChange={set('email')} required={!editing} disabled={editing} maxLength={150} />
            </Field>
            <Field label="Téléphone" error={errors.phone} hint="Exemple : +237 690 12 34 56">
              <input type="tel" value={form.phone} onChange={set('phone')} />
            </Field>
          </div>
        </Card>

        <Card title="Scolarité">
          <div className="form-grid">
            <Field label="Filière" error={errors.program}>
              <select value={form.program} onChange={set('program')}>
                <option value="">Non renseignée</option>
                {PROGRAMS.map((p) => <option key={p} value={p}>{p}</option>)}
              </select>
            </Field>
            <Field label="Niveau" required error={errors.level}>
              <select value={form.level} onChange={set('level')}>
                {LEVELS.map((l) => <option key={l.value} value={l.value}>{l.label}</option>)}
              </select>
            </Field>
            {editing && (
              <Field label="Statut" required error={errors.status}>
                <select value={form.status} onChange={set('status')}>
                  {STATUSES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
                </select>
              </Field>
            )}
          </div>
        </Card>

        <div className="form-actions">
          <Button type="button" variant="ghost" onClick={() => navigate(-1)}>Annuler</Button>
          <Button type="submit" icon="check" loading={saving}>{editing ? 'Enregistrer' : "Créer l'étudiant"}</Button>
        </div>
      </form>
    </div>
  );
}
