import React from 'react';
import {
  LayoutDashboard,
  Users,
  AlertTriangle,
  Sliders,
  Stethoscope,
  Activity
} from 'lucide-react';
import { WorkspaceRole } from '../types';

interface SidebarProps {
  currentTab: string;
  onSelectTab: (tab: string) => void;
  userRole: WorkspaceRole;
  newAlertsCount: number;
}

export const Sidebar: React.FC<SidebarProps> = ({
  currentTab,
  onSelectTab,
  userRole,
  newAlertsCount
}) => {
  const navItems = [
    {
      id: 'dashboard',
      label: userRole === 'DOCTOR' ? 'Doctor Workspace' : 'Nurse Telemetry',
      icon: LayoutDashboard
    },
    {
      id: 'patients',
      label: 'Patients & Ward Roster',
      icon: Users
    },
    {
      id: 'alerts',
      label: 'Clinical Alerts',
      icon: AlertTriangle,
      badge: newAlertsCount > 0 ? newAlertsCount : null
    },
    {
      id: 'thresholds',
      label: 'Vitals Thresholds',
      icon: Sliders
    }
  ];

  return (
    <aside className="w-64 bg-slate-900 border-r border-slate-800 shrink-0 min-h-[calc(100vh-4rem)] p-4 flex flex-col justify-between">
      <div className="space-y-6">
        <div>
          <div className="px-3 mb-2 text-xs font-semibold text-slate-400 tracking-wider uppercase">
            Clinical Workflows
          </div>
          <nav className="space-y-1">
            {navItems.map((item) => {
              const Icon = item.icon;
              const isActive = currentTab === item.id;
              return (
                <button
                  key={item.id}
                  onClick={() => onSelectTab(item.id)}
                  className={`w-full flex items-center justify-between px-3 py-2.5 rounded-lg text-sm font-medium transition-colors ${
                    isActive
                      ? 'bg-sky-600 text-white shadow-md'
                      : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                  }`}
                >
                  <div className="flex items-center space-x-3">
                    <Icon className="w-5 h-5 shrink-0" />
                    <span>{item.label}</span>
                  </div>
                  {item.badge !== null && (
                    <span className="bg-rose-500 text-white text-xs font-bold px-2 py-0.5 rounded-full">
                      {item.badge}
                    </span>
                  )}
                </button>
              );
            })}
          </nav>
        </div>

        <div className="p-3 bg-slate-800/60 rounded-xl border border-slate-700/60 text-slate-300 text-xs space-y-2">
          <div className="flex items-center space-x-2 text-sky-400 font-semibold">
            <Stethoscope className="w-4 h-4" />
            <span>Active Role: {userRole}</span>
          </div>
          <p className="text-slate-400 leading-relaxed">
            {userRole === 'DOCTOR'
              ? 'Review assigned patient risk deterioration probabilities, AI feature contributions, and resolve clinical alerts.'
              : 'Record 6-parameter bedside vitals, register new ward patients, and assign attending physicians.'}
          </p>
        </div>
      </div>

      <div className="pt-4 border-t border-slate-800 text-xs text-slate-500 text-center">
        VitalGuard AI v1.0 • Clinical Telemetry
      </div>
    </aside>
  );
};
