import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Icon from '../components/Icon.jsx';
import { AssessmentModal, CourseMaturityList, MaturityBadge, MaturitySummary } from '../components/Maturity.jsx';
import { Presentation, Timeline } from '../components/Portfolio.jsx';
import QrCard from '../components/QrCard.jsx';
import PhotoUploader from '../components/PhotoUploader.jsx';
import StudentPhoto from '../components/StudentPhoto.jsx';
import { Alert, Avatar, Button, Card, InfoList, Modal, Spinner, StatusBadge } from '../components/ui.jsx';
import { formatDate, formatDateTime, fullName, genderLabel, initials, levelLabel } from '../lib/format.js';

const TABS = [
  { id: 'profil', label: 'Profil' },
  { id: 'dossier', label: 'Dossier administratif' },
  { id: 'cmm', label: 'Maturité CMM' },
  { id: 'qr', label: 'QR code' }
];

export default function StudentDetailPage() {
  const { id } = useParams();
  const { isAdmin } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [student, setStudent] = useState(null);
  const [profile, setProfile] = useState(null);
  const [model, setModel] = useState(null);
  const [tab, setTab] = useState(location.state?.tab ?? 'profil');
  const [portfolio, setPortfolio] = useState(null);
  const [assessing, setAssessing] = useState(null);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [notice, setNotice] = useState(location.state?.notice ?? null);
  const [error, setError] = useState(null);

  const loadCmm = useCallback(() => api.get(`/students/${id}/cmm`).then(setProfile), [id]);

  useEffect(() => {
    api.get(`/students/${id}`).then(setStudent).catch((e) => setError(e.message));
    loadCmm().catch(() => {});
    api.get('/students/cmm/model').then(setModel).catch(() => {});
    api.get(`/students/${id}/portfolio`).then(setPortfolio).catch(() => {});
  }, [id, loadCmm]);

  const remove = async () => {
    setDeleting(true);
    try {
      await api.del(`/students/${id}`);
      navigate('/etudiants', { replace: true });
    } catch (e) {
      setError(e.message);
      setDeleting(false);
      setConfirmDelete(false);
    }
  };

  if (error && !student) return <div className="container"><Alert>{error}</Alert></div>;
  if (!student) return <div className="container"><Spinner /></div>;

  return (
    <div className="container stack">
      <Link className="back-link" to="/etudiants"><Icon name="back" size={16} /> Étudiants</Link>

      <div className="profile-head profile-head--cover">
        <StudentPhoto student={student} width={84} />
        <div className="profile-head__main">
          <h1>{fullName(student)}</h1>
          {portfolio?.headline && <p className="profile-head__headline">{portfolio.headline}</p>}
          <div className="profile-head__meta">
            <span className="mono">{student.matricule}</span>
            <span>{levelLabel(student.level)}</span>
            <span>{student.program || 'Filière non renseignée'}</span>
            <StatusBadge value={student.status} />
            {profile && <MaturityBadge level={profile.overallLevel} />}
          </div>
        </div>
        {isAdmin && (
          <div className="profile-head__actions">
            <Button variant="secondary" icon="edit" onClick={() => navigate(`/etudiants/${id}/modifier`)}>Modifier</Button>
            <Button variant="danger-ghost" icon="trash" onClick={() => setConfirmDelete(true)}>Supprimer</Button>
          </div>
        )}
      </div>

      {notice && <Alert tone="success">{notice} <button className="link" onClick={() => setNotice(null)}>Masquer</button></Alert>}
      {error && <Alert>{error}</Alert>}

      <div className="tabs" role="tablist">
        {TABS.map((t) => (
          <button key={t.id} role="tab" aria-selected={tab === t.id} className={`tab ${tab === t.id ? 'is-active' : ''}`} onClick={() => setTab(t.id)}>
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'profil' && (
        !portfolio ? <Spinner /> : (
          <div className="split-sheet">
            <section className="panel">
              <h3 className="panel__heading">Présentation</h3>
              <Presentation portfolio={portfolio} />
            </section>
            <section className="panel">
              <h3 className="panel__heading">Parcours</h3>
              <Timeline experiences={portfolio.experiences} />
            </section>
          </div>
        )
      )}

      {tab === 'dossier' && (
        <div className="grid-2">
          <Card title="Identité">
            <InfoList items={[
              ['Prénom', student.firstName],
              ['Nom', student.lastName],
              ['Date de naissance', formatDate(student.dateOfBirth)],
              ['Sexe', genderLabel(student.gender)]
            ]} />
          </Card>
          {isAdmin && (
            <Card title="Photo d'identité">
              <PhotoUploader student={student} own={false} endpoint={`/students/${student.id}/photo`}
                             onChange={(at) => setStudent((s) => ({ ...s, photoUpdatedAt: at }))} />
            </Card>
          )}
          <Card title="Coordonnées et compte">
            <InfoList items={[
              ['Email', student.email],
              ['Téléphone', student.phone],
              ['Compte utilisateur', student.userId ? 'Rattaché' : 'Aucun compte rattaché'],
              ['Dernière mise à jour', formatDateTime(student.updatedAt)]
            ]} />
          </Card>
          <Card title="Scolarité">
            <InfoList items={[
              ['Matricule', <span className="mono" key="m">{student.matricule}</span>],
              ['Filière', student.program],
              ['Niveau', levelLabel(student.level)],
              ['Inscrit depuis le', formatDate(student.createdAt)]
            ]} />
          </Card>
        </div>
      )}

      {tab === 'cmm' && (
        !profile ? <Spinner /> : (
          <div className="stack">
            <Card><MaturitySummary profile={profile} /></Card>
            <Card title="Maturité par cours" subtitle="Cliquez sur un cours pour voir le détail des domaines clés.">
              <CourseMaturityList courses={profile.courses} onAssess={model ? setAssessing : null} />
            </Card>
          </div>
        )
      )}

      {tab === 'qr' && (
        <Card title="QR code du profil public">
          <QrCard studentId={student.id} matricule={student.matricule} />
        </Card>
      )}

      {assessing && model && (
        <AssessmentModal
          studentId={id}
          course={assessing}
          model={model}
          onClose={() => setAssessing(null)}
          onSaved={() => { setAssessing(null); setNotice(`Évaluation du cours ${assessing.courseCode} enregistrée.`); loadCmm(); }}
        />
      )}

      {confirmDelete && (
        <Modal
          title="Supprimer ce dossier ?"
          onClose={() => setConfirmDelete(false)}
          footer={(
            <>
              <Button variant="ghost" onClick={() => setConfirmDelete(false)}>Annuler</Button>
              <Button variant="danger" icon="trash" loading={deleting} onClick={remove}>Supprimer définitivement</Button>
            </>
          )}
        >
          <p>Le dossier de <strong>{fullName(student)}</strong> ({student.matricule}) et ses évaluations CMM seront supprimés. Cette action est irréversible.</p>
        </Modal>
      )}
    </div>
  );
}
