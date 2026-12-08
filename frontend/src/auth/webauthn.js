// Cérémonies WebAuthn : conversion des options reçues du serveur, appel du navigateur,
// sérialisation de la réponse. Aucune dépendance : les navigateurs récents savent faire
// la conversion eux-mêmes, et un repli manuel couvre les autres.

const fromB64url = (value) => {
  const padded = value.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((value.length + 3) % 4);
  return Uint8Array.from(atob(padded), (c) => c.charCodeAt(0)).buffer;
};

const toB64url = (buffer) => {
  let binary = '';
  new Uint8Array(buffer).forEach((b) => { binary += String.fromCharCode(b); });
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
};

export const supported = () =>
  typeof window !== 'undefined'
  && window.isSecureContext
  && typeof window.PublicKeyCredential === 'function'
  && !!navigator.credentials;

/** Le serveur renvoie les options sous forme de chaîne JSON, enveloppées ou non dans `publicKey`. */
function unwrap(serverOptions) {
  const parsed = typeof serverOptions === 'string' ? JSON.parse(serverOptions) : serverOptions;
  return parsed.publicKey ?? parsed;
}

/**
 * Mode d'authentification demandé par l'utilisateur.
 *  - `device` : le capteur de l'appareil courant (Windows Hello, Touch ID, empreinte Android).
 *  - `phone`  : un téléphone, via QR code et Bluetooth, quand l'ordinateur n'a pas de capteur.
 * Le navigateur ne permet pas de choisir entre empreinte et visage : c'est l'appareil qui décide.
 */
function applyMode(json, mode, creating) {
  const options = { ...json };
  if (mode === 'phone') {
    options.hints = ['hybrid'];
    if (creating) {
      options.authenticatorSelection = { ...options.authenticatorSelection, authenticatorAttachment: 'cross-platform' };
    }
  } else if (mode === 'device') {
    options.hints = ['client-device'];
    if (creating) {
      options.authenticatorSelection = { ...options.authenticatorSelection, authenticatorAttachment: 'platform' };
    }
  }
  return options;
}

function decodeCreation(json) {
  if (PublicKeyCredential.parseCreationOptionsFromJSON) return PublicKeyCredential.parseCreationOptionsFromJSON(json);
  return {
    ...json,
    challenge: fromB64url(json.challenge),
    user: { ...json.user, id: fromB64url(json.user.id) },
    excludeCredentials: (json.excludeCredentials ?? []).map((c) => ({ ...c, id: fromB64url(c.id) }))
  };
}

function decodeRequest(json) {
  if (PublicKeyCredential.parseRequestOptionsFromJSON) return PublicKeyCredential.parseRequestOptionsFromJSON(json);
  return {
    ...json,
    challenge: fromB64url(json.challenge),
    allowCredentials: (json.allowCredentials ?? []).map((c) => ({ ...c, id: fromB64url(c.id) }))
  };
}

function encode(credential) {
  if (typeof credential.toJSON === 'function') return credential.toJSON();
  const r = credential.response;
  const response = { clientDataJSON: toB64url(r.clientDataJSON) };
  if (r.attestationObject) {
    response.attestationObject = toB64url(r.attestationObject);
    response.transports = r.getTransports?.() ?? [];
  } else {
    response.authenticatorData = toB64url(r.authenticatorData);
    response.signature = toB64url(r.signature);
    if (r.userHandle) response.userHandle = toB64url(r.userHandle);
  }
  return {
    id: credential.id,
    rawId: toB64url(credential.rawId),
    type: credential.type,
    authenticatorAttachment: credential.authenticatorAttachment ?? undefined,
    response,
    clientExtensionResults: credential.getClientExtensionResults?.() ?? {}
  };
}

/** Enregistre une nouvelle clé et renvoie la réponse à transmettre au serveur. */
export async function createCredential(serverOptions, mode) {
  const json = applyMode(unwrap(serverOptions), mode, true);
  const credential = await navigator.credentials.create({ publicKey: decodeCreation(json) });
  if (!credential) throw new DOMException('Aucune clé créée', 'NotAllowedError');
  return encode(credential);
}

/** Demande une signature avec une clé existante. */
export async function getCredential(serverOptions, mode, timeout = 60000) {
  const json = applyMode(unwrap(serverOptions), mode, false);
  json.timeout = timeout;
  const credential = await navigator.credentials.get({ publicKey: decodeRequest(json) });
  if (!credential) throw new DOMException('Aucune clé présentée', 'NotAllowedError');
  return encode(credential);
}

/** Message lisible pour une erreur de cérémonie ou une réponse du serveur. */
export function describeError(error, action = 'enroll') {
  switch (error?.name) {
    case 'NotAllowedError':
      return 'Opération annulée ou délai dépassé. Vous pouvez réessayer.';
    case 'InvalidStateError':
      return 'Cet appareil est déjà enregistré pour votre compte.';
    case 'SecurityError':
      return "Ce site n'est pas autorisé à utiliser la biométrie depuis cette adresse.";
    case 'NotSupportedError':
      return "Cet appareil ne propose pas de méthode de vérification compatible.";
    case 'AbortError':
      return 'Opération interrompue.';
    default:
  }
  if (action === 'login' && error?.status === 401) {
    return error.message && error.message !== 'Unauthorized'
      ? error.message
      : "Aucune clé valide pour ce compte. Connectez-vous avec votre mot de passe.";
  }
  return error?.message || "La vérification n'a pas abouti.";
}
