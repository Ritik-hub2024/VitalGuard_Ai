import React, { useState } from 'react';
import { AlertTriangle, CheckCircle, Search } from 'lucide-react';
import { ClinicalAlert } from '../types';

interface AlertsPageProps {
  alerts: ClinicalAlert[];
  onOpenAlertModal: (alert: ClinicalAlert) => void;
}

export const AlertsPage: React.FC<AlertsPageProps> = ({
  alerts,
  onOpenAlertModal
}) => {
  const [filter, setFilter] = useState<'ALL' | 'NEW' | 'ACKNOWLEDGED' | 'RESOLVED'>('ALL');
  const [search, setSearch] = useState('');

  const filtered = alerts.filter(a => {
    const matchesStatus = filter === 'ALL' || a.status === filter;
    const matchesSearch = a.patientName.toLowerCase().includes(search.toLowerCase());
    return matchesStatus && matchesSearch;
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Clinical Alerts Directory</h1>
          <p className="text-xs text-slate-500 mt-1">Deduplicated deterioration alerts, episode numbers, and triage log</p>
        </div>

        <div className="flex items-center space-x-3">
          <div className="relative">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search patient name..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="pl-9 pr-4 py-2 border border-slate-300 rounded-xl text-xs focus:ring-2 focus:ring-sky-500 focus:outline-none w-64"
            />
          </div>

          <div className="flex bg-slate-100 p-1 rounded-xl text-xs font-semibold">
            <button
              onClick={() => setFilter('ALL')}
              className={`px-3 py-1.5 rounded-lg transition-colors ${filter === 'ALL' ? 'bg-white shadow text-slate-900' : 'text-slate-600'}`}
            >
              All ({alerts.length})
            </button>
            <button
              onClick={() => setFilter('NEW')}
              className={`px-3 py-1.5 rounded-lg transition-colors ${filter === 'NEW' ? 'bg-rose-600 text-white shadow' : 'text-slate-600'}`}
            >
              New ({alerts.filter(a => a.status === 'NEW').length})
            </button>
            <button
              onClick={() => setFilter('ACKNOWLEDGED')}
              className={`px-3 py-1.5 rounded-lg transition-colors ${filter === 'ACKNOWLEDGED' ? 'bg-amber-500 text-white shadow' : 'text-slate-600'}`}
            >
              Ack
            </button>
            <button
              onClick={() => setFilter('RESOLVED')}
              className={`px-3 py-1.5 rounded-lg transition-colors ${filter === 'RESOLVED' ? 'bg-emerald-600 text-white shadow' : 'text-slate-600'}`}
            >
              Resolved
            </button>
          </div>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-xs font-semibold text-slate-500 uppercase tracking-wider">
                <th className="p-4">Patient Name</th>
                <th className="p-4">Risk Level & Probability</th>
                <th className="p-4">Episode # & Occurrences</th>
                <th className="p-4">Contributing Signals</th>
                <th className="p-4">Status</th>
                <th className="p-4 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 text-sm">
              {filtered.length === 0 ? (
                <tr>
                  <td colSpan={6} className="p-8 text-center text-slate-500 text-sm">
                    No clinical alerts found for the selected filter.
                  </td>
                </tr>
              ) : (
                filtered.map(alert => (
                  <tr key={alert.id} className="hover:bg-slate-50/80 transition-colors">
                    <td className="p-4">
                      <div className="font-bold text-slate-900">{alert.patientName}</div>
                      <div className="text-xs text-slate-500">Doctor: {alert.assignedDoctorName || 'Unassigned'}</div>
                    </td>
                    <td className="p-4">
                      <span className={`inline-flex items-center px-2.5 py-1 rounded-full text-xs font-bold ${
                        alert.riskCategory === 'HIGH RISK'
                          ? 'bg-rose-100 text-rose-700'
                          : 'bg-amber-100 text-amber-700'
                      }`}>
                        {alert.riskCategory} ({(alert.riskProbability * 100).toFixed(0)}%)
                      </span>
                    </td>
                    <td className="p-4 text-xs font-mono text-slate-600">
                      Ep #{alert.episodeNumber} ({alert.occurrenceCount} scan updates)
                    </td>
                    <td className="p-4 text-xs text-slate-700 max-w-xs truncate">
                      {alert.contributingSignals.join(', ') || 'Deterioration detected'}
                    </td>
                    <td className="p-4">
                      <span className={`inline-flex items-center px-2.5 py-0.5 rounded text-xs font-bold ${
                        alert.status === 'NEW'
                          ? 'bg-rose-500 text-white'
                          : alert.status === 'ACKNOWLEDGED'
                          ? 'bg-amber-500 text-white'
                          : 'bg-emerald-600 text-white'
                      }`}>
                        {alert.status}
                      </span>
                    </td>
                    <td className="p-4 text-right">
                      <button
                        onClick={() => onOpenAlertModal(alert)}
                        className="px-3 py-1.5 bg-slate-900 hover:bg-slate-800 text-white rounded-lg text-xs font-semibold"
                      >
                        Manage Alert
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
