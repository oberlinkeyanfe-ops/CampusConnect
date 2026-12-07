import { useEffect, useState } from 'react';
import { api } from '../api/client.js';

/**
 * Photo d'identité d'un étudiant, au format 35 × 45.
 *
 * L'image est privée : elle se charge avec le jeton de session, pas par une simple balise <img>.
 * `version` (date du dernier dépôt) sert de clé de rafraîchissement ; sans photo, on affiche
 * les initiales plutôt qu'une silhouette générique.
 */
export default function StudentPhoto({ student, own = false, publicToken, width = 96, className = '' }) {
  const [url, setUrl] = useState(null);
  const version = student?.photoUpdatedAt;
  const hasPhoto = publicToken ? true : !!version;

  useEffect(() => {
    if (!student || !hasPhoto) { setUrl(null); return undefined; }
    let objectUrl;
    let cancelled = false;
    const path = publicToken
      ? `/students/public/photo/${publicToken}`
      : own ? '/students/me/photo' : `/students/${student.id}/photo`;
    api.blob(`${path}?v=${encodeURIComponent(version ?? '')}`, publicToken ? { auth: false } : undefined)
      .then((blob) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(blob);
        setUrl(objectUrl);
      })
      .catch(() => { if (!cancelled) setUrl(null); });
    return () => { cancelled = true; if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [student?.id, version, own, publicToken, hasPhoto]);

  const initials = `${student?.firstName?.[0] ?? ''}${student?.lastName?.[0] ?? ''}`.toUpperCase();
  const style = { width, height: Math.round(width * 45 / 35) };

  return (
    <span className={`idphoto ${url ? '' : 'idphoto--empty'} ${className}`} style={style}>
      {url
        ? <img src={url} alt={`Photo de ${student.firstName} ${student.lastName}`} />
        : <span aria-hidden="true">{initials || '—'}</span>}
    </span>
  );
}
