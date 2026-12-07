import { DAYS } from '../api/courses.js';

const FIRST_HOUR = 7;
const LAST_HOUR = 20;
const HOURS = Array.from({ length: LAST_HOUR - FIRST_HOUR }, (_, i) => FIRST_HOUR + i);
const minutes = (time) => Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5));
const row = (time) => Math.round((minutes(time) - FIRST_HOUR * 60) / 30) + 2;

/**
 * Grille hebdomadaire : une colonne par jour, une ligne par demi-heure de 7 h à 20 h.
 * `detail` choisit la seconde ligne d'une séance (salle, enseignant, ou les deux).
 */
export default function WeekGrid({ sessions, onSelect, detail = 'both' }) {
  const days = DAYS.filter((d) => d.value !== 'SATURDAY' || sessions.some((s) => s.dayOfWeek === 'SATURDAY'));

  return (
    <>
      <div className="week" style={{ '--days': days.length }} role="table" aria-label="Emploi du temps de la semaine">
        <span className="week__corner" />
        {days.map((day, index) => (
          <span key={day.value} className="week__day" style={{ gridColumn: index + 2 }} role="columnheader">{day.label}</span>
        ))}
        {HOURS.map((hour) => (
          <span key={hour} className="week__hour" style={{ gridRow: `${(hour - FIRST_HOUR) * 2 + 2} / span 2` }}>{hour} h</span>
        ))}
        {HOURS.map((hour) => (
          <span key={`l${hour}`} className="week__line" style={{ gridRow: (hour - FIRST_HOUR) * 2 + 2 }} />
        ))}
        {sessions.map((session) => {
          const column = days.findIndex((d) => d.value === session.dayOfWeek) + 2;
          const Tag = onSelect ? 'button' : 'div';
          return (
            <Tag key={session.id} type={onSelect ? 'button' : undefined}
                 className={`week__session week__session--${session.type.toLowerCase()}`}
                 style={{ gridColumn: column, gridRow: `${row(session.startTime)} / ${row(session.endTime)}` }}
                 onClick={onSelect ? () => onSelect(session) : undefined}>
              <strong>{session.courseCode} <em>{session.type}</em></strong>
              <span>{session.startTime} – {session.endTime}</span>
              {detail !== 'lecturer' && <span>{session.roomCode}</span>}
              {detail !== 'room' && session.lecturerName && <span>{session.lecturerName}</span>}
            </Tag>
          );
        })}
      </div>

      <ul className="week-list">
        {days.map((day) => {
          const ofDay = sessions.filter((s) => s.dayOfWeek === day.value).sort((a, b) => a.startTime.localeCompare(b.startTime));
          if (!ofDay.length) return null;
          return (
            <li key={day.value}>
              <h3>{day.label}</h3>
              {ofDay.map((session) => (
                <div key={session.id} className="week-list__item" onClick={onSelect ? () => onSelect(session) : undefined}>
                  <span className="mono">{session.startTime} – {session.endTime}</span>
                  <span><strong>{session.courseCode}</strong> {session.courseTitle} · {session.type}</span>
                  <span className="muted">{session.roomName}{session.lecturerName ? `, ${session.lecturerName}` : ''}</span>
                </div>
              ))}
            </li>
          );
        })}
      </ul>
    </>
  );
}
