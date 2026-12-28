import { cert, getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';

export interface VerifiedUser {
  uid: string;
  email?: string;
  isAdmin: boolean;
}

export class AuthError extends Error {
  public readonly statusCode = 401;
  constructor(message: string) {
    super(message);
    this.name = 'AuthError';
  }
}

export type TokenVerifier = (token: string) => Promise<Record<string, unknown>>;

function getDefaultVerifier(): TokenVerifier {
  if (getApps().length === 0) {
    const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
    if (!raw) {
      throw new Error('FIREBASE_SERVICE_ACCOUNT_JSON is not configured on server.');
    }
    const parsed = JSON.parse(raw);
    initializeApp({ credential: cert(parsed) });
  }
  return async (token: string) => {
    const decoded = await getAuth().verifyIdToken(token);
    return decoded as unknown as Record<string, unknown>;
  };
}

export async function verifyFirebaseToken(
  authHeader: string | undefined,
  verifier?: TokenVerifier,
): Promise<VerifiedUser> {
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    throw new AuthError('Missing or invalid Authorization Bearer token.');
  }
  const token = authHeader.slice('Bearer '.length).trim();
  if (!token) {
    throw new AuthError('Empty Firebase ID token.');
  }

  try {
    const fn = verifier ?? getDefaultVerifier();
    const decoded = await fn(token);
    const uid = typeof decoded.uid === 'string' ? decoded.uid : '';
    if (!uid) throw new AuthError('Token missing uid.');
    return {
      uid,
      email: typeof decoded.email === 'string' ? decoded.email : undefined,
      isAdmin: decoded.admin === true,
    };
  } catch (err) {
    if (err instanceof AuthError) throw err;
    throw new AuthError('Firebase ID token verification failed.');
  }
}
