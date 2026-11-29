import React, { useState } from 'react';
import {
  Users,
  AlertTriangle,
  Activity,
  ShieldAlert,
  CheckCircle,
  Search,
  ChevronRight,
  UserCheck,
  Stethoscope
} from 'lucide-react';
import { Patient, ClinicalAlert, VitalObservation } from '../types';
import { KpiCard } from '../components/KpiCard';

interface DoctorDashboardProps {
  patients: Patient[];
  alerts: ClinicalAlert[];
  observations: VitalObservation[];
  onSelectPatient: (patient: Patient) => void;
  onOpenAlertModal: (alert: ClinicalAlert) => void;
  onOpenRecordVitalsModal: (patient: Patient) => void;
}

export const DoctorDashboard: React.FC<DoctorDashboardProps> = ({
  patients,
  alerts,
  observations,
  onSelectPatient,
  onOpenAlertModal,
  onOpenRecordVitalsModal
}) => {
  const [filterRisk, setFilterRisk] = useState<'ALL' | 'HIGH RISK' | 'MODERATE RISK'>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const highRiskCount = patients.filter(p => p.latestRiskCategory === 'HIGH RISK').length;
  const newAlerts = alerts.filter(a => a.status === 'NEW');
  const ackAlerts = alerts.filter(a => a.status === 'ACKNOWLEDGED');

  const filteredPatients = patients.filter(p => {
    const matchesRisk = filterRisk === 'ALL' || p.latestRiskCategory === filterRisk;
    const matchesSearch = p.name.toLowerCase().includes(searchQuery.toLowerCase()) ||
                          p.patientCode.toLowerCase().includes(searchQuery.toLowerCase()) ||
                          p.ward.toLowerCase().includes(searchQuery.toLowerCase());
    return matchesRisk && matchesSearch;
  });

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between bg-slate-900 text-white p-6 rounded-2xl shadow-lg border border-slate-800">
        <div>
          <div className="flex items-center space-x-2 text-sky-400 text-xs font-semibold uppercase tracking-wider mb-1">
            <Stethoscope className="w-4 h-4" />
            <span>Doctor Triage & Deterioration Monitoring</span>
          </div>
          <h1 className="text-2xl font-bold">Attending Physician Dashboard</h1>
          <p className="text-slate-400 text-sm mt-1">
            Real-time telemetry, AI deterioration risk stratification, and alert triage.
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <KpiCard
          title="Total Assigned Patients"
          value={patients.length}
          subtitle="Monitored in ward"
          icon={Users}
          variant="blue"
        />
        <KpiCard
          title="High Risk Patients"
          value={highRiskCount}
          subtitle="Immediate clinical review"
          icon={ShieldAlert}
          variant="rose"
        />
        <KpiCard
          title="Active New Alerts"
          value={newAlerts.length}
          subtitle={`${ackAlerts.length} acknowledged`}
          icon={AlertTriangle}
          variant="amber"
        />
        <KpiCard
          title="Vitals Captured"
          value={observations.length}
          subtitle="Time-series observations"
          icon={Activity}
          variant="emerald"
        />
      </div>

      {newAlerts.length > 0 && (
        <div className="bg-rose-50 border border-rose-200 rounded-2xl p-5 space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center space-x-2 text-rose-700 font-bold">
              <AlertTriangle className="w-5 h-5 animate-pulse" />
              <span>{newAlerts.length} Active High-Risk Alert Episode(s) Requiring Attention</span>
            </div>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {newAlerts.map(alert => (
              <div key={alert.id} className="bg-white p-4 rounded-xl border border-rose-200 shadow-sm flex items-center justify-between">
                <div>
                  <div className="flex items-center space-x-2">
                    <span className="font-bold text-slate-900">{alert.patientName}</span>
                    <span className="bg-rose-100 text-rose-700 text-xs px-2 py-0.5 rounded font-bold">
                      {(alert.riskProbability * 100).toFixed(0)}% Risk
                    </span>
                  </div>
                  <p className="text-xs text-slate-500 mt-1">Episode #{alert.episodeNumber} • {alert.contributingSignals[0] || 'Deterioration detected'}</p>
                </div>
                <button
                  onClick={() => onOpenAlertModal(alert)}
                  className="px-3 py-1.5 bg-rose-600 hover:bg-rose-700 text-white rounded-lg text-xs font-semibold transition-colors"
                >
                  Triage Alert
                </button>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="p-5 border-b border-slate-200 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Patient Risk Roster</h2>
            <p className="text-xs text-slate-500">Physiological time-series analysis and early warning indicators</p>
          </div>

          <div className="flex items-center space-x-3">
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
              <input
                type="text"
                placeholder="Search patient, code, ward..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                className="pl-9 pr-4 py-2 border border-slate-300 rounded-xl text-xs focus:ring-2 focus:ring-sky-500 focus:outline-none w-64"
              />
            </div>

            <div className="flex bg-slate-100 p-1 rounded-xl text-xs font-semibold">
              <button
                onClick={() => setFilterRisk('ALL')}
                className={`px-3 py-1.5 rounded-lg transition-colors ${filterRisk === 'ALL' ? 'bg-white shadow text-slate-900' : 'text-slate-600'}`}
              >
                All ({patients.length})
              </button>
              <button
                onClick={() => setFilterRisk('HIGH RISK')}
                className={`px-3 py-1.5 rounded-lg transition-colors ${filterRisk === 'HIGH RISK' ? 'bg-rose-600 text-white shadow' : 'text-slate-600'}`}
              >
                High Risk ({highRiskCount})
              </button>
            </div>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-xs font-semibold text-slate-500 uppercase tracking-wider">
                <th className="p-4">Patient Code & Name</th>
                <th className="p-4">Ward / Unit</th>
                <th className="p-4">Latest Vitals Summary</th>
                <th className="p-4">AI Deterioration Risk</th>
                <th className="p-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 text-sm">
              {filteredPatients.length === 0 ? (
                <tr>
                  <td colSpan={5} className="p-8 text-center text-slate-500 text-sm">
                    No patients match the filter criteria.
                  </td>
                </tr>
              ) : (
                filteredPatients.map(patient => (
                  <tr key={patient.id} className="hover:bg-slate-50/80 transition-colors">
                    <td className="p-4">
                      <div className="font-bold text-slate-900">{patient.name}</div>
                      <div className="text-xs text-slate-500 font-mono">{patient.patientCode} • {patient.age} yrs</div>
                    </td>
                    <td className="p-4 text-slate-700 font-medium">
                      {patient.ward}
                    </td>
                    <td className="p-4 text-xs font-mono text-slate-600 max-w-xs truncate">
                      {patient.latestVitalsSummary || 'No recent vitals recorded'}
                    </td>
                    <td className="p-4">
                      <span className={`inline-flex items-center px-2.5 py-1 rounded-full text-xs font-bold ${
                        patient.latestRiskCategory === 'HIGH RISK'
                          ? 'bg-rose-100 text-rose-700'
                          : patient.latestRiskCategory === 'MODERATE RISK'
                          ? 'bg-amber-100 text-amber-700'
                          : 'bg-emerald-100 text-emerald-700'
                      }`}>
                        {patient.latestRiskCategory} ({(patient.latestRiskProbability * 100).toFixed(0)}%)
                      </span>
                    </td>
                    <td className="p-4 text-right space-x-2">
                      <button
                        onClick={() => onOpenRecordVitalsModal(patient)}
                        className="px-3 py-1.5 border border-slate-300 hover:bg-slate-100 text-slate-700 rounded-lg text-xs font-medium"
                      >
                        Record Vitals
                      </button>
                      <button
                        onClick={() => onSelectPatient(patient)}
                        className="px-3 py-1.5 bg-sky-600 hover:bg-sky-700 text-white rounded-lg text-xs font-medium inline-flex items-center space-x-1"
                      >
                        <span>View Profile</span>
                        <ChevronRight className="w-3.5 h-3.5" />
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
