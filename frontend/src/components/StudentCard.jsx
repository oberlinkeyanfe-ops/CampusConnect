import { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import { fullName, levelLabel } from '../lib/format.js';
import { LogoMark } from './Logo.jsx';
import StudentPhoto from './StudentPhoto.jsx';

/** Carte d'etudiant : identite universitaire et QR code du profil public. */
export default function StudentCard({ student, own = false }) {
  const [qr, setQr] = useState(null);

  useEffect(() => {
    let url;
    api.blob(`/students/${student.id}/qrcode?size=240`).then((blob) => {
      url = URL.createObjectURL(blob);
      setQr(url);
    }).catch(() => {});
    return () => url && URL.revokeObjectURL(url);
  }, [student.id]);

  return (
    <div className="idcard">
      <div className="idcard__top">
        <LogoMark size={28} />
        <div>
          <strong>CampusConnect · Faculté des Sciences</strong>
          <span>Carte d'étudiant {new Date().getFullYear()}–{new Date().getFullYear() + 1} · démonstration</span>
        </div>
      </div>
      <div className="idcard__body">
        <StudentPhoto student={student} own={own} width={84} className="idcard__photo" />
        <div className="idcard__info">
          <span className="idcard__label">Nom</span>
          <strong className="idcard__name">{fullName(student)}</strong>
          <span className="idcard__label">Matricule</span>
          <strong className="num">{student.matricule}</strong>
          <span className="idcard__label">Formation</span>
          <span>{levelLabel(student.level)}{student.program ? `, ${student.program}` : ''}</span>
        </div>
        <div className="idcard__qr">{qr ? <img src={qr} alt="QR code du profil public" /> : <span className="spinner" />}</div>
      </div>
    </div>
  );
}
