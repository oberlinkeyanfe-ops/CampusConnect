import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthContext.jsx';
import { describeError } from '../auth/webauthn.js';
import Icon from './Icon.jsx';
import { Alert, Button } from './ui.jsx';

const DATE = new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' });

/**
 * Enregistrement d'un appareil pour la connexion biométrique.
 *
 * Deux chemins, parce que ce sont les seuls que le navigateur distingue réellement :
 * le capteur de l'appareil courant, ou un téléphone approché par QR code. Le choix entre
 * empreinte et visage appartient à l'appareil, pas au site.
 */
export default function BiometricSettings() {
  const { enrollPasskey, listPasskeys, removePasskey, passkeySupported } = useAuth();
  const [keys, setKeys] = useState(null);
  const [busy, setBusy] = useState('');
  const [message, setMessage] = useState(null);

  const refresh = useCallback(() => {
    listPasskeys().then(setKeys).catch(() => setKeys([]));
  }, [listPasskeys]);

  useEffect(() => { refresh(); }, [refresh]);

  const enroll = async (mode) => {
    setBusy(mode);
    setMessage(null);
    try {
      await enrollPasskey(mode);
      setMessage({ tone: 'success', text: 'Appareil enregistré. Vous pouvez désormais vous connecter sans mot de passe.' });
      refresh();
    } catch (error) {
      setMessage({ tone: 'warning', text: describeError(error, 'enroll') });
    } finally {
      setBusy('');
    }
  };

  const remove = async (id) => {
    setMessage(null);
    try {
      await removePasskey(id);
      refresh();
    } catch (error) {
      setMessage({ tone: 'warning', text: describeError(error) });
    }
  };

  return (
    <section className="panel panel--soft biometric">
      <div className="panel__title">
        <h3>Connexion biométrique</h3>
        <Icon name="shield" size={22} />
      </div>

      <p className="small muted">
        Connectez-vous avec l'empreinte ou le visage enregistrés sur votre appareil.
        Vos données biométriques ne quittent jamais celui-ci : le site ne reçoit qu'une clé publique.
      </p>

      {!passkeySupported ? (
        <Alert tone="warning">
          Ce navigateur ne permet pas la connexion biométrique. Utilisez une version récente de Chrome,
          Edge ou Safari, sur une adresse en https.
        </Alert>
      ) : (
        <div className="biometric__choices">
          <button type="button" className="biometric__choice" disabled={!!busy} onClick={() => enroll('phone')}>
            <Icon name="phone" size={22} />
            <span>
              <strong>Avec mon téléphone</strong>
              <small>Un QR code s'affiche : scannez-le, puis validez avec l'empreinte du téléphone. Activez le Bluetooth des deux côtés.</small>
            </span>
            <em>{busy === 'phone' ? 'En attente…' : 'Enregistrer'}</em>
          </button>
          <button type="button" className="biometric__choice" disabled={!!busy} onClick={() => enroll('device')}>
            <Icon name="fingerprint" size={22} />
            <span>
              <strong>Avec cet appareil</strong>
              <small>Capteur d'empreinte, reconnaissance faciale ou code de verrouillage de l'appareil que vous utilisez en ce moment.</small>
            </span>
            <em>{busy === 'device' ? 'En attente…' : 'Enregistrer'}</em>
          </button>
        </div>
      )}

      {message && <Alert tone={message.tone}>{message.text}</Alert>}

      {keys?.length > 0 && (
        <ul className="biometric__keys">
          {keys.map((key, index) => (
            <li key={key.id}>
              <Icon name="check" size={16} />
              <span>Appareil {index + 1} · enregistré le {DATE.format(new Date(key.createdAt))}</span>
              <Button type="button" variant="ghost" onClick={() => remove(key.id)}>Retirer</Button>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
