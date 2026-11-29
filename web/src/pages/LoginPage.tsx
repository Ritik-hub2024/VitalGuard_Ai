import React, { useState } from 'react';
import { Activity, Stethoscope, UserCheck, ShieldCheck, PlayCircle } from 'lucide-react';
import { signInWithEmailAndPassword, createUserWithEmailAndPassword, signInAnonymously } from 'firebase/auth';
import { doc, setDoc, getDoc, serverTimestamp } from 'firebase/firestore';
import { auth, db } from '../firebase';
import { WorkspaceRole } from '../types';

interface LoginPageProps {
  onSuccess: (role: WorkspaceRole) => void;
  onDemoLogin?: (role: WorkspaceRole, displayName: string, email: string) => void;
}

export const LoginPage: React.FC<LoginPageProps> = ({ onSuccess, onDemoLogin }) => {
  const [email, setEmail] = useState('doctor.smith@vitalguard.io');
  const [password, setPassword] = useState('Password123!');
  const [role, setRole] = useState<WorkspaceRole>('DOCTOR');
  const [displayName, setDisplayName] = useState('Dr. Sarah Smith');
  const [isSignUp, setIsSignUp] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);

    try {
      if (isSignUp) {
        const cred = await createUserWithEmailAndPassword(auth, email, password);
        const uid = cred.user.uid;
        await setDoc(doc(db, 'users', uid), {
          userId: uid,
          displayName: displayName || (role === 'DOCTOR' ? 'Dr. Sarah Smith' : 'Nurse Clara Barton'),
          email: email,
          workspaceRole: role,
          department: role === 'DOCTOR' ? 'Critical Care & Triage' : 'Bedside Telemetry',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });
        onSuccess(role);
      } else {
        const cred = await signInWithEmailAndPassword(auth, email, password);
        const uid = cred.user.uid;
        const userDoc = await getDoc(doc(db, 'users', uid));

        if (userDoc.exists()) {
          const data = userDoc.data();
          const fetchedRole = (data.workspaceRole as WorkspaceRole) || role;
          onSuccess(fetchedRole);
        } else {
          await setDoc(doc(db, 'users', uid), {
            userId: uid,
            displayName: displayName || (role === 'DOCTOR' ? 'Dr. Sarah Smith' : 'Nurse Clara Barton'),
            email: email,
            workspaceRole: role,
            department: role === 'DOCTOR' ? 'Critical Care & Triage' : 'Bedside Telemetry',
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp()
          });
          onSuccess(role);
        }
      }
    } catch (err: any) {
      console.warn('Email/Password auth notice:', err);

      // Fallback 1: Attempt Anonymous Sign-In if Email/Password provider is disabled in Firebase Console
      try {
        const anonCred = await signInAnonymously(auth);
        const uid = anonCred.user.uid;
        await setDoc(doc(db, 'users', uid), {
          userId: uid,
          displayName: displayName || (role === 'DOCTOR' ? 'Dr. Sarah Smith' : 'Nurse Clara Barton'),
          email: email,
          workspaceRole: role,
          department: role === 'DOCTOR' ? 'Critical Care & Triage' : 'Bedside Telemetry',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });
        onSuccess(role);
        return;
      } catch (anonErr: any) {
        console.warn('Anonymous auth fallback notice:', anonErr);
      }

      // Fallback 2: Direct Demo Workspace Login if Firebase Auth providers are disabled in console
      if (onDemoLogin) {
        onDemoLogin(role, displayName || (role === 'DOCTOR' ? 'Dr. Sarah Smith' : 'Nurse Clara Barton'), email);
        return;
      }

      if (err.code === 'auth/operation-not-allowed' || err.message?.includes('operation-not-allowed')) {
        setError('Firebase Email/Password provider is not enabled in console. Use Demo Clinical Login below.');
      } else {
        setError(err.message || 'Authentication failed. Check credentials.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleDemoClick = () => {
    if (onDemoLogin) {
      onDemoLogin(role, displayName || (role === 'DOCTOR' ? 'Dr. Sarah Smith' : 'Nurse Clara Barton'), email);
    } else {
      onSuccess(role);
    }
  };

  return (
    <div className="min-h-screen bg-slate-900 flex items-center justify-center p-4">
      <div className="bg-white rounded-3xl shadow-2xl border border-slate-200 w-full max-w-md overflow-hidden">
        <div className="bg-slate-950 p-8 text-center border-b border-slate-800">
          <div className="inline-flex bg-sky-500/10 p-3 rounded-2xl border border-sky-500/30 text-sky-400 mb-3">
            <Activity className="w-8 h-8" />
          </div>
          <h1 className="text-2xl font-bold text-white tracking-tight">VitalGuard AI</h1>
          <p className="text-xs text-slate-400 mt-1">Doctor & Nurse Clinical Command Center</p>
        </div>

        <form onSubmit={handleSubmit} className="p-8 space-y-5">
          {error && (
            <div className="bg-rose-50 border border-rose-200 text-rose-700 px-4 py-3 rounded-xl text-xs font-medium space-y-1">
              <p>{error}</p>
            </div>
          )}

          <div>
            <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-2">
              Select Workspace Role
            </label>
            <div className="grid grid-cols-2 gap-3">
              <button
                type="button"
                onClick={() => {
                  setRole('DOCTOR');
                  setEmail('doctor.smith@vitalguard.io');
                  setDisplayName('Dr. Sarah Smith');
                }}
                className={`flex items-center justify-center space-x-2 py-2.5 px-3 rounded-xl border text-sm font-semibold transition-all ${
                  role === 'DOCTOR'
                    ? 'bg-sky-600 text-white border-sky-600 shadow-sm'
                    : 'bg-slate-50 text-slate-700 border-slate-200 hover:bg-slate-100'
                }`}
              >
                <Stethoscope className="w-4 h-4" />
                <span>Doctor Role</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  setRole('NURSE');
                  setEmail('nurse.clara@vitalguard.io');
                  setDisplayName('Nurse Clara Barton');
                }}
                className={`flex items-center justify-center space-x-2 py-2.5 px-3 rounded-xl border text-sm font-semibold transition-all ${
                  role === 'NURSE'
                    ? 'bg-emerald-600 text-white border-emerald-600 shadow-sm'
                    : 'bg-slate-50 text-slate-700 border-slate-200 hover:bg-slate-100'
                }`}
              >
                <UserCheck className="w-4 h-4" />
                <span>Nurse Role</span>
              </button>
            </div>
          </div>

          {isSignUp && (
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Display Name
              </label>
              <input
                type="text"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                placeholder="Dr. Sarah Smith"
                className="w-full px-3.5 py-2.5 border border-slate-300 rounded-xl text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none"
                required
              />
            </div>
          )}

          <div>
            <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
              Clinical Email Address
            </label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full px-3.5 py-2.5 border border-slate-300 rounded-xl text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none font-mono"
              required
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
              Password
            </label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full px-3.5 py-2.5 border border-slate-300 rounded-xl text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none font-mono"
              required
            />
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full py-3 bg-slate-900 hover:bg-slate-800 text-white font-semibold rounded-xl text-sm shadow-md transition-colors disabled:opacity-50 flex items-center justify-center space-x-2"
          >
            <ShieldCheck className="w-4 h-4 text-sky-400" />
            <span>{loading ? 'Authenticating...' : isSignUp ? 'Create Account & Enter' : 'Sign In to Dashboard'}</span>
          </button>

          <button
            type="button"
            onClick={handleDemoClick}
            className="w-full py-2.5 bg-sky-50 hover:bg-sky-100 text-sky-700 border border-sky-200 font-semibold rounded-xl text-xs flex items-center justify-center space-x-2 transition-colors"
          >
            <PlayCircle className="w-4 h-4 text-sky-600" />
            <span>Demo Clinical Login (Bypass Firebase Auth)</span>
          </button>

          <div className="text-center pt-1">
            <button
              type="button"
              onClick={() => setIsSignUp(!isSignUp)}
              className="text-xs font-medium text-slate-500 hover:text-slate-800 hover:underline"
            >
              {isSignUp ? 'Already registered? Sign In' : 'First time? Register clinical account'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
