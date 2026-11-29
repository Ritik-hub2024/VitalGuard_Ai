import { initializeApp, getApps } from 'firebase/app';
import { getAuth, connectAuthEmulator } from 'firebase/auth';
import { getFirestore, connectFirestoreEmulator } from 'firebase/firestore';

const firebaseConfig = {
  apiKey: "AIzaSyAy43AXmUUWjb3u_NaLYjQ40bR2M1m6CWY",
  authDomain: "gen-lang-client-0099947007.firebaseapp.com",
  projectId: "gen-lang-client-0099947007",
  storageBucket: "gen-lang-client-0099947007.firebasestorage.app",
  appId: "1:685979250423:web:vitalguard-web-client"
};

const app = getApps().length === 0 ? initializeApp(firebaseConfig) : getApps()[0];

export const auth = getAuth(app);
export const db = getFirestore(app);

// Use local Firebase emulator if window environment flags emulator mode
if (window.location.hostname === 'localhost' && window.location.port === '8085') {
  try {
    connectAuthEmulator(auth, 'http://127.0.0.1:9099');
    connectFirestoreEmulator(db, '127.0.0.1', 8085);
  } catch (e) {
    console.warn('Firebase emulator connection skipped or already initialized:', e);
  }
}
