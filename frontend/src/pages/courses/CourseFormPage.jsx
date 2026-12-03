import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { courses, errorMessage, SEMESTERS } from '../../api/courses.js';
import Icon from '../../components/Icon.jsx';
import { Alert, Button, Card, Field, PageHeader, Spinner } from '../../components/ui.jsx';
import { LEVELS, PROGRAMS } from '../../lib/format.js';

const EMPTY = { code: '', title: '', description: '', credits: 4, semester: 'S1', level: 'L3', program: '', capacity: 60, status: 'ACTIVE' };

/** Creation et modification d'un cours (scolarite). Le code n'est plus modifiable une fois le cours cree. */
export default function CourseFormPage() {
  const { id } = useParams();
  const editing = Boolean(id);
  const navigate = useNavigate();
  const [form, setForm] = useState(editing ? null : EMPTY);
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!editing) return;
    courses.get(id).then((c) => setForm({ ...EMPTY, ...c, description: c.description ?? '', program: c.program ?? '' }))
      .catch((e) => setError(errorMessage(e)));
  }, [id, editing]);

  const set = (name) => (e) => setForm({ ...form, [name]: e.target.value });

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setErrors({});
    const body = {
      title: form.title,
      description: form.description.trim() || null,
      credits: Number(form.credits),
      semester: form.semester,
      level: form.level,
      program: form.program || null,
      capacity: Number(form.capacity)
    };
    try {
      const saved = editing
        ? await courses.update(id, { ...body, status: form.status })
        : await courses.create({ ...body, code: form.code });
      navigate(`/cours/${saved.id}`);
    } catch (err) {
      setErrors(err.fields || {});
      setError(errorMessage(err));
      setSaving(false);
    }
  };

  if (!form) return <div className="page">{error ? <Alert>{error}</Alert> : <Spinner />}</div>;

  return (
    <div className="page page--narrow">
      <PageHeader
        back={<Link to={editing ? `/cours/${id}` : '/cours'} className="back-link"><Icon name="back" size={16} /> {editing ? 'Retour au cours' : 'Catalogue des cours'}</Link>}
        title={editing ? `Modifier ${form.code}` : 'Nouveau cours'}
        description={editing ? 'Le code du cours ne change pas : il identifie le cours dans les inscriptions et les notes.' : 'Le cours est ouvert aux inscriptions dès sa création.'}
      />
      <form className="form-sheet" onSubmit={save}>
        {error && <Alert>{error}</Alert>}
        <Card title="Le cours">
          <div className="form-grid">
            <Field label="Code" error={errors.code} required hint="3 à 20 caractères : lettres, chiffres ou tiret (ex. GL-TEST).">
              <input value={form.code} onChange={set('code')} disabled={editing} className="mono" maxLength={20} />
            </Field>
            <Field label="Intitulé" error={errors.title} required>
              <input value={form.title} onChange={set('title')} maxLength={150} />
            </Field>
          </div>
          <Field label="Présentation" error={errors.description} className="note">
            <textarea rows={3} value={form.description} onChange={set('description')} maxLength={1000} />
          </Field>
        </Card>
        <Card title="Organisation">
          <div className="form-grid">
            <Field label="Niveau" error={errors.level} required>
              <select value={form.level} onChange={set('level')}>{LEVELS.map((l) => <option key={l.value} value={l.value}>{l.label}</option>)}</select>
            </Field>
            <Field label="Semestre" error={errors.semester} required>
              <select value={form.semester} onChange={set('semester')}>{SEMESTERS.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}</select>
            </Field>
            <Field label="Filière" error={errors.program}>
              <select value={form.program} onChange={set('program')}>
                <option value="">Toutes les filières</option>
                {[...new Set([...PROGRAMS, 'Informatique', form.program].filter(Boolean))].map((p) => <option key={p} value={p}>{p}</option>)}
              </select>
            </Field>
            <Field label="Crédits" error={errors.credits} required>
              <input type="number" min={1} max={30} value={form.credits} onChange={set('credits')} />
            </Field>
            <Field label="Capacité" error={errors.capacity} required hint="Nombre de places : au-delà, les inscriptions sont refusées.">
              <input type="number" min={1} max={5000} value={form.capacity} onChange={set('capacity')} />
            </Field>
            {editing && (
              <Field label="Statut" error={errors.status} required>
                <select value={form.status} onChange={set('status')}>
                  <option value="ACTIVE">Ouvert aux inscriptions</option>
                  <option value="ARCHIVED">Archivé</option>
                </select>
              </Field>
            )}
          </div>
        </Card>
        <div className="form-actions">
          <Button type="button" variant="secondary" onClick={() => navigate(editing ? `/cours/${id}` : '/cours')}>Annuler</Button>
          <Button type="submit" loading={saving}>{editing ? 'Enregistrer' : 'Créer le cours'}</Button>
        </div>
      </form>
    </div>
  );
}
