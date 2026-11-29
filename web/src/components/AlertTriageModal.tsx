import React, { useState } from 'react';
import { X, AlertTriangle, CheckCircle, FileText, Activity } from 'lucide-react';
import { ClinicalAlert } from '../types';

interface AlertTriageModalProps {
  isOpen: boolean;
  onClose: () => void;
  alert: ClinicalAlert | null;
  onAcknowledge: (alert: ClinicalAlert) => Promise<void>;
  onResolve: (alert: ClinicalAlert, note: string) => Promise<void>;
}

export const AlertTriageModal: React.FC<AlertTriageModalProps> = ({
  isOpen,
  onClose,
  alert,
  onAcknowledge,
  onResolve
}) => {
  const [resolutionNote, setResolutionNote] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen || !alert) return null;

  const handleAcknowledge = async () => {
    setLoading(true);
    setError(null);
    try {
      await onAcknowledge(alert);
      onClose();
    } catch (err: any) {
      setError(err.message || 'Failed to acknowledge alert');
    } finally {
      setLoading(false);
    }
  };

  const handleResolve = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!resolutionNote.trim()) {
      setError('Please provide clinical resolution notes.');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      await onResolve(alert, resolutionNote.trim());
      onClose();
    } catch (err: any) {
      setError(err.message || 'Failed to resolve alert');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-xl border border-slate-200 w-full max-w-lg overflow-hidden">
        <div className="bg-slate-900 px-6 py-4 flex items-center justify-between text-white">
          <div className="flex items-center space-x-2">
            <AlertTriangle className="w-5 h-5 text-rose-400" />
            <h3 className="font-semibold text-lg">Alert Clinical Triage</h3>
          </div>
          <button onClick={onClose} className="text-slate-400 hover:text-white transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-6 space-y-4">
          {error && (
            <div className="bg-rose-50 border border-rose-200 text-rose-700 px-4 py-3 rounded-xl text-sm">
              {error}
            </div>
          )}

          <div className="bg-slate-50 p-4 rounded-xl border border-slate-200 space-y-2">
            <div className="flex items-center justify-between">
              <span className="font-bold text-slate-900">{alert.patientName}</span>
              <span className={`px-2.5 py-0.5 rounded-full text-xs font-bold ${
                alert.riskCategory === 'HIGH RISK' ? 'bg-rose-100 text-rose-700' : 'bg-amber-100 text-amber-700'
              }`}>
                {alert.riskCategory} ({(alert.riskProbability * 100).toFixed(1)}%)
              </span>
            </div>

            <p className="text-xs text-slate-500">
              Episode #{alert.episodeNumber} • Occurrence Count: {alert.occurrenceCount}
            </p>

            {alert.contributingSignals.length > 0 && (
              <div className="mt-2 text-xs text-rose-700 space-y-1">
                <p className="font-semibold">Contributing Physiological Signals:</p>
                <ul className="list-disc list-inside pl-1 space-y-0.5">
                  {alert.contributingSignals.map((sig, i) => (
                    <li key={i}>{sig}</li>
                  ))}
                </ul>
              </div>
            )}
          </div>

          {alert.status === 'NEW' && (
            <div className="flex justify-end">
              <button
                type="button"
                onClick={handleAcknowledge}
                disabled={loading}
                className="w-full py-2.5 bg-amber-500 hover:bg-amber-600 text-white rounded-lg text-sm font-semibold flex items-center justify-center space-x-2 disabled:opacity-50"
              >
                <CheckCircle className="w-4 h-4" />
                <span>Acknowledge Alert</span>
              </button>
            </div>
          )}

          <form onSubmit={handleResolve} className="space-y-3 pt-2 border-t border-slate-200">
            <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider">
              Clinical Resolution Notes
            </label>
            <textarea
              value={resolutionNote}
              onChange={(e) => setResolutionNote(e.target.value)}
              placeholder="e.g. Administered 2L O2 via nasal cannula, patient SpO2 stabilized at 96%, physician notified."
              rows={3}
              className="w-full px-3 py-2 border border-slate-300 rounded-lg text-sm focus:ring-2 focus:ring-sky-500 focus:outline-none"
              required
            />

            <div className="flex justify-end space-x-3">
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
                className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white rounded-lg text-sm font-medium disabled:opacity-50 flex items-center space-x-2"
              >
                <FileText className="w-4 h-4" />
                <span>Resolve Alert</span>
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
