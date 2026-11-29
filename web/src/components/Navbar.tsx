import React from 'react';
import { Activity, LogOut, User, ShieldCheck } from 'lucide-react';
import { WorkspaceRole } from '../types';

interface NavbarProps {
  userEmail: string;
  userRole: WorkspaceRole;
  displayName: string;
  onLogout: () => void;
  onSwitchRole: (role: WorkspaceRole) => void;
}

export const Navbar: React.FC<NavbarProps> = ({
  userEmail,
  userRole,
  displayName,
  onLogout,
  onSwitchRole
}) => {
  return (
    <header className="bg-slate-900 border-b border-slate-800 text-white sticky top-0 z-30">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
        <div className="flex items-center space-x-3">
          <div className="bg-sky-500/10 p-2 rounded-lg border border-sky-500/30 text-sky-400">
            <Activity className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center space-x-2">
              <span className="font-bold text-lg tracking-tight">VitalGuard AI</span>
              <span className="bg-sky-950 text-sky-400 border border-sky-800 text-xs px-2 py-0.5 rounded font-mono font-medium">
                CLINICAL PORTAL
              </span>
            </div>
            <p className="text-xs text-slate-400">Physiological Time-Series Early Warning System</p>
          </div>
        </div>

        <div className="flex items-center space-x-4">
          <div className="hidden md:flex items-center bg-slate-800/80 rounded-lg p-1 border border-slate-700">
            <button
              onClick={() => onSwitchRole('DOCTOR')}
              className={`px-3 py-1 text-xs font-semibold rounded-md transition-colors ${
                userRole === 'DOCTOR'
                  ? 'bg-sky-600 text-white shadow-sm'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              Doctor View
            </button>
            <button
              onClick={() => onSwitchRole('NURSE')}
              className={`px-3 py-1 text-xs font-semibold rounded-md transition-colors ${
                userRole === 'NURSE'
                  ? 'bg-emerald-600 text-white shadow-sm'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              Nurse View
            </button>
          </div>

          <div className="flex items-center space-x-3 border-l border-slate-800 pl-4">
            <div className="text-right hidden sm:block">
              <div className="text-sm font-medium text-slate-200 flex items-center justify-end space-x-1">
                <span>{displayName || 'Clinician'}</span>
                <ShieldCheck className="w-4 h-4 text-emerald-400" />
              </div>
              <div className="text-xs text-slate-400 font-mono">{userEmail}</div>
            </div>

            <button
              onClick={onLogout}
              className="p-2 text-slate-400 hover:text-white hover:bg-slate-800 rounded-lg transition-colors"
              title="Sign Out"
            >
              <LogOut className="w-5 h-5" />
            </button>
          </div>
        </div>
      </div>
    </header>
  );
};
