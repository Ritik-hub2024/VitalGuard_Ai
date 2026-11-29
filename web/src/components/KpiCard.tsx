import React from 'react';
import { LucideIcon } from 'lucide-react';

interface KpiCardProps {
  title: string;
  value: string | number;
  subtitle: string;
  icon: LucideIcon;
  variant?: 'blue' | 'rose' | 'emerald' | 'amber';
}

export const KpiCard: React.FC<KpiCardProps> = ({
  title,
  value,
  subtitle,
  icon: Icon,
  variant = 'blue'
}) => {
  const variantStyles = {
    blue: 'bg-sky-500/10 border-sky-500/30 text-sky-600',
    rose: 'bg-rose-500/10 border-rose-500/30 text-rose-600',
    emerald: 'bg-emerald-500/10 border-emerald-500/30 text-emerald-600',
    amber: 'bg-amber-500/10 border-amber-500/30 text-amber-600',
  };

  return (
    <div className="bg-white p-5 rounded-xl border border-slate-200 shadow-sm flex items-center justify-between">
      <div>
        <p className="text-xs font-semibold text-slate-500 uppercase tracking-wider">{title}</p>
        <p className="text-2xl font-bold text-slate-900 mt-1">{value}</p>
        <p className="text-xs text-slate-500 mt-1">{subtitle}</p>
      </div>
      <div className={`p-3 rounded-xl border ${variantStyles[variant]}`}>
        <Icon className="w-6 h-6" />
      </div>
    </div>
  );
};
