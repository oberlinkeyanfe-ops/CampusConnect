import { useMemo, useState } from 'react';
import { api } from '../api/client.js';
import { MATURITY, formatDateTime } from '../lib/format.js';
import { Alert, Button, Modal } from './ui.jsx';

export function MaturityBadge({ level, compact }) {
  const m = MATURITY[level] ?? MATURITY[1];
  return (
    <span className={`maturity-badge maturity-badge--${m.tone}`}>
      <strong>N{level}</strong>
      {!compact && <span>{m.label}</span>}
    </span>
  );
}

export function MaturityScale({ level }) {
  return (
    <ol className="scale" aria-label={`Niveau ${level} sur 5`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <li key={n} className={`scale__step ${n <= level ? 'is-reached' : ''} ${n === level ? 'is-current' : ''}`}>
          <span className="scale__bar" style={{ height: `${12 + n * 9}px` }} />
          <span className="scale__label">N{n}</span>
        </li>
      ))}
    </ol>
  );
}

export function ProgressBar({ value, label }) {
  return (
    <div className="progress" title={label}>
      <div className="progress__fill" style={{ width: `${Math.max(0, Math.min(100, value))}%` }} />
    </div>
  );
}

export function MaturitySummary({ profile, vertical }) {
  const assessed = profile.courses.filter((c) => c.lastAssessedAt).length;
  return (
    <div className={`maturity-summary ${vertical ? 'maturity-summary--vertical' : ''}`}>
      <div>
        <span className="eyebrow">Niveau global</span>
        <div className="maturity-summary__level">
          <MaturityBadge level={profile.overallLevel} />
        </div>
        <p className="muted">Le niveau global est celui du cours le moins mature, comme pour une organisation évaluée selon le CMM.</p>
      </div>
      <MaturityScale level={profile.overallLevel} />
      <div className="maturity-summary__figures">
        <div><strong>{profile.averageLevel.toFixed(1)}</strong><span>niveau moyen</span></div>
        <div><strong>{assessed}/{profile.courses.length}</strong><span>cours évalués</span></div>
      </div>
    </div>
  );
}

// Le cours INF4057 (architecture et microservices) est affiche en premier, puis les autres par code.
const byCourse = (a, b) => (a.courseCode === 'INF4057' ? -1 : b.courseCode === 'INF4057' ? 1 : a.courseCode.localeCompare(b.courseCode));

export function CourseMaturityList({ courses, onAssess }) {
  const [open, setOpen] = useState(null);
  return (
    <div className="course-list">
      {[...courses].sort(byCourse).map((course) => {
        const expanded = open === course.courseCode;
        return (
          <article key={course.courseCode} className={`course ${expanded ? 'is-open' : ''}`}>
            <button className="course__head" onClick={() => setOpen(expanded ? null : course.courseCode)} aria-expanded={expanded}>
              <div className="course__title">
                <span className="course__code">{course.courseCode}</span>
                <strong>{course.courseTitle}</strong>
              </div>
              <div className="course__meta">
                {course.lastAssessedAt
                  ? <MaturityBadge level={course.level} />
                  : <span className="muted small">Non évalué</span>}
                {course.level < 5 && course.lastAssessedAt && (
                  <div className="course__progress">
                    <ProgressBar value={course.progressToNextLevel} />
                    <span className="small muted">{course.progressToNextLevel} % vers N{course.level + 1}</span>
                  </div>
                )}
              </div>
            </button>
            {expanded && (
              <div className="course__body">
                <table className="table table--compact">
                  <thead>
                    <tr><th>Domaine clé (KPA)</th><th>Niveau</th><th className="num">Score</th><th>État</th></tr>
                  </thead>
                  <tbody>
                    {course.keyProcessAreas.map((kpa) => (
                      <tr key={kpa.code}>
                        <td>{kpa.title}</td>
                        <td>N{kpa.level}</td>
                        <td className="num">{kpa.score ?? '—'}</td>
                        <td>
                          {kpa.score == null
                            ? <span className="muted small">Non évalué</span>
                            : <span className={`dot ${kpa.satisfied ? 'dot--ok' : 'dot--ko'}`}>{kpa.satisfied ? 'Satisfait' : 'À renforcer'}</span>}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div className="course__footer">
                  <span className="small muted">Dernière évaluation : {formatDateTime(course.lastAssessedAt)}</span>
                  {onAssess && <Button variant="secondary" icon="edit" onClick={() => onAssess(course)}>Évaluer ce cours</Button>}
                </div>
              </div>
            )}
          </article>
        );
      })}
    </div>
  );
}

export function AssessmentModal({ studentId, course, model, onClose, onSaved }) {
  const kpas = useMemo(() => model.levels.flatMap((l) => l.keyProcessAreas), [model]);
  const [scores, setScores] = useState(() => Object.fromEntries(
    kpas.map((k) => [k.code, course.keyProcessAreas.find((c) => c.code === k.code)?.score ?? 0])
  ));
  const [comment, setComment] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);

  const save = async () => {
    setSaving(true);
    setError(null);
    try {
      await api.put(`/students/${studentId}/cmm/${course.courseCode}`, { scores, comment: comment || null });
      onSaved();
    } catch (e) {
      setError(e.message);
      setSaving(false);
    }
  };

  return (
    <Modal
      wide
      title={`Évaluation · ${course.courseCode}`}
      onClose={onClose}
      footer={(
        <>
          <Button variant="ghost" onClick={onClose}>Annuler</Button>
          <Button icon="check" loading={saving} onClick={save}>Enregistrer l'évaluation</Button>
        </>
      )}
    >
      <p className="muted">
        {course.courseTitle}. Un domaine est satisfait à partir de {model.satisfactionThreshold}/100.
        Un niveau n'est atteint que si tous ses domaines et ceux des niveaux inférieurs le sont.
      </p>
      {error && <Alert>{error}</Alert>}
      {model.levels.filter((l) => l.keyProcessAreas.length).map((level) => (
        <fieldset key={level.code} className="kpa-group">
          <legend>N{level.rank} · {level.label}</legend>
          {level.keyProcessAreas.map((kpa) => (
            <div key={kpa.code} className="kpa-row">
              <div>
                <strong>{kpa.title}</strong>
                <span className="small muted">{kpa.description}</span>
              </div>
              <input type="range" min="0" max="100" step="5" value={scores[kpa.code]}
                aria-label={kpa.title}
                onChange={(e) => setScores({ ...scores, [kpa.code]: Number(e.target.value) })} />
              <span className={`kpa-score ${scores[kpa.code] >= model.satisfactionThreshold ? 'is-ok' : ''}`}>
                {scores[kpa.code]}
              </span>
            </div>
          ))}
        </fieldset>
      ))}
      <label className="field">
        <span className="field__label">Commentaire (facultatif)</span>
        <textarea rows="2" maxLength="500" value={comment} onChange={(e) => setComment(e.target.value)} />
      </label>
    </Modal>
  );
}
