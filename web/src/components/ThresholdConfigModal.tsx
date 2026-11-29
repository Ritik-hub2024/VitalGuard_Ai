import React, { useState } from 'react';
import { X, Sliders, Check } from 'lucide-react';
import { Patient, PatientThreshold } from '../types';

interface ThresholdConfigModalProps {
  isOpen: boolean;
  onClose: () => void;
  patient: Patient | null;
  currentThreshold?: PatientThreshold;
  onSave: (patient: Patient, threshold: Partial<PatientThreshold>) => Promise<void>;
}

export const ThresholdConfigModal: React.FC<ThresholdConfigModalProps> = ({
  isOpen,
  onClose,
  patient,
  currentThreshold,
  onSave
}) => {
  const [minHr, setMinHr] = useState(currentThreshold?.minHeartRate?.toString() || '50');
  const [maxHr, setMaxHr] = useState(currentThreshold?.maxHeartRate?.toString() || '110');
  const [minSbp, setMinSbp] = useState(currentThreshold?.minSystolicBp?.toString() || '90');
  const [maxSbp, setMaxSbp] = useState(currentThreshold?.maxSystolicBp?.toString() || '160');
  const [minSpo2, setMinSpo2] = useState(currentThreshold?.minSpo2?.toString() || '92');
  const [minRr, setMinRr] = useState(currentThreshold?.minRespiratoryRate?.toString() || '10');
  const [maxRr, setMaxRr] = useState(currentThreshold?.maxRespiratoryRate?.toString() || '24');
  const [minTemp, setMinTemp] = useState(currentThreshold?.minTemperatureC?.toString() || '35.5');
  const [maxTemp, setMaxTemp] = useState(currentThreshold?.maxTemperatureC?.toString() || '38.3');
  const [alertsEnabled, setAlertsEnabled] = useState(currentThreshold?.alertsEnabled ?? true);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen || !patient) return null;

  const handleApplyPreset = (preset: 'ADULT' | 'COPD' | 'SEPSIS') => {
    if (preset === 'ADULT') {
      setMinHr('50'); setMaxHr('110');
      setMinSbp('90'); setMaxSbp('160');
      setMinSpo2('92');
      setMinRr('10'); setMaxRr('24');
      setMinTemp('35.5'); setMaxTemp('38.3');
    } else if (preset === 'COPD') {
      setMinHr('50'); setMaxHr('115');
      setMinSbp('85'); setMaxSbp('165');
      setMinSpo2('88'); // Lower SpO2 target for hypercapnic/COPD
      setMinRr('8'); setMaxRr('28');
      setMinTemp('35.5'); setMaxTemp('38.3');
    } else if (preset === 'SEPSIS') {
      setMinHr('45'); setMaxHr('90'); // Strict tachycardia boundary
      setMinSbp('100'); setMaxSbp('140');
      setMinSpo2('95');
      setMinRr('10'); setMaxRr('20');
      setMinTemp('36.0'); setMaxTemp('38.0');
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    const thresholdData: Partial<PatientThreshold> = {
      patientId: patient.id,
      patientName: patient.name,
      minHeartRate: parseFloat(minHr),
      maxHeartRate: parseFloat(maxHr),
      minSystolicBp: parseFloat(minSbp),
      maxSystolicBp: parseFloat(maxSbp),
      minDiastolicBp: 50,
      maxDiastolicBp: 100,
      minSpo2: parseFloat(minSpo2),
      minRespiratoryRate: parseFloat(minRr),
      maxRespiratoryRate: parseFloat(maxRr),
      minTemperatureC: parseFloat(minTemp),
      maxTemperatureC: parseFloat(maxTemp),
      alertsEnabled
    };

    setLoading(true);
    try {
      await onSave(patient, thresholdData);
      onClose();
    } catch (err: any) {
      setError(err.message || 'Failed to save thresholds');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-xl border border-slate-200 w-full max-w-xl overflow-hidden">
        <div className="bg-slate-900 px-6 py-4 flex items-center justify-between text-white">
          <div className="flex items-center space-x-2">
            <Sliders className="w-5 h-5 text-sky-400" />
            <h3 className="font-semibold text-lg">Personalized Patient Thresholds</h3>
          </div>
          <button onClick={onClose} className="text-slate-400 hover:text-white transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          {error && (
            <div className="bg-rose-50 border border-rose-200 text-rose-700 px-4 py-3 rounded-xl text-sm">
              {error}
            </div>
          )}

          <div className="flex items-center justify-between bg-slate-50 p-3 rounded-xl border border-slate-200">
            <span className="text-xs font-semibold text-slate-700 uppercase tracking-wider">Clinical Presets:</span>
            <div className="space-x-2">
              <button
                type="button"
                onClick={() => handleApplyPreset('ADULT')}
                className="px-2.5 py-1 bg-white border border-slate-300 text-slate-700 rounded-lg text-xs font-medium hover:bg-slate-100"
              >
                Standard Adult
              </button>
              <button
                type="button"
                onClick={() => handleApplyPreset('COPD')}
                className="px-2.5 py-1 bg-white border border-slate-300 text-slate-700 rounded-lg text-xs font-medium hover:bg-slate-100"
              >
                COPD / Hypercapnic
              </button>
              <button
                type="button"
                onClick={() => handleApplyPreset('SEPSIS')}
                className="px-2.5 py-1 bg-white border border-slate-300 text-slate-700 rounded-lg text-xs font-medium hover:bg-slate-100"
              >
                Sepsis Watch
              </button>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Min HR (BPM)
              </label>
              <input
                type="number"
                value={minHr}
                onChange={(e) => setMinHr(e.target.value)}
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                required
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Max HR (BPM)
              </label>
              <input
                type="number"
                value={maxHr}
                onChange={(e) => setMaxHr(e.target.value)}
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                required
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Min SBP (mmHg)
              </label>
              <input
                type="number"
                value={minSbp}
                onChange={(e) => setMinSbp(e.target.value)}
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                required
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Max SBP (mmHg)
              </label>
              <input
                type="number"
                value={maxSbp}
                onChange={(e) => setMaxSbp(e.target.value)}
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                required
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Min SpO₂ (%)
              </label>
              <input
                type="number"
                value={minSpo2}
                onChange={(e) => setMinSpo2(e.target.value)}
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                required
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Max RR (rpm)
              </label>
              <input
                type="number"
                value={maxRr}
                onChange={(e) => setMaxRr(e.target.value)}
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm"
                required
              />
            </div>
          </div>

          <div className="flex items-center space-x-2 pt-2">
            <input
              type="checkbox"
              id="alertsEnabled"
              checked={alertsEnabled}
              onChange={(e) => setAlertsEnabled(e.target.checked)}
              className="w-4 h-4 text-sky-600 rounded border-slate-300 focus:ring-sky-500"
            />
            <label htmlFor="alertsEnabled" className="text-sm text-slate-700 font-medium">
              Enable threshold breach alert triggers for this patient
            </label>
          </div>

          <div className="pt-4 flex justify-end space-x-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 border border-slate-300 text-slate-700 rounded-lg text-sm font-medium hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={loading}
              className="px-4 py-2 bg-sky-600 text-white rounded-lg text-sm font-medium hover:bg-sky-700 disabled:opacity-50"
            >
              {loading ? 'Saving...' : 'Save Thresholds'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
