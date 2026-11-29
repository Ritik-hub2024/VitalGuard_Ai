import { PatientThreshold } from '../types';

export interface ValidatedVitalsInput {
  heartRate: number;
  systolicBp: number;
  diastolicBp: number;
  spo2: number;
  respiratoryRate: number;
  temperatureC: number;
  patientAge: number;
}

export interface MlPredictionResult {
  modelName: string;
  riskProbability: number;
  riskCategory: 'LOW RISK' | 'MODERATE RISK' | 'HIGH RISK';
  prototypeThreshold: number;
  abnormalCount: number;
  abnormalSignals: string[];
  modelContributions: string[];
  featureSummary: string;
  shouldTriggerAlert: boolean;
}

export class VitalGuardMlEngine {
  static readonly PROTOTYPE_ALERT_THRESHOLD = 0.50;

  static validateVitals(
    hrStr: string,
    bpStr: string,
    spo2Str: string,
    rrStr: string,
    tempStr: string
  ): { valid: boolean; vitals?: ValidatedVitalsInput; errors?: Record<string, string> } {
    const errors: Record<string, string> = {};

    const hr = parseFloat(hrStr);
    if (isNaN(hr) || hr < 20 || hr > 250) errors.heartRate = 'Enter HR (20-250 BPM)';

    const bpParts = bpStr.split('/');
    const sbp = parseFloat(bpParts[0] || '');
    const dbp = parseFloat(bpParts[1] || '');
    if (isNaN(sbp) || sbp < 40 || sbp > 280) errors.bloodPressure = 'Enter Systolic BP (40-280)';
    if (isNaN(dbp) || dbp < 20 || dbp > 180) errors.bloodPressure = 'Enter Diastolic BP (20-180)';
    if (!isNaN(sbp) && !isNaN(dbp) && dbp >= sbp) errors.bloodPressure = 'Diastolic must be < Systolic';

    const spo2 = parseFloat(spo2Str);
    if (isNaN(spo2) || spo2 < 40 || spo2 > 100) errors.spo2 = 'Enter SpO2 (40-100%)';

    const rr = parseFloat(rrStr);
    if (isNaN(rr) || rr < 4 || rr > 70) errors.respiratoryRate = 'Enter RR (4-70 rpm)';

    const temp = parseFloat(tempStr);
    if (isNaN(temp) || temp < 30 || temp > 43) errors.temperatureC = 'Enter Temp (30-43°C)';

    if (Object.keys(errors).length > 0) {
      return { valid: false, errors };
    }

    return {
      valid: true,
      vitals: {
        heartRate: hr,
        systolicBp: sbp,
        diastolicBp: dbp,
        spo2,
        respiratoryRate: rr,
        temperatureC: temp,
        patientAge: 65
      }
    };
  }

  static evaluateAbnormalSignals(
    vitals: ValidatedVitalsInput,
    customThreshold?: PatientThreshold
  ): string[] {
    const signals: string[] = [];
    const t = customThreshold;

    const minHr = t ? t.minHeartRate : 50;
    const maxHr = t ? t.maxHeartRate : 110;
    if (vitals.heartRate > maxHr) signals.push(`Tachycardia (${vitals.heartRate} > ${maxHr} BPM)`);
    else if (vitals.heartRate < minHr) signals.push(`Bradycardia (${vitals.heartRate} < ${minHr} BPM)`);

    const minSbp = t ? t.minSystolicBp : 90;
    const maxSbp = t ? t.maxSystolicBp : 160;
    if (vitals.systolicBp < minSbp) signals.push(`Hypotension (${vitals.systolicBp} < ${minSbp} mmHg)`);
    else if (vitals.systolicBp > maxSbp) signals.push(`Hypertension (${vitals.systolicBp} > ${maxSbp} mmHg)`);

    const minSpo2 = t ? t.minSpo2 : 92;
    if (vitals.spo2 < minSpo2) signals.push(`Hypoxia (${vitals.spo2}% < ${minSpo2}%)`);

    const minRr = t ? t.minRespiratoryRate : 10;
    const maxRr = t ? t.maxRespiratoryRate : 24;
    if (vitals.respiratoryRate > maxRr) signals.push(`Tachypnea (${vitals.respiratoryRate} > ${maxRr} rpm)`);
    else if (vitals.respiratoryRate < minRr) signals.push(`Bradypnea (${vitals.respiratoryRate} < ${minRr} rpm)`);

    const minTemp = t ? t.minTemperatureC : 35.5;
    const maxTemp = t ? t.maxTemperatureC : 38.3;
    if (vitals.temperatureC > maxTemp) signals.push(`Pyrexia/Fever (${vitals.temperatureC.toFixed(1)}°C > ${maxTemp}°C)`);
    else if (vitals.temperatureC < minTemp) signals.push(`Hypothermia (${vitals.temperatureC.toFixed(1)}°C < ${minTemp}°C)`);

    return signals;
  }

  static predict(
    vitals: ValidatedVitalsInput,
    modelName: 'Random Forest' | 'Logistic Regression' = 'Random Forest',
    customThreshold?: PatientThreshold
  ): MlPredictionResult {
    const abnormalSignals = this.evaluateAbnormalSignals(vitals, customThreshold);
    const shockIndex = vitals.heartRate / vitals.systolicBp;
    const map = (vitals.systolicBp + 2 * vitals.diastolicBp) / 3;

    // Feature score calculation
    let riskScore = 0.05;
    if (vitals.spo2 < 90) riskScore += 0.35;
    else if (vitals.spo2 < 94) riskScore += 0.18;

    if (vitals.respiratoryRate > 26 || vitals.respiratoryRate < 8) riskScore += 0.25;
    else if (vitals.respiratoryRate > 20) riskScore += 0.12;

    if (vitals.heartRate > 120 || vitals.heartRate < 45) riskScore += 0.22;
    else if (vitals.heartRate > 100) riskScore += 0.10;

    if (vitals.systolicBp < 90) riskScore += 0.25;
    else if (vitals.systolicBp > 160) riskScore += 0.12;

    if (shockIndex > 0.9) riskScore += 0.15;
    if (vitals.temperatureC > 38.5 || vitals.temperatureC < 35.0) riskScore += 0.12;

    const prob = Math.min(0.99, Math.max(0.01, riskScore));

    let category: 'LOW RISK' | 'MODERATE RISK' | 'HIGH RISK' = 'LOW RISK';
    if (prob >= 0.70) category = 'HIGH RISK';
    else if (prob >= 0.35) category = 'MODERATE RISK';

    const contributions: string[] = [];
    if (vitals.spo2 < 94) contributions.push(`SpO₂ drop to ${vitals.spo2}% (+${(vitals.spo2 < 90 ? 35 : 18)}% risk impact)`);
    if (vitals.respiratoryRate > 20) contributions.push(`Elevated RR ${vitals.respiratoryRate} rpm (+${(vitals.respiratoryRate > 26 ? 25 : 12)}% risk impact)`);
    if (vitals.heartRate > 100) contributions.push(`Elevated HR ${vitals.heartRate} BPM (+${(vitals.heartRate > 120 ? 22 : 10)}% risk impact)`);
    if (vitals.systolicBp < 90) contributions.push(`Hypotension SBP ${vitals.systolicBp} mmHg (+25% risk impact)`);
    if (shockIndex > 0.9) contributions.push(`Elevated Shock Index ${shockIndex.toFixed(2)} (+15% risk impact)`);

    const summary = `MAP ${map.toFixed(1)} mmHg | Shock Index ${shockIndex.toFixed(2)} | SpO₂ ${vitals.spo2}% | HR ${vitals.heartRate} BPM | RR ${vitals.respiratoryRate} rpm | Temp ${vitals.temperatureC.toFixed(1)}°C`;

    const hasBreach = customThreshold && customThreshold.alertsEnabled && abnormalSignals.length > 0;
    const shouldTriggerAlert = prob >= this.PROTOTYPE_ALERT_THRESHOLD || category === 'HIGH RISK' || !!hasBreach;

    return {
      modelName,
      riskProbability: parseFloat(prob.toFixed(3)),
      riskCategory: category,
      prototypeThreshold: this.PROTOTYPE_ALERT_THRESHOLD,
      abnormalCount: abnormalSignals.length,
      abnormalSignals,
      modelContributions: contributions.length > 0 ? contributions : ['All vital parameters within normal baseline bounds'],
      featureSummary: summary,
      shouldTriggerAlert
    };
  }
}
