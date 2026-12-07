import { useEffect, useRef, useState } from 'react';
import { api } from '../api/client.js';
import Icon from './Icon.jsx';
import StudentPhoto from './StudentPhoto.jsx';
import { Alert, Button } from './ui.jsx';

// Format d'une photo d'identité : 35 × 45 mm, soit 413 × 531 px à 300 points par pouce.
const WIDTH = 413;
const HEIGHT = 531;
const RATIO = WIDTH / HEIGHT;
const MIN_SOURCE_HEIGHT = 385;

const CODES = {
  PHOTO_TOO_LARGE: 'La photo dépasse 3 Mo.',
  PHOTO_TOO_SMALL: 'La photo est trop petite pour être imprimée sur une carte.',
  PHOTO_BAD_RATIO: "La photo n'est pas au format d'une photo d'identité.",
  PHOTO_UNSUPPORTED: 'Format non accepté : choisissez une photo JPEG ou PNG.',
  PHOTO_UNREADABLE: 'Le fichier est illisible ou endommagé.',
  PHOTO_EMPTY: 'Aucun fichier reçu.'
};

function loadImage(file) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const image = new Image();
    image.onload = () => resolve({ image, url });
    image.onerror = () => { URL.revokeObjectURL(url); reject(new Error('unreadable')); };
    image.src = url;
  });
}

/** Zone de l'image d'origine conservée : toute la largeur ou toute la hauteur, au ratio 35 × 45. */
function cropBox(image, position) {
  const sourceRatio = image.naturalWidth / image.naturalHeight;
  if (sourceRatio > RATIO) {
    const width = image.naturalHeight * RATIO;
    return { x: (image.naturalWidth - width) * position, y: 0, width, height: image.naturalHeight };
  }
  const height = image.naturalWidth / RATIO;
  return { x: 0, y: (image.naturalHeight - height) * position, width: image.naturalWidth, height };
}

/**
 * Dépôt de la photo d'identité.
 *
 * Le recadrage au format 35 × 45 se fait dans le navigateur : l'étudiant choisit n'importe quelle
 * photo, ajuste le cadrage, et c'est une image déjà conforme qui part vers le serveur — lequel
 * revérifie tout de son côté.
 */
export default function PhotoUploader({ student, endpoint = '/students/me/photo', own = true, onChange }) {
  const input = useRef(null);
  const canvas = useRef(null);
  const [draft, setDraft] = useState(null);
  const [position, setPosition] = useState(0.25);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState(null);

  useEffect(() => () => { if (draft) URL.revokeObjectURL(draft.url); }, [draft]);

  useEffect(() => {
    if (!draft || !canvas.current) return;
    const box = cropBox(draft.image, position);
    const context = canvas.current.getContext('2d');
    context.fillStyle = '#fff';
    context.fillRect(0, 0, WIDTH, HEIGHT);
    context.imageSmoothingQuality = 'high';
    context.drawImage(draft.image, box.x, box.y, box.width, box.height, 0, 0, WIDTH, HEIGHT);
  }, [draft, position]);

  const choose = async (event) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;
    setMessage(null);
    if (!/^image\/(jpeg|png)$/.test(file.type)) {
      setMessage({ tone: 'warning', text: CODES.PHOTO_UNSUPPORTED });
      return;
    }
    try {
      const loaded = await loadImage(file);
      if (cropBox(loaded.image, 0).height < MIN_SOURCE_HEIGHT) {
        URL.revokeObjectURL(loaded.url);
        setMessage({ tone: 'warning', text: CODES.PHOTO_TOO_SMALL });
        return;
      }
      setPosition(loaded.image.naturalWidth / loaded.image.naturalHeight > RATIO ? 0.5 : 0.25);
      setDraft(loaded);
    } catch {
      setMessage({ tone: 'warning', text: CODES.PHOTO_UNREADABLE });
    }
  };

  const save = async () => {
    setBusy(true);
    setMessage(null);
    try {
      const blob = await new Promise((resolve) => canvas.current.toBlob(resolve, 'image/jpeg', 0.9));
      const form = new FormData();
      form.append('file', blob, 'photo.jpg');
      const result = await api.put(endpoint, form);
      setDraft(null);
      setMessage({ tone: 'success', text: 'Photo enregistrée.' });
      onChange?.(result.photoUpdatedAt);
    } catch (error) {
      setMessage({ tone: 'warning', text: CODES[error.code] ?? error.message });
    } finally {
      setBusy(false);
    }
  };

  const remove = async () => {
    setBusy(true);
    setMessage(null);
    try {
      await api.del(endpoint);
      onChange?.(null);
    } catch (error) {
      setMessage({ tone: 'warning', text: error.message });
    } finally {
      setBusy(false);
    }
  };

  const landscape = draft && draft.image.naturalWidth / draft.image.naturalHeight > RATIO;

  return (
    <div className="photo-uploader">
      <div className="photo-uploader__frame">
        {draft
          ? <canvas ref={canvas} width={WIDTH} height={HEIGHT} className="idphoto idphoto--canvas" aria-label="Aperçu du recadrage" />
          : <StudentPhoto student={student} own={own} width={132} />}
      </div>

      <div className="photo-uploader__side">
        <input ref={input} type="file" accept="image/jpeg,image/png" hidden onChange={choose} />

        {draft ? (
          <>
            <label className="photo-uploader__slider">
              <span>{landscape ? 'Cadrage horizontal' : 'Cadrage vertical'}</span>
              <input type="range" min="0" max="1" step="0.01" value={position}
                     onChange={(e) => setPosition(Number(e.target.value))} />
            </label>
            <div className="photo-uploader__actions">
              <Button type="button" loading={busy} onClick={save}>Enregistrer la photo</Button>
              <Button type="button" variant="ghost" disabled={busy} onClick={() => setDraft(null)}>Annuler</Button>
            </div>
          </>
        ) : (
          <>
            <ul className="photo-uploader__rules">
              <li>Visage de face, tête nue, fond clair et uni</li>
              <li>Photo récente, nette, sans filtre</li>
              <li>JPEG ou PNG, 3 Mo au plus</li>
            </ul>
            <div className="photo-uploader__actions">
              <Button type="button" variant="secondary" disabled={busy} onClick={() => input.current.click()}>
                <Icon name="plus" size={16} /> {student?.photoUpdatedAt ? 'Changer la photo' : 'Choisir une photo'}
              </Button>
              {student?.photoUpdatedAt && (
                <Button type="button" variant="ghost" disabled={busy} onClick={remove}>Retirer</Button>
              )}
            </div>
          </>
        )}

        {message && <Alert tone={message.tone}>{message.text}</Alert>}
        <p className="small muted">
          La photo est recadrée au format 35 × 45 mm. Les données cachées du fichier d'origine
          (date, appareil, position) ne sont pas conservées.
        </p>
      </div>
    </div>
  );
}
