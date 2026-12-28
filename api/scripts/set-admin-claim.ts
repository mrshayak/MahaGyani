/**
 * One-shot script to grant Firebase Custom Claim `{ admin: true }` without hardcoding
 * any admin email inside source code or Firestore Security Rules.
 *
 * Usage (PowerShell):
 *   $env:FIREBASE_SERVICE_ACCOUNT_JSON = Get-Content service-account.json -Raw
 *   $env:ADMIN_EMAIL = "your-admin@example.com"
 *   npx tsx scripts/set-admin-claim.ts
 */
import { cert, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';

async function main() {
  const email = process.env.ADMIN_EMAIL?.trim();
  const saRaw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON?.trim();

  if (!email || !saRaw) {
    console.error('Missing ADMIN_EMAIL or FIREBASE_SERVICE_ACCOUNT_JSON environment variable.');
    process.exit(1);
  }

  initializeApp({ credential: cert(JSON.parse(saRaw)) });
  const auth = getAuth();
  const user = await auth.getUserByEmail(email);
  await auth.setCustomUserClaims(user.uid, { ...(user.customClaims ?? {}), admin: true });
  console.log(`Granted admin: true custom claim to uid=${user.uid} (${email}). User must sign out & sign in once to refresh ID token.`);
}

main().catch((err) => {
  console.error('Failed to set admin claim:', err);
  process.exit(1);
});
