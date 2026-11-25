import { useState } from 'react';
import { api } from '../api/client.js';
import { EXPERIENCE_TYPES, experienceLabel, period } from '../lib/format.js';
import Icon from './Icon.jsx';
import { Alert, Button, EmptyState, Field, Modal } from './ui.jsx';

export function Skills({ skills }) {
  if (!skills?.length) return null;
  return <ul className="chips">{skills.map((s) => <li key={s}>{s}</li>)}</ul>;
}

/** Presentation de l'etudiant ; editable par lui seul. */
export function Presentation({ portfolio, editable, onSaved, emptyText }) {
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState(null);
  const [skillInput, setSkillInput] = useState('');
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);

  const start = () => {
    setForm({ headline: portfolio.headline ?? '', bio: portfolio.bio ?? '', skills: [...portfolio.skills] });
    setErrors({});
    setError(null);
    setEditing(true);
  };

  const addSkill = () => {
    const value = skillInput.trim();
    if (value && !form.skills.some((s) => s.toLowerCase() === value.toLowerCase()) && form.skills.length < 15) {
      setForm({ ...form, skills: [...form.skills, value.slice(0, 40)] });
    }
    setSkillInput('');
  };

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      onSaved(await api.put('/students/me/portfolio', form));
      setEditing(false);
    } catch (err) {
      setErrors(err.fields || {});
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  if (editing) {
    return (
      <form onSubmit={save} className="stack">
        {error && <Alert>{error}</Alert>}
        <Field label="Titre de profil" error={errors.headline} hint="Une phrase qui vous présente, par exemple : Étudiant en Master 1, passionné d'architecture logicielle">
          <input value={form.headline} maxLength={120} onChange={(e) => setForm({ ...form, headline: e.target.value })} />
        </Field>
        <Field label="À propos de moi" error={errors.bio} hint={`${form.bio.length}/1000 caractères`}>
          <textarea rows="5" maxLength={1000} value={form.bio} onChange={(e) => setForm({ ...form, bio: e.target.value })} />
        </Field>
        <Field label="Compétences" error={errors.skills} hint="Appuyez sur Entrée pour ajouter une compétence (15 au maximum)">
          <div className="chips chips--edit">
            {form.skills.map((s) => (
              <span key={s} className="chip">
                {s}
                <button type="button" aria-label={`Retirer ${s}`} onClick={() => setForm({ ...form, skills: form.skills.filter((x) => x !== s) })}>×</button>
              </span>
            ))}
            <input value={skillInput} placeholder="Java, Docker, UML…" maxLength={40}
              onChange={(e) => setSkillInput(e.target.value)}
              onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ',') { e.preventDefault(); addSkill(); } }}
              onBlur={addSkill} />
          </div>
        </Field>
        <div className="form-actions">
          <Button type="button" variant="ghost" onClick={() => setEditing(false)}>Annuler</Button>
          <Button type="submit" icon="check" loading={saving}>Enregistrer</Button>
        </div>
      </form>
    );
  }

  const empty = !portfolio.headline && !portfolio.bio && portfolio.skills.length === 0;
  return (
    <div className="presentation">
      {empty ? (
        <EmptyState icon="user" title={editable ? 'Présentez-vous' : 'Pas encore de présentation'}>
          {emptyText ?? (editable
            ? 'Quelques lignes sur vous, vos centres d’intérêt et vos compétences. Elles apparaîtront sur votre profil public.'
            : "L'étudiant n'a pas encore rédigé sa présentation.")}
        </EmptyState>
      ) : (
        <>
          {portfolio.headline && <p className="presentation__headline">{portfolio.headline}</p>}
          {portfolio.bio && <p className="presentation__bio">{portfolio.bio}</p>}
          <Skills skills={portfolio.skills} />
        </>
      )}
      {editable && (
        <Button variant="secondary" icon="edit" onClick={start}>{empty ? 'Rédiger ma présentation' : 'Modifier ma présentation'}</Button>
      )}
    </div>
  );
}

const EMPTY_EXPERIENCE = { type: 'PROJECT', title: '', organization: '', startDate: '', endDate: '', description: '', link: '' };

/** Parcours (projets, stages, engagements) presente en frise chronologique. */
export function Timeline({ experiences, editable, onChange }) {
  const [editing, setEditing] = useState(null);
  const [removing, setRemoving] = useState(null);

  const remove = async () => {
    await api.del(`/students/me/experiences/${removing.id}`);
    setRemoving(null);
    onChange();
  };

  return (
    <div>
      {experiences.length === 0 ? (
        <EmptyState icon="book" title={editable ? 'Racontez votre parcours' : 'Aucune expérience renseignée'}>
          {editable ? 'Ajoutez vos projets, stages, engagements associatifs ou certifications.' : null}
        </EmptyState>
      ) : (
        <ol className="timeline">
          {experiences.map((x) => (
            <li key={x.id} className="timeline__item">
              <span className="timeline__dot" />
              <div className="timeline__content">
                <div className="timeline__head">
                  <span className="timeline__type">{experienceLabel(x.type)}</span>
                  <span className="timeline__period">{period(x.startDate, x.endDate)}</span>
                </div>
                <strong className="timeline__title">{x.title}</strong>
                {x.organization && <span className="timeline__org">{x.organization}</span>}
                {x.description && <p>{x.description}</p>}
                {x.link && <a href={x.link} target="_blank" rel="noreferrer" className="timeline__link"><Icon name="link" size={14} /> {x.link.replace(/^https?:\/\//, '')}</a>}
                {editable && (
                  <div className="timeline__actions">
                    <button className="link" onClick={() => setEditing(x)}>Modifier</button>
                    <button className="link link--danger" onClick={() => setRemoving(x)}>Supprimer</button>
                  </div>
                )}
              </div>
            </li>
          ))}
        </ol>
      )}
      {editable && <Button variant="secondary" icon="plus" onClick={() => setEditing(EMPTY_EXPERIENCE)}>Ajouter une expérience</Button>}

      {editing && <ExperienceModal experience={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); onChange(); }} />}
      {removing && (
        <Modal title="Supprimer cette expérience ?" onClose={() => setRemoving(null)}
          footer={<><Button variant="ghost" onClick={() => setRemoving(null)}>Annuler</Button><Button variant="danger" onClick={remove}>Supprimer</Button></>}>
          <p>« {removing.title} » sera retiré de votre parcours.</p>
        </Modal>
      )}
    </div>
  );
}

function ExperienceModal({ experience, onClose, onSaved }) {
  const [form, setForm] = useState({
    ...EMPTY_EXPERIENCE,
    ...Object.fromEntries(Object.entries(experience).map(([k, v]) => [k, v ?? '']))
  });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const save = async () => {
    setSaving(true);
    setError(null);
    const body = {
      type: form.type, title: form.title, organization: form.organization || null,
      startDate: form.startDate || null, endDate: form.endDate || null,
      description: form.description || null, link: form.link || null
    };
    try {
      if (experience.id) await api.put(`/students/me/experiences/${experience.id}`, body);
      else await api.post('/students/me/experiences', body);
      onSaved();
    } catch (err) {
      setErrors(err.fields || {});
      setError(err.fields?.periodValid ? 'La date de fin doit suivre la date de début.' : err.message);
      setSaving(false);
    }
  };

  const todayIso = new Date().toISOString().slice(0, 10);
  return (
    <Modal wide title={experience.id ? "Modifier l'expérience" : 'Nouvelle expérience'} onClose={onClose}
      footer={<><Button variant="ghost" onClick={onClose}>Annuler</Button><Button icon="check" loading={saving} onClick={save}>Enregistrer</Button></>}>
      {error && <Alert>{error}</Alert>}
      <div className="form-grid">
        <Field label="Type" required error={errors.type}>
          <select value={form.type} onChange={set('type')}>
            {EXPERIENCE_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
          </select>
        </Field>
        <Field label="Intitulé" required error={errors.title}>
          <input value={form.title} maxLength={120} onChange={set('title')} placeholder="Stage développeur back-end" />
        </Field>
        <Field label="Organisation ou cadre" error={errors.organization}>
          <input value={form.organization} maxLength={120} onChange={set('organization')} placeholder="Entreprise, club, cours…" />
        </Field>
        <Field label="Lien (facultatif)" error={errors.link}>
          <input value={form.link} maxLength={200} onChange={set('link')} placeholder="https://github.com/…" />
        </Field>
        <Field label="Début" required error={errors.startDate}>
          <input type="date" value={form.startDate} max={todayIso} onChange={set('startDate')} />
        </Field>
        <Field label="Fin" error={errors.endDate} hint="Laissez vide si l'expérience est en cours">
          <input type="date" value={form.endDate} onChange={set('endDate')} />
        </Field>
      </div>
      <Field label="Description" error={errors.description} hint={`${form.description.length}/600 caractères`}>
        <textarea rows="4" maxLength={600} value={form.description} onChange={set('description')} />
      </Field>
    </Modal>
  );
}
