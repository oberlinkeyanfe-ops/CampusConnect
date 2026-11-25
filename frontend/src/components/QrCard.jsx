import { useEffect, useState } from 'react';
import { api } from '../api/client.js';
import Icon from './Icon.jsx';
import { Alert, Button, Spinner } from './ui.jsx';

/** Carte du QR code : il ouvre le profil CMM public de l'etudiant, sans connexion. */
export default function QrCard({ studentId, matricule }) {
  const [image, setImage] = useState(null);
  const [url, setUrl] = useState('');
  const [error, setError] = useState(null);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let objectUrl;
    Promise.all([api.blob(`/students/${studentId}/qrcode?size=360`), api.get(`/students/${studentId}/qrcode/payload`)])
      .then(([blob, payload]) => {
        objectUrl = URL.createObjectURL(blob);
        setImage(objectUrl);
        setUrl(payload.url);
      })
      .catch((e) => setError(e.message));
    return () => objectUrl && URL.revokeObjectURL(objectUrl);
  }, [studentId]);

  const copy = async () => {
    await navigator.clipboard.writeText(url);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  if (error) return <Alert>{error}</Alert>;
  if (!image) return <Spinner label="Génération du QR code" />;

  return (
    <div className="qr">
      <img src={image} alt={`QR code du profil CMM de ${matricule}`} width="220" height="220" />
      <div className="qr__info">
        <p>Scannez ce code avec un téléphone pour ouvrir le <strong>profil de maturité public</strong>. Les coordonnées personnelles n'y apparaissent pas.</p>
        <code className="qr__url">{url}</code>
        <div className="qr__actions">
          <a className="btn btn--secondary" href={image} download={`qrcode-${matricule}.png`}>
            <Icon name="download" size={16} /><span>Télécharger</span>
          </a>
          <Button variant="ghost" icon={copied ? 'check' : 'link'} onClick={copy}>{copied ? 'Lien copié' : 'Copier le lien'}</Button>
          <a className="btn btn--ghost" href={url} target="_blank" rel="noreferrer">
            <Icon name="next" size={16} /><span>Ouvrir</span>
          </a>
        </div>
      </div>
    </div>
  );
}
