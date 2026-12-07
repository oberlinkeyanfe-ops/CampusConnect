const TOKEN_KEY = 'cc.token';

// Base de l'API. Vide par defaut : les appels restent relatifs (/api/...) et sont relayes
// par Nginx en local, ou par la regle de reecriture de l'hebergeur. Renseigner VITE_API_BASE
// (ex. https://campusconnect-gateway-9uhz.onrender.com) pour appeler la Gateway directement.
const API_BASE = (import.meta.env?.VITE_API_BASE ?? '').replace(/\/$/, '');

export const tokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (token) => sessionStorage.setItem(TOKEN_KEY, token),
  clear: () => sessionStorage.removeItem(TOKEN_KEY)
};

const MESSAGES = {
  400: 'Les informations saisies sont invalides.',
  401: 'Votre session a expiré. Reconnectez-vous.',
  403: "Vous n'avez pas les droits pour cette action.",
  404: 'Élément introuvable.',
  409: 'Cette opération entre en conflit avec les données existantes.',
  502: 'Le service est momentanément indisponible.',
  503: 'Le service est momentanément indisponible.',
  504: 'Le service ne répond pas.'
};

export class ApiError extends Error {
  constructor(status, message, fields = {}, code) {
    super(message);
    this.status = status;
    this.fields = fields;
    this.code = code;
  }
}

let onUnauthorized = () => {};
export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}

async function request(method, path, { body, auth = true, raw = false } = {}) {
  const headers = { Accept: raw ? '*/*' : 'application/json' };
  // Un FormData (envoi de fichier) fixe lui-même son Content-Type, frontière multipart comprise.
  const form = typeof FormData !== 'undefined' && body instanceof FormData;
  if (body !== undefined && !form) headers['Content-Type'] = 'application/json';
  const token = tokenStore.get();
  if (auth && token) headers.Authorization = `Bearer ${token}`;

  let response;
  try {
    response = await fetch(`${API_BASE}/api${path}`, { method, headers, body: body === undefined ? undefined : form ? body : JSON.stringify(body) });
  } catch {
    throw new ApiError(0, 'Impossible de joindre le serveur. Vérifiez que le service est démarré.');
  }

  if (response.status === 401 && auth && token) onUnauthorized();

  if (!response.ok) {
    let problem = {};
    try {
      problem = await response.json();
    } catch {
      /* corps vide ou non JSON */
    }
    // Le Service Étudiant répond en RFC 7807 (detail) ; l'Auth Service en erreur Spring (message).
    const reason = problem.detail
      || (problem.message && !/^(No message available|Unauthorized|Forbidden|Bad Request)$/i.test(problem.message)
        ? problem.message : null);
    const explicit = response.status === 400 || response.status === 409 || path.startsWith('/auth/');
    const message = explicit
      ? reason || MESSAGES[response.status] || `Erreur ${response.status}`
      : MESSAGES[response.status] || reason || `Erreur ${response.status}`;
    throw new ApiError(response.status, message, problem.errors || {}, problem.code);
  }

  if (raw) return response.blob();
  if (response.status === 204) return null;
  const text = await response.text();
  return text ? JSON.parse(text) : null;
}

export const api = {
  get: (path, options) => request('GET', path, options),
  post: (path, body, options) => request('POST', path, { ...options, body }),
  put: (path, body, options) => request('PUT', path, { ...options, body }),
  patch: (path, body, options) => request('PATCH', path, { ...options, body }),
  del: (path, options) => request('DELETE', path, options),
  blob: (path, options) => request('GET', path, { ...options, raw: true })
};

export function query(params) {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, value);
  });
  const text = search.toString();
  return text ? `?${text}` : '';
}
