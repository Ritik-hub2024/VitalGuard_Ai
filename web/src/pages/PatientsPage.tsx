import React, { useState } from 'react';
import { Users, Search, UserPlus, ChevronRight, Activity, ShieldCheck, HeartPulse } from 'lucide-react';
import { Patient, Doctor } from '../types';

interface PatientsPageProps {
  patients: Patient[];
  doctors: Doctor[];
  onOpenRegisterModal: () => void;
  onOpenRecordVitalsModal: (patient: Patient) => void;
  onSelectPatient: (patient: Patient) => void;
  onAssignDoctor: (patient: Patient, doctor: Doctor) => Promise<void>;
}

export const PatientsPage: React.FC<PatientsPageProps> = ({
  patients,
  doctors,
  onOpenRegisterModal,
  onOpenRecordVitalsModal,
  onSelectPatient,
  onAssignDoctor
}) => {
  const [search, setSearch] = useState('');
  const [assigningPatientId, setAssigningPatientId] = useState<string | null>(null);

  const filtered = patients.filter(p =>
    p.name.toLowerCase().includes(search.toLowerCase()) ||
    p.patientCode.toLowerCase().includes(search.toLowerCase()) ||
    p.ward.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Patients & Ward Roster</h1>
          <p className="text-xs text-slate-500 mt-1">Full patient directory, attending assignments, and risk stratification</p>
        </div>

        <div className="flex items-center space-x-3">
          <div className="relative">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search patients..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="pl-9 pr-4 py-2 border border-slate-300 rounded-xl text-xs focus:ring-2 focus:ring-sky-500 focus:outline-none w-64"
            />
          </div>

          <button
            onClick={onOpenRegisterModal}
            className="px-4 py-2 bg-sky-600 hover:bg-sky-700 text-white rounded-xl text-xs font-semibold flex items-center space-x-2"
          >
            <UserPlus className="w-4 h-4" />
            <span>New Patient</span>
          </button>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-xs font-semibold text-slate-500 uppercase tracking-wider">
                <th className="p-4">Patient Code & Name</th>
                <th className="p-4">Age / Ward</th>
                <th className="p-4">Attending Doctor</th>
                <th className="p-4">Risk Classification</th>
                <th className="p-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 text-sm">
              {filtered.map(patient => (
                <tr key={patient.id} className="hover:bg-slate-50/80 transition-colors">
                  <td className="p-4">
                    <div className="font-bold text-slate-900">{patient.name}</div>
                    <div className="text-xs text-slate-500 font-mono">{patient.patientCode}</div>
                  </td>
                  <td className="p-4">
                    <div className="text-slate-800 font-medium">{patient.ward}</div>
                    <div className="text-xs text-slate-500">{patient.age} yrs</div>
                  </td>
                  <td className="p-4">
                    {assigningPatientId === patient.id ? (
                      <select
                        onChange={async (e) => {
                          const docObj = doctors.find(d => d.id === e.target.value);
                          if (docObj) {
                            await onAssignDoctor(patient, docObj);
                          }
                          setAssigningPatientId(null);
                        }}
                        className="px-2 py-1 border border-slate-300 rounded text-xs"
                        autoFocus
                      >
                        <option value="">Select Doctor...</option>
                        {doctors.map(d => (
                          <option key={d.id} value={d.id}>{d.name} ({d.specialty})</option>
                        ))}
                      </select>
                    ) : (
                      <div className="flex items-center space-x-2">
                        <span className="text-xs font-medium text-slate-700">
                          {patient.assignedDoctorName || 'Unassigned'}
                        </span>
                        <button
                          onClick={() => setAssigningPatientId(patient.id)}
                          className="text-xs text-sky-600 hover:underline"
                        >
                          Change
                        </button>
                      </div>
                    )}
                  </td>
                  <td className="p-4">
                    <span className={`inline-flex items-center px-2.5 py-1 rounded-full text-xs font-bold ${
                      patient.latestRiskCategory === 'HIGH RISK'
                        ? 'bg-rose-100 text-rose-700'
                        : patient.latestRiskCategory === 'MODERATE RISK'
                        ? 'bg-amber-100 text-amber-700'
                        : 'bg-emerald-100 text-emerald-700'
                    }`}>
                      {patient.latestRiskCategory}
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
                      <span>Details</span>
                      <ChevronRight className="w-3.5 h-3.5" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
