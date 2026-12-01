import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, setUnauthorizedHandler, tokenStore } from '../api/client.js';
import { create, get, supported } from '@github/webauthn-json';

const AuthContext = createContext(null);

function decode(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(payload).split('').map((c) => `%${c.charCodeAt(0).toString(16).padStart(2, '0')}`).join('')
    );
    return JSON.parse(json);
  } catch {
    return null;
  }
}

function sessionFrom(token) {
  const claims = token ? decode(token) : null;
  if (!claims || (claims.exp && claims.exp * 1000 < Date.now())) return null;
  return {
    token,
    userId: claims.sub,
    role: claims.role,
    email: claims.email,
    name: claims.name || claims.email
  };
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(() => sessionFrom(tokenStore.get()));
  const [expired, setExpired] = useState(false);

  const open = useCallback((token) => {
    const next = sessionFrom(token);
    if (!next) throw new Error('Jeton reçu invalide.');
    tokenStore.set(token);
    setExpired(false);
    setSession(next);
    return next;
  }, []);

  const logout = useCallback(() => {
    tokenStore.clear();
    setSession(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      tokenStore.clear();
      setExpired(true);
      setSession(null);
    });
  }, []);

  const value = useMemo(() => ({
    session,
    expired,
    isStaff: session?.role === 'ADMIN' || session?.role === 'LECTURER',
    isAdmin: session?.role === 'ADMIN',
    isStudent: session?.role === 'STUDENT',

    login: async (email, password) => {
      const response = await api.post('/auth/login', { email, password }, { auth: false });
      return open(response.accessToken);
    },

    register: async (firstName, lastName, email, password) => {
      const response = await api.post('/auth/register', {
        firstName,
        lastName,
        email,
        password
      }, { auth: false });
      return open(response.accessToken);
    },

    registerWithPasskey: async (firstName, lastName, email, password) => {
      if (!supported()) throw new Error('Votre navigateur ne prend pas en charge les passkeys.');

      const options = await api.post('/auth/passkey/register/options', {
        firstName, lastName, email, password
      }, { auth: false });

      const parsedOptions =
        typeof options.options === 'string'
          ? JSON.parse(options.options)
          : options.options;

      const publicKeyOptions = parsedOptions.publicKey
        ? parsedOptions
        : { publicKey: parsedOptions };

      const credential = await create(publicKeyOptions);

      const response = await api.post('/auth/passkey/register/verify', {
        challengeId: options.challengeId,
        credential
      }, { auth: false });

      return open(response.accessToken);
    },

    enrollPasskey: async () => {
      if (!supported()) {
        throw new Error('Votre navigateur ne prend pas en charge les passkeys.');
      }

      const options = await api.post('/auth/passkey/enroll/options', {});
      const parsedOptions =
        typeof options.options === 'string'
          ? JSON.parse(options.options)
          : options.options;

      const publicKeyOptions = parsedOptions.publicKey
        ? parsedOptions
        : { publicKey: parsedOptions };

      const credential = await create(publicKeyOptions);

      const response = await api.post('/auth/passkey/enroll/verify', {
        challengeId: options.challengeId,
        credential
      });

      if (!response?.success) {
        throw new Error("L'enregistrement de la passkey n'a pas été confirmé.");
      }

      return true;
    },

    loginWithPasskey: async (email) => {
      if (!supported()) throw new Error('Votre navigateur ne prend pas en charge les passkeys.');

      const options = await api.post('/auth/passkey/login/options', {
        email
      }, { auth: false });

      const parsedOptions =
        typeof options.options === 'string'
          ? JSON.parse(options.options)
          : options.options;

      const publicKeyOptions = parsedOptions.publicKey
        ? parsedOptions
        : { publicKey: parsedOptions };

      const credential = await get(publicKeyOptions);

      const response = await api.post('/auth/passkey/login/verify', {
        challengeId: options.challengeId,
        credential
      }, { auth: false });

      return open(response.accessToken);
    },

    passkeySupported: supported(),

    demoLogin: async (userId) => {
      const response = await api.post('/demo/token', { userId }, { auth: false });
      return open(response.accessToken);
    },

    logout
  }), [session, expired, open, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}

export function homePath(role) {
  if (role === 'STUDENT') return '/mon-espace';
  return role === 'LECTURER' ? '/enseignant' : '/scolarite';
}
