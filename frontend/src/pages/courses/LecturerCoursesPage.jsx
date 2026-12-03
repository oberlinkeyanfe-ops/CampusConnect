import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { courses, enrollments, errorMessage, semesterLabel } from '../../api/courses.js';
import { CourseStatusBadge, SeatBar } from '../../components/CourseBits.jsx';
import { Alert, EmptyState, PageHeader, Spinner } from '../../components/ui.jsx';
import { levelLabel } from '../../lib/format.js';

/** Espace enseignant : les cours qui lui sont affectes, avec leur remplissage. */
export default function LecturerCoursesPage() {
  const [list, setList] = useState(null);
  const [seats, setSeats] = useState({});
  const [error, setError] = useState(null);

  useEffect(() => {
    courses.mine().then((data) => {
      setList(data);
      data.forEach((c) => enrollments.availability(c.id).then((a) => setSeats((s) => ({ ...s, [c.id]: a }))).catch(() => {}));
    }).catch((e) => setError(errorMessage(e)));
  }, []);

  return (
    <div className="page">
      <PageHeader title="Mes cours" description="Les cours qui vous sont affectés : saisissez les notes de vos étudiants et suivez la performance de chaque cours." />
      {error && <Alert>{error}</Alert>}
      {!list && !error && <Spinner />}
      {list && list.length === 0 && (
        <EmptyState icon="book" title="Aucun cours affecté">La scolarité vous affecte vos cours depuis le catalogue.</EmptyState>
      )}
      {list && list.length > 0 && (
        <div className="course-cards">
          {list.map((c) => (
            <Link key={c.id} to={`/cours/${c.id}`} className="course-card">
              <div className="course-card__top">
                <span className="course-code">{c.code}</span>
                <CourseStatusBadge status={c.status} />
              </div>
              <h3>{c.title}</h3>
              <p className="small muted">{levelLabel(c.level)} · {semesterLabel(c.semester)} · {c.credits} crédits</p>
              <SeatBar availability={seats[c.id]} />
              <span className="section__more">Étudiants, notes et performance</span>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
