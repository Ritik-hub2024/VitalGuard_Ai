import React from 'react';
import {
  ArrowLeft,
  Activity,
  ShieldAlert,
  Brain,
  Clock,
  Sliders,
  HeartPulse,
  TrendingUp
} from 'lucide-react';
import { Patient, VitalObservation, PredictionRecord, PatientThreshold } from '../types';

interface PatientDetailPageProps {
  patient: Patient;
  observations: VitalObservation[];
  predictions: PredictionRecord[];
  threshold?: PatientThreshold;
  onBack: () => void;
  onOpenRecordVitalsModal: (patient: Patient) => void;
  onOpenThresholdModal: (patient: Patient) => void;
}

export const PatientDetailPage: React.FC<PatientDetailPageProps> = ({
  patient,
  observations,
  predictions,
  threshold,
  onBack,
  onOpenRecordVitalsModal,
  onOpenThresholdModal
}) => {
  const patientObs = observations.filter(o => o.patientId === patient.id);
  const patientPreds = predictions.filter(p => p.patientId === patient.id);
  const latestPred = patientPreds[0];

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <button
          onClick={onBack}
          className="flex items-center space-x-2 text-xs font-semibold text-slate-600 hover:text-slate-900 bg-slate-100 px-3 py-1.5 rounded-lg"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Back to Patient Roster</span>
        </button>

        <div className="flex items-center space-x-3">
          <button
            onClick={() => onOpenThresholdModal(patient)}
            className="px-3.5 py-2 border border-slate-300 hover:bg-slate-50 text-slate-700 rounded-xl text-xs font-semibold flex items-center space-x-1.5"
          >
            <Sliders className="w-4 h-4" />
            <span>Configure Thresholds</span>
          </button>

          <button
            onClick={() => onOpenRecordVitalsModal(patient)}
            className="px-4 py-2 bg-sky-600 hover:bg-sky-700 text-white rounded-xl text-xs font-semibold flex items-center space-x-2"
          >
            <HeartPulse className="w-4 h-4" />
            <span>Record Vitals</span>
          </button>
        </div>
      </div>

      <div className="bg-slate-900 text-white p-6 rounded-2xl shadow-lg border border-slate-800 flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div className="space-y-2">
          <div className="flex items-center space-x-3">
            <h1 className="text-2xl font-bold">{patient.name}</h1>
            <span className="bg-sky-500/20 text-sky-300 border border-sky-500/30 text-xs px-2.5 py-1 rounded font-mono font-bold">
              {patient.patientCode}
            </span>
          </div>
          <div className="flex flex-wrap gap-4 text-xs text-slate-300 font-medium">
            <span>Age: {patient.age} years</span>
            <span>Ward: {patient.ward}</span>
            <span>Attending Doctor: {patient.assignedDoctorName || 'Unassigned'}</span>
          </div>
        </div>

        <div className="flex items-center space-x-4 bg-slate-800/80 p-4 rounded-xl border border-slate-700">
          <div>
            <div className="text-xs text-slate-400 uppercase font-semibold">Latest AI Deterioration Risk</div>
            <div className="text-2xl font-bold text-white mt-1">
              {(patient.latestRiskProbability * 100).toFixed(1)}%
            </div>
          </div>
          <span className={`px-3 py-1.5 rounded-lg text-xs font-bold ${
            patient.latestRiskCategory === 'HIGH RISK'
              ? 'bg-rose-500/20 text-rose-300 border border-rose-500/40'
              : patient.latestRiskCategory === 'MODERATE RISK'
              ? 'bg-amber-500/20 text-amber-300 border border-amber-500/40'
              : 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/40'
          }`}>
            {patient.latestRiskCategory}
          </span>
        </div>
      </div>

      {latestPred && (
        <div className="bg-white p-6 rounded-2xl border border-slate-200 shadow-sm space-y-4">
          <div className="flex items-center space-x-2 text-sky-600 font-bold">
            <Brain className="w-5 h-5" />
            <h2 className="text-base font-bold text-slate-900">Explainable AI Risk Breakdown ({latestPred.modelName})</h2>
          </div>

          <p className="text-xs text-slate-600 font-mono bg-slate-50 p-3 rounded-xl border border-slate-200">
            {latestPred.featureSummary}
          </p>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="bg-slate-50 p-4 rounded-xl border border-slate-200 space-y-2">
              <h3 className="text-xs font-semibold text-slate-500 uppercase tracking-wider">Top Feature Contributions</h3>
              <ul className="space-y-1.5 text-xs text-slate-700">
                {latestPred.modelContributions.map((contrib, i) => (
                  <li key={i} className="flex items-center space-x-2">
                    <span className="w-1.5 h-1.5 bg-sky-500 rounded-full shrink-0"></span>
                    <span>{contrib}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="bg-rose-50 p-4 rounded-xl border border-rose-200 space-y-2">
              <h3 className="text-xs font-semibold text-rose-700 uppercase tracking-wider">Abnormal Signals Flagged</h3>
              {latestPred.abnormalSignals.length === 0 ? (
                <p className="text-xs text-emerald-700 font-medium">No abnormal threshold breaches flagged.</p>
              ) : (
                <ul className="space-y-1.5 text-xs text-rose-700 font-medium">
                  {latestPred.abnormalSignals.map((sig, i) => (
                    <li key={i} className="flex items-center space-x-2">
                      <span className="w-1.5 h-1.5 bg-rose-500 rounded-full shrink-0"></span>
                      <span>{sig}</span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </div>
      )}

      <div className="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
        <div className="p-5 border-b border-slate-200">
          <h2 className="text-lg font-bold text-slate-900">Physiological Vitals Observations History</h2>
          <p className="text-xs text-slate-500">Time-ordered 6-parameter observation recordings</p>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-xs font-semibold text-slate-500 uppercase tracking-wider">
                <th className="p-4">Heart Rate</th>
                <th className="p-4">Blood Pressure</th>
                <th className="p-4">SpO₂</th>
                <th className="p-4">Resp Rate</th>
                <th className="p-4">Temp (°C)</th>
                <th className="p-4">Recorded By</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 text-sm font-mono">
              {patientObs.length === 0 ? (
                <tr>
                  <td colSpan={6} className="p-8 text-center text-slate-500 text-sm font-sans">
                    No vitals recordings recorded for this patient yet.
                  </td>
                </tr>
              ) : (
                patientObs.map(obs => (
                  <tr key={obs.id} className="hover:bg-slate-50/80 transition-colors">
                    <td className="p-4 font-bold text-slate-900">{obs.heartRate} BPM</td>
                    <td className="p-4 text-slate-800">{obs.systolicBp}/{obs.diastolicBp} mmHg</td>
                    <td className="p-4">
                      <span className={`font-bold ${obs.spo2 < 92 ? 'text-rose-600' : 'text-slate-800'}`}>
                        {obs.spo2}%
                      </span>
                    </td>
                    <td className="p-4 text-slate-800">{obs.respiratoryRate} rpm</td>
                    <td className="p-4 text-slate-800">{obs.temperatureC.toFixed(1)}°C</td>
                    <td className="p-4 text-xs font-sans text-slate-600">{obs.recordedByName}</td>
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
