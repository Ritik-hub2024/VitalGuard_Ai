import React from 'react';
import { Sliders, Edit3, ShieldCheck } from 'lucide-react';
import { Patient, PatientThreshold } from '../types';

interface ThresholdsPageProps {
  patients: Patient[];
  thresholdsMap: Record<string, PatientThreshold>;
  onOpenThresholdModal: (patient: Patient) => void;
}

export const ThresholdsPage: React.FC<ThresholdsPageProps> = ({
  patients,
  thresholdsMap,
  onOpenThresholdModal
}) => {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Personalized Patient Thresholds</h1>
        <p className="text-xs text-slate-500 mt-1">Configure customized physiological warning bounds per patient</p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {patients.map(patient => {
          const t = thresholdsMap[patient.id];
          const minHr = t ? t.minHeartRate : 50;
          const maxHr = t ? t.maxHeartRate : 110;
          const minSbp = t ? t.minSystolicBp : 90;
          const maxSbp = t ? t.maxSystolicBp : 160;
          const minSpo2 = t ? t.minSpo2 : 92;
          const maxRr = t ? t.maxRespiratoryRate : 24;
          const maxTemp = t ? t.maxTemperatureC : 38.3;

          return (
            <div key={patient.id} className="bg-white p-5 rounded-2xl border border-slate-200 shadow-sm space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h3 className="font-bold text-slate-900 text-base">{patient.name}</h3>
                  <p className="text-xs text-slate-500 font-mono">{patient.patientCode} • {patient.ward}</p>
                </div>
                <button
                  onClick={() => onOpenThresholdModal(patient)}
                  className="p-2 border border-slate-200 hover:bg-slate-100 rounded-lg text-slate-600 transition-colors"
                  title="Configure Bounds"
                >
                  <Edit3 className="w-4 h-4" />
                </button>
              </div>

              <div className="grid grid-cols-2 gap-2 text-xs font-mono bg-slate-50 p-3 rounded-xl border border-slate-200">
                <div>
                  <span className="text-slate-400 block font-sans">Heart Rate:</span>
                  <span className="font-semibold text-slate-800">{minHr}-{maxHr} BPM</span>
                </div>
                <div>
                  <span className="text-slate-400 block font-sans">Systolic BP:</span>
                  <span className="font-semibold text-slate-800">{minSbp}-{maxSbp} mmHg</span>
                </div>
                <div>
                  <span className="text-slate-400 block font-sans">Min SpO₂:</span>
                  <span className="font-semibold text-slate-800">{minSpo2}%</span>
                </div>
                <div>
                  <span className="text-slate-400 block font-sans">Max Resp Rate:</span>
                  <span className="font-semibold text-slate-800">{maxRr} rpm</span>
                </div>
                <div className="col-span-2 pt-1 border-t border-slate-200">
                  <span className="text-slate-400 inline block font-sans">Max Temp: </span>
                  <span className="font-semibold text-slate-800">{maxTemp}°C</span>
                </div>
              </div>

              <div className="flex items-center justify-between text-xs text-slate-500 pt-1">
                <span>Alert Triggers:</span>
                <span className={`font-semibold px-2 py-0.5 rounded ${t?.alertsEnabled === false ? 'bg-slate-100 text-slate-600' : 'bg-emerald-100 text-emerald-700'}`}>
                  {t?.alertsEnabled === false ? 'Disabled' : 'Enabled'}
                </span>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
