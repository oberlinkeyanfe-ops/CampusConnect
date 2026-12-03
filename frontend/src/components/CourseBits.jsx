import { BANDS, mark } from '../api/courses.js';
import { Badge } from './ui.jsx';

/** Places occupees sur la capacite du cours. */
export function SeatBar({ availability, compact }) {
  if (!availability) return <span className="small muted">…</span>;
  const { capacity, enrolled, remaining, full } = availability;
  const ratio = capacity > 0 ? Math.min(100, Math.round((enrolled / capacity) * 100)) : 100;
  return (
    <div className={`seats ${compact ? 'seats--compact' : ''}`}>
      <div className="seats__bar" aria-hidden="true"><span style={{ width: `${ratio}%` }} className={full ? 'is-full' : ''} /></div>
      <span className="seats__text">
        {full ? <strong>Complet</strong> : <><strong>{remaining}</strong> place{remaining > 1 ? 's' : ''} sur {capacity}</>}
      </span>
    </div>
  );
}

export function CourseStatusBadge({ status }) {
  return status === 'ARCHIVED' ? <Badge tone="neutral">Archivé</Badge> : <Badge tone="success">Ouvert</Badge>;
}

/** Note finale et mention ; "Non noté" tant que l'enseignant n'a rien saisi. */
export function FinalMark({ value, band, mention, passed }) {
  if (value === null || value === undefined) return <span className="small muted">Non noté</span>;
  return (
    <span className="final-mark">
      <strong className={passed ? '' : 'is-failed'}>{mark(value)}</strong>
      <span className={`band band--${band}`} title={mention}>{band}</span>
    </span>
  );
}

/** Repartition des notes par mention (barres horizontales). */
export function Distribution({ distribution, graded }) {
  return (
    <ul className="distribution">
      {BANDS.map((b) => {
        const count = distribution?.[b.value] ?? 0;
        const ratio = graded > 0 ? Math.round((count / graded) * 100) : 0;
        return (
          <li key={b.value}>
            <span className={`band band--${b.value}`}>{b.value}</span>
            <span className="distribution__label">{b.label}<em>{b.range}</em></span>
            <span className="distribution__bar" aria-hidden="true"><span style={{ width: `${ratio}%` }} /></span>
            <span className="distribution__count">{count}</span>
          </li>
        );
      })}
    </ul>
  );
}
