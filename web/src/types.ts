export type WorkspaceRole = 'DOCTOR' | 'NURSE' | 'PATIENT';

export interface UserProfile {
  id: string;
  userId: string;
  displayName: string;
  email: string;
  workspaceRole: WorkspaceRole;
  department?: string;
  createdAt?: any;
  updatedAt?: any;
}

export interface Doctor {
  id: string;
  ownerId: string;
  authorizedUids: string[];
  doctorCode: string;
  name: string;
  specialty: string;
  linkedUserId?: string;
  isSimulated?: boolean;
  createdAt?: any;
  updatedAt?: any;
}

export interface Patient {
  id: string;
  ownerId: string;
  authorizedUids: string[];
  patientCode: string;
  name: string;
  age: number;
  ward: string;
  assignedDoctorId?: string;
  assignedDoctorName?: string;
  activeAlertId?: string;
  alertEpisodeCounter: number;
  latestRiskProbability: number;
  latestRiskCategory: 'NONE' | 'LOW RISK' | 'MODERATE RISK' | 'HIGH RISK';
  latestVitalsSummary?: string;
  isSimulated?: boolean;
  createdAt?: any;
  updatedAt?: any;
}

export interface VitalObservation {
  id: string;
  ownerId: string;
  authorizedUids: string[];
  patientId: string;
  heartRate: number;
  systolicBp: number;
  diastolicBp: number;
  spo2: number;
  respiratoryRate: number;
  temperatureC: number;
  patientAge: number;
  recordedByName: string;
  isSimulated?: boolean;
  createdAt?: any;
}

export interface PredictionRecord {
  id: string;
  ownerId: string;
  authorizedUids: string[];
  patientId: string;
  observationId: string;
  modelName: string;
  riskProbability: number;
  riskCategory: 'LOW RISK' | 'MODERATE RISK' | 'HIGH RISK';
  prototypeThreshold: number;
  abnormalCount: number;
  abnormalSignals: string[];
  modelContributions: string[];
  featureSummary: string;
  predictionStatus: string;
  isSimulated?: boolean;
  createdAt?: any;
}

export interface ClinicalAlert {
  id: string;
  ownerId: string;
  authorizedUids: string[];
  patientId: string;
  patientName: string;
  assignedDoctorId?: string;
  assignedDoctorName?: string;
  latestPredictionId: string;
  episodeNumber: number;
  riskProbability: number;
  riskCategory: 'MODERATE RISK' | 'HIGH RISK';
  prototypeThreshold: number;
  abnormalFlags: number;
  contributingSignals: string[];
  status: 'NEW' | 'ACKNOWLEDGED' | 'RESOLVED';
  occurrenceCount: number;
  acknowledgedBy?: string;
  resolutionNote?: string;
  createdAt?: any;
  updatedAt?: any;
}

export interface PatientThreshold {
  id: string;
  ownerId: string;
  authorizedUids: string[];
  patientId: string;
  patientName: string;
  minHeartRate: number;
  maxHeartRate: number;
  minSystolicBp: number;
  maxSystolicBp: number;
  minDiastolicBp: number;
  maxDiastolicBp: number;
  minSpo2: number;
  minRespiratoryRate: number;
  maxRespiratoryRate: number;
  minTemperatureC: number;
  maxTemperatureC: number;
  alertsEnabled: boolean;
  updatedByName: string;
  createdAt?: any;
  updatedAt?: any;
}

export interface AuditLog {
  id: string;
  ownerId: string;
  authorizedUids: string[];
  actorName: string;
  actorRole: WorkspaceRole;
  action: string;
  targetType: string;
  targetId: string;
  summary: string;
  createdAt?: any;
}
