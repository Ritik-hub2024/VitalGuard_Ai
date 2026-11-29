import React from 'react';
import {
  Users,
  Activity,
  UserPlus,
  HeartPulse,
  AlertTriangle,
  ChevronRight,
  ShieldCheck,
  Stethoscope
} from 'lucide-react';
import { Patient, Doctor, ClinicalAlert, VitalObservation } from '../types';
import { KpiCard } from '../components/KpiCard';

interface NurseDashboardProps {
  patients: Patient[];
  doctors: Doctor[];
  alerts: ClinicalAlert[];
  observations: VitalObservation[];
  onOpenRegisterModal: () => void;
  onOpenRecordVitalsModal: (patient: Patient) => void;
  onSelectPatient: (patient: Patient) => void;
}

export const NurseDashboard: React.FC<NurseDashboardProps> = ({
  patients,
  doctors,
  alerts,
  observations,
  onOpenRegisterModal,
  onOpenRecordVitalsModal,
  onSelectPatient
}) => {
  const newAlerts = alerts.filter(a => a.status === 'NEW');
  const highRiskCount = patients.filter(p => p.latestRiskCategory === 'HIGH RISK').length;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between bg-emerald-950 text-white p-6 rounded-2xl shadow-lg border border-emerald-900">
        <div>
          <div className="flex items-center space-x-2 text-emerald-400 text-xs font-semibold uppercase tracking-wider mb-1">
            <Stethoscope className="w-4 h-4" />
            <span>Bedside Vitals Capture & Ward Telemetry</span>
          </div>
          <h1 className="text-2xl font-bold">Nurse Workspace</h1>
          <p className="text-emerald-200/80 text-sm mt-1">
            Record 6-parameter physiological vitals, manage admissions, and push live predictions to attending physicians.
          </p>
        </div>

        <div className="flex items-center space-x-3">
          <button
            onClick={onOpenRegisterModal}
            className="px-4 py-2.5 bg-emerald-600 hover:bg-emerald-500 text-white font-semibold rounded-xl text-xs flex items-center space-x-2 shadow-md transition-colors"
          >
            <UserPlus className="w-4 h-4" />
            <span>Register New Patient</span>
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <KpiCard
          title="Monitored Ward Patients"
          value={patients.length}
          subtitle="Total telemetry cohort"
          icon={Users}
          variant="emerald"
        />
        <KpiCard
          title="High Risk Watch"
          value={highRiskCount}
          subtitle="Critical threshold status"
          icon={AlertTriangle}
          variant="rose"
        />
        <KpiCard
          title="Observations Logged"
          value={observations.length}
          subtitle="Bedside vitals captured"
          icon={Activity}
          variant="blue"
        />
        <KpiCard
          title="Attending Roster"
          value={doctors.length}
          subtitle="Active physicians"
          icon={ShieldCheck}
          variant="amber"
        />
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="p-5 border-b border-slate-200 flex items-center justify-between">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Bedside Telemetry & Vitals Queue</h2>
            <p className="text-xs text-slate-500">Select a patient to record fresh 6-parameter vitals</p>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4 p-5">
          {patients.map((patient) => (
            <div key={patient.id} className="bg-slate-50 p-4 rounded-xl border border-slate-200 hover:border-sky-300 transition-all space-y-3">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="font-bold text-slate-900 text-base">{patient.name}</h3>
                  <p className="text-xs text-slate-500 font-mono">{patient.patientCode} • Ward {patient.ward}</p>
                </div>
                <span className={`px-2 py-0.5 rounded text-xs font-bold ${
                  patient.latestRiskCategory === 'HIGH RISK'
                    ? 'bg-rose-100 text-rose-700'
                    : patient.latestRiskCategory === 'MODERATE RISK'
                    ? 'bg-amber-100 text-amber-700'
                    : 'bg-emerald-100 text-emerald-700'
                }`}>
                  {patient.latestRiskCategory}
                </span>
              </div>

              <div className="text-xs text-slate-600 bg-white p-2.5 rounded-lg border border-slate-200 font-mono">
                {patient.latestVitalsSummary || 'No recent vitals recorded'}
              </div>

              <div className="text-xs text-slate-500 flex items-center justify-between pt-1">
                <span>Doctor: {patient.assignedDoctorName || 'Unassigned'}</span>
              </div>

              <div className="flex items-center space-x-2 pt-2">
                <button
                  onClick={() => onOpenRecordVitalsModal(patient)}
                  className="flex-1 py-2 bg-emerald-600 hover:bg-emerald-700 text-white rounded-lg text-xs font-semibold flex items-center justify-center space-x-1"
                >
                  <HeartPulse className="w-3.5 h-3.5" />
                  <span>Record Vitals</span>
                </button>
                <button
                  onClick={() => onSelectPatient(patient)}
                  className="px-3 py-2 border border-slate-300 hover:bg-slate-100 text-slate-700 rounded-lg text-xs font-medium"
                >
                  History
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
