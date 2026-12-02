const PIN_HASH_KEY = 'mt_pwa_pin_hash_v1';
const WEBAUTHN_CRED_KEY = 'mt_pwa_webauthn_cred_v1';

function hashPin(pin) {
  let h = 2166136261;
  const s = `mt-salt-${pin}-v1`;
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return (h >>> 0).toString(16);
}

export function hasCustomPin() {
  try {
    return !!localStorage.getItem(PIN_HASH_KEY);
  } catch {
    return false;
  }
}

export function setCustomPin(pin) {
  try {
    if (!pin) {
      localStorage.removeItem(PIN_HASH_KEY);
    } else {
      localStorage.setItem(PIN_HASH_KEY, hashPin(String(pin).slice(0, 4)));
    }
  } catch {
    // Ignore
  }
}

export function verifyCustomPin(pin) {
  try {
    const saved = localStorage.getItem(PIN_HASH_KEY);
    if (!saved) return false;
    return saved === hashPin(String(pin).slice(0, 4));
  } catch {
    return false;
  }
}

function bufToB64(buf) {
  const bytes = new Uint8Array(buf);
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin);
}

function b64ToBuf(b64) {
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes.buffer;
}

export async function isPlatformBiometricSupported() {
  try {
    if (!window.isSecureContext || typeof PublicKeyCredential === 'undefined') return false;
    if (typeof PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable !== 'function') return false;
    return await PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable();
  } catch {
    return false;
  }
}

export function hasRegisteredBiometricPasskey() {
  try {
    return !!localStorage.getItem(WEBAUTHN_CRED_KEY);
  } catch {
    return false;
  }
}

export async function registerBiometricPasskey() {
  const challenge = new Uint8Array(32);
  crypto.getRandomValues(challenge);
  const userId = new Uint8Array(16);
  crypto.getRandomValues(userId);

  const cred = await navigator.credentials.create({
    publicKey: {
      challenge,
      rp: { name: 'MoneyTracker PWA' },
      user: {
        id: userId,
        name: 'moneytracker-local',
        displayName: 'MoneyTracker Local User'
      },
      pubKeyCredParams: [
        { type: 'public-key', alg: -7 },
        { type: 'public-key', alg: -257 }
      ],
      authenticatorSelection: {
        authenticatorAttachment: 'platform',
        userVerification: 'required'
      },
      timeout: 60000
    }
  });
  if (!cred || !cred.rawId) throw new Error('Biometric registration cancelled');
  localStorage.setItem(WEBAUTHN_CRED_KEY, bufToB64(cred.rawId));
  return true;
}

export function clearBiometricPasskey() {
  try {
    localStorage.removeItem(WEBAUTHN_CRED_KEY);
  } catch {
    // Ignore
  }
}

export async function verifyBiometricPasskey() {
  const rawIdB64 = localStorage.getItem(WEBAUTHN_CRED_KEY);
  if (!rawIdB64) throw new Error('No biometric key enrolled');
  const challenge = new Uint8Array(32);
  crypto.getRandomValues(challenge);
  const assertion = await navigator.credentials.get({
    publicKey: {
      challenge,
      allowCredentials: [{ type: 'public-key', id: b64ToBuf(rawIdB64) }],
      userVerification: 'required',
      timeout: 60000
    }
  });
  if (!assertion) throw new Error('Biometric verification failed');
  return true;
}
