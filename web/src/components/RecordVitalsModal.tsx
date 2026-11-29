import React, { useState } from 'react';
import { X, Activity, AlertCircle, CheckCircle2 } from 'lucide-react';
import { Patient, PatientThreshold } from '../types';
import { VitalGuardMlEngine, MlPredictionResult } from '../ml/VitalGuardMlEngine';

interface RecordVitalsModalProps {
  isOpen: boolean;
  onClose: () => void;
  patient: Patient | null;
  patientThreshold?: PatientThreshold;
  onSubmit: (data: {
    patient: Patient;
    vitals: any;
    prediction: MlPredictionResult;
  }) => Promise<void>;
}

export const RecordVitalsModal: React.FC<RecordVitalsModalProps> = ({
  isOpen,
  onClose,
  patient,
  patientThreshold,
  onSubmit
}) => {
  const [hr, setHr] = useState('84');
  const [bp, setBp] = useState('120/80');
  const [spo2, setSpo2] = useState('98');
  const [rr, setRr] = useState('16');
  const [temp, setTemp] = useState('36.8');

  const [loading, setLoading] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [predictionResult, setPredictionResult] = useState<MlPredictionResult | null>(null);

  if (!isOpen || !patient) return null;

  const handleCalculatePreview = () => {
    const validated = VitalGuardMlEngine.validateVitals(hr, bp, spo2, rr, temp);
    if (!validated.valid || !validated.vitals) {
      setFieldErrors(validated.errors || {});
      setPredictionResult(null);
      return;
    }

    setFieldErrors({});
    const pred = VitalGuardMlEngine.predict(validated.vitals, 'Random Forest', patientThreshold);
    setPredictionResult(pred);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const validated = VitalGuardMlEngine.validateVitals(hr, bp, spo2, rr, temp);
    if (!validated.valid || !validated.vitals) {
      setFieldErrors(validated.errors || {});
      return;
    }

    const pred = VitalGuardMlEngine.predict(validated.vitals, 'Random Forest', patientThreshold);
    setLoading(true);
    try {
      await onSubmit({
        patient,
        vitals: validated.vitals,
        prediction: pred
      });
      onClose();
    } catch (err: any) {
      setFieldErrors({ submit: err.message || 'Failed to submit vitals' });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-xl border border-slate-200 w-full max-w-2xl overflow-hidden max-h-[90vh] flex flex-col">
        <div className="bg-slate-900 px-6 py-4 flex items-center justify-between text-white shrink-0">
          <div className="flex items-center space-x-2">
            <Activity className="w-5 h-5 text-sky-400" />
            <div>
              <h3 className="font-semibold text-lg">Record 6-Parameter Vitals</h3>
              <p className="text-xs text-slate-400">Patient: {patient.name} ({patient.patientCode}) • Ward: {patient.ward}</p>
            </div>
          </div>
          <button onClick={onClose} className="text-slate-400 hover:text-white transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-5 overflow-y-auto flex-1">
          {fieldErrors.submit && (
            <div className="bg-rose-50 border border-rose-200 text-rose-700 px-4 py-3 rounded-xl text-sm flex items-center space-x-2">
              <AlertCircle className="w-5 h-5 shrink-0" />
              <span>{fieldErrors.submit}</span>
            </div>
          )}

          <div className="grid grid-cols-2 sm:grid-cols-3 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Heart Rate (BPM)
              </label>
              <input
                type="number"
                value={hr}
                onChange={(e) => setHr(e.target.value)}
                placeholder="60-100"
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none"
                required
              />
              {fieldErrors.heartRate && <p className="text-xs text-rose-600 mt-1">{fieldErrors.heartRate}</p>}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Blood Pressure (mmHg)
              </label>
              <input
                type="text"
                value={bp}
                onChange={(e) => setBp(e.target.value)}
                placeholder="120/80"
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm font-mono focus:ring-2 focus:ring-sky-500 focus:outline-none"
                required
              />
              {fieldErrors.bloodPressure && <p className="text-xs text-rose-600 mt-1">{fieldErrors.bloodPressure}</p>}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                SpO₂ Oxygen (%)
              </label>
              <input
                type="number"
                value={spo2}
                onChange={(e) => setSpo2(e.target.value)}
                placeholder="95-100"
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none"
                required
              />
              {fieldErrors.spo2 && <p className="text-xs text-rose-600 mt-1">{fieldErrors.spo2}</p>}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Respiratory Rate (rpm)
              </label>
              <input
                type="number"
                value={rr}
                onChange={(e) => setRr(e.target.value)}
                placeholder="12-20"
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none"
                required
              />
              {fieldErrors.respiratoryRate && <p className="text-xs text-rose-600 mt-1">{fieldErrors.respiratoryRate}</p>}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1">
                Temperature (°C)
              </label>
              <input
                type="number"
                step="0.1"
                value={temp}
                onChange={(e) => setTemp(e.target.value)}
                placeholder="36.5-37.5"
                className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none"
                required
              />
              {fieldErrors.temperatureC && <p className="text-xs text-rose-600 mt-1">{fieldErrors.temperatureC}</p>}
            </div>

            <div className="flex items-end">
              <button
                type="button"
                onClick={handleCalculatePreview}
                className="w-full py-2 bg-slate-100 border border-slate-300 text-slate-700 rounded-lg text-xs font-semibold hover:bg-slate-200"
              >
                Preview AI Score
              </button>
            </div>
          </div>

          {predictionResult && (
            <div className="bg-slate-50 p-4 rounded-xl border border-slate-200 space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-slate-500 uppercase tracking-wider">AI Risk Prediction</span>
                <span className={`px-2.5 py-0.5 rounded-full text-xs font-bold ${
                  predictionResult.riskCategory === 'HIGH RISK'
                    ? 'bg-rose-100 text-rose-700'
                    : predictionResult.riskCategory === 'MODERATE RISK'
                    ? 'bg-amber-100 text-amber-700'
                    : 'bg-emerald-100 text-emerald-700'
                }`}>
                  {predictionResult.riskCategory} ({(predictionResult.riskProbability * 100).toFixed(1)}%)
                </span>
              </div>
              <p className="text-xs text-slate-600 font-mono">{predictionResult.featureSummary}</p>

              {predictionResult.abnormalSignals.length > 0 && (
                <div className="mt-2 text-xs text-rose-700 space-y-1">
                  <p className="font-semibold">Abnormal Parameters Identified:</p>
                  <ul className="list-disc list-inside pl-1 space-y-0.5">
                    {predictionResult.abnormalSignals.map((sig, i) => (
                      <li key={i}>{sig}</li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
          )}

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
              {loading ? 'Submitting...' : 'Save & Run AI Assessment'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
