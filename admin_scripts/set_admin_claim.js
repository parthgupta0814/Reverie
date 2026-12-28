/**
 * Optional server-side Firebase Admin SDK helper script to assign the `{ admin: true }`
 * custom claim to the designated Reverie administrator account.
 *
 * SECURITY:
 * - Never commit service account JSON keys into this repository.
 * - Never bundle Admin SDK credentials inside the Android application.
 * - Run locally or in a secure server environment with GOOGLE_APPLICATION_CREDENTIALS set.
 *
 * Usage:
 *   npm install firebase-admin
 *   GOOGLE_APPLICATION_CREDENTIALS=/path/to/serviceAccountKey.json node admin_scripts/set_admin_claim.js
 */

const admin = require("firebase-admin");

const ADMIN_EMAIL = "parthgupta0814@gmail.com";

async function main() {
  if (!process.env.GOOGLE_APPLICATION_CREDENTIALS) {
    console.error("Missing GOOGLE_APPLICATION_CREDENTIALS environment variable.");
    process.exit(1);
  }

  admin.initializeApp({
    credential: admin.credential.applicationDefault(),
  });

  const user = await admin.auth().getUserByEmail(ADMIN_EMAIL);
  await admin.auth().setCustomUserClaims(user.uid, { admin: true });

  console.log(`Assigned { admin: true } custom claim to ${ADMIN_EMAIL} (uid: ${user.uid}).`);
  console.log("Have the admin sign out and sign back in on the app to refresh their ID token.");
  process.exit(0);
}

main().catch((err) => {
  console.error("Failed to assign admin custom claim:", err.message || err);
  process.exit(1);
});
