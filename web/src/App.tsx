import React, { useEffect, useState } from 'react';
import { onAuthStateChanged, signOut, User as FirebaseUser } from 'firebase/auth';
import {
  collection,
  onSnapshot,
  query,
  doc,
  setDoc,
  addDoc,
  updateDoc,
  serverTimestamp,
  where
} from 'firebase/firestore';
import { auth, db } from './firebase';
import {
  WorkspaceRole,
  Patient,
  Doctor,
  ClinicalAlert,
  VitalObservation,
  PredictionRecord,
  PatientThreshold
} from './types';

import { Navbar } from './components/Navbar';
import { Sidebar } from './components/Sidebar';
import { PatientModal } from './components/PatientModal';
import { RecordVitalsModal } from './components/RecordVitalsModal';
import { AlertTriageModal } from './components/AlertTriageModal';
import { ThresholdConfigModal } from './components/ThresholdConfigModal';

import { LoginPage } from './pages/LoginPage';
import { DoctorDashboard } from './pages/DoctorDashboard';
import { NurseDashboard } from './pages/NurseDashboard';
import { PatientsPage } from './pages/PatientsPage';
import { PatientDetailPage } from './pages/PatientDetailPage';
import { AlertsPage } from './pages/AlertsPage';
import { ThresholdsPage } from './pages/ThresholdsPage';

interface DemoSession {
  uid: string;
  email: string;
}

export const App: React.FC = () => {
  const [authUser, setAuthUser] = useState<FirebaseUser | null>(null);
  const [demoSession, setDemoSession] = useState<DemoSession | null>(null);

  const [userRole, setUserRole] = useState<WorkspaceRole>('DOCTOR');
  const [userDisplayName, setUserDisplayName] = useState<string>('Dr. Sarah Smith');
  const [loadingAuth, setLoadingAuth] = useState(true);

  const [currentTab, setCurrentTab] = useState<string>('dashboard');
  const [selectedPatient, setSelectedPatient] = useState<Patient | null>(null);

  // Firestore Collections State
  const [patients, setPatients] = useState<Patient[]>([]);
  const [doctors, setDoctors] = useState<Doctor[]>([]);
  const [alerts, setAlerts] = useState<ClinicalAlert[]>([]);
  const [observations, setObservations] = useState<VitalObservation[]>([]);
  const [predictions, setPredictions] = useState<PredictionRecord[]>([]);
  const [thresholdsMap, setThresholdsMap] = useState<Record<string, PatientThreshold>>({});

  // Modals
  const [isRegisterModalOpen, setIsRegisterModalOpen] = useState(false);
  const [isRecordVitalsModalOpen, setIsRecordVitalsModalOpen] = useState(false);
  const [vitalsPatient, setVitalsPatient] = useState<Patient | null>(null);

  const [isAlertModalOpen, setIsAlertModalOpen] = useState(false);
  const [selectedAlert, setSelectedAlert] = useState<ClinicalAlert | null>(null);

  const [isThresholdModalOpen, setIsThresholdModalOpen] = useState(false);
  const [thresholdPatient, setThresholdPatient] = useState<Patient | null>(null);

  const activeUid = authUser ? authUser.uid : (demoSession ? demoSession.uid : null);
  const activeEmail = authUser ? (authUser.email || '') : (demoSession ? demoSession.email : 'doctor.smith@vitalguard.io');

  useEffect(() => {
    const unsub = onAuthStateChanged(auth, async (user) => {
      setAuthUser(user);
      if (user) {
        setDemoSession(null);
        // Subscribe to user profile doc
        const userDocRef = doc(db, 'users', user.uid);
        onSnapshot(userDocRef, (snap) => {
          if (snap.exists()) {
            const data = snap.data();
            setUserRole((data.workspaceRole as WorkspaceRole) || 'DOCTOR');
            setUserDisplayName(data.displayName || 'Clinician');
          }
        });
      }
      setLoadingAuth(false);
    });

    return () => unsub();
  }, []);

  // Real-time Firestore Listeners
  useEffect(() => {
    if (!activeUid) return;

    const qPatients = query(collection(db, 'patients'), where('authorizedUids', 'array-contains', activeUid));
    const unsubPatients = onSnapshot(qPatients, (snap) => {
      const items: Patient[] = [];
      snap.forEach(d => items.push({ id: d.id, ...d.data() } as Patient));
      if (items.length > 0) {
        setPatients(items);
      } else {
        seedSyntheticInitialState(activeUid);
      }
    }, (err) => {
      console.warn('Patients stream notice:', err);
      seedSyntheticInitialState(activeUid);
    });

    const qDoctors = query(collection(db, 'doctors'), where('authorizedUids', 'array-contains', activeUid));
    const unsubDoctors = onSnapshot(qDoctors, (snap) => {
      const items: Doctor[] = [];
      snap.forEach(d => items.push({ id: d.id, ...d.data() } as Doctor));
      setDoctors(items);
    }, (err) => console.warn('Doctors stream notice:', err));

    const qAlerts = query(collection(db, 'alerts'), where('authorizedUids', 'array-contains', activeUid));
    const unsubAlerts = onSnapshot(qAlerts, (snap) => {
      const items: ClinicalAlert[] = [];
      snap.forEach(d => items.push({ id: d.id, ...d.data() } as ClinicalAlert));
      items.sort((a, b) => (b.updatedAt?.seconds || 0) - (a.updatedAt?.seconds || 0));
      setAlerts(items);
    }, (err) => console.warn('Alerts stream notice:', err));

    const qObs = query(collection(db, 'vital_observations'), where('authorizedUids', 'array-contains', activeUid));
    const unsubObs = onSnapshot(qObs, (snap) => {
      const items: VitalObservation[] = [];
      snap.forEach(d => items.push({ id: d.id, ...d.data() } as VitalObservation));
      setObservations(items);
    }, (err) => console.warn('Obs stream notice:', err));

    const qPreds = query(collection(db, 'predictions'), where('authorizedUids', 'array-contains', activeUid));
    const unsubPreds = onSnapshot(qPreds, (snap) => {
      const items: PredictionRecord[] = [];
      snap.forEach(d => items.push({ id: d.id, ...d.data() } as PredictionRecord));
      setPredictions(items);
    }, (err) => console.warn('Preds stream notice:', err));

    const qThresh = query(collection(db, 'patient_thresholds'), where('authorizedUids', 'array-contains', activeUid));
    const unsubThresh = onSnapshot(qThresh, (snap) => {
      const map: Record<string, PatientThreshold> = {};
      snap.forEach(d => {
        const item = { id: d.id, ...d.data() } as PatientThreshold;
        map[item.patientId] = item;
      });
      setThresholdsMap(map);
    }, (err) => console.warn('Thresholds stream notice:', err));

    return () => {
      unsubPatients();
      unsubDoctors();
      unsubAlerts();
      unsubObs();
      unsubPreds();
      unsubThresh();
    };
  }, [activeUid]);

  const seedSyntheticInitialState = (uid: string) => {
    const defaultDoc1: Doctor = {
      id: 'doc_101',
      ownerId: uid,
      authorizedUids: [uid],
      doctorCode: 'DOC-101',
      name: 'Dr. Sarah Smith',
      specialty: 'Critical Care & ICU'
    };
    const defaultDoc2: Doctor = {
      id: 'doc_102',
      ownerId: uid,
      authorizedUids: [uid],
      doctorCode: 'DOC-102',
      name: 'Dr. Marcus Vance',
      specialty: 'Pulmonology'
    };
    setDoctors([defaultDoc1, defaultDoc2]);

    const defaultPt1: Patient = {
      id: 'pt_9001',
      ownerId: uid,
      authorizedUids: [uid],
      patientCode: 'PT-9001',
      name: 'Eleanor Vance',
      age: 68,
      ward: 'ICU-Bay 01',
      assignedDoctorId: defaultDoc1.id,
      assignedDoctorName: defaultDoc1.name,
      activeAlertId: 'alert_9001',
      alertEpisodeCounter: 1,
      latestRiskProbability: 0.88,
      latestRiskCategory: 'HIGH RISK',
      latestVitalsSummary: 'HR 128 | BP 88/56 | SpO2 89% | RR 28'
    };
    const defaultPt2: Patient = {
      id: 'pt_9002',
      ownerId: uid,
      authorizedUids: [uid],
      patientCode: 'PT-9002',
      name: 'Robert Chen',
      age: 59,
      ward: 'Ward-3B',
      assignedDoctorId: defaultDoc2.id,
      assignedDoctorName: defaultDoc2.name,
      activeAlertId: '',
      alertEpisodeCounter: 0,
      latestRiskProbability: 0.45,
      latestRiskCategory: 'MODERATE RISK',
      latestVitalsSummary: 'HR 92 | BP 110/72 | SpO2 93% | RR 20'
    };
    const defaultPt3: Patient = {
      id: 'pt_9003',
      ownerId: uid,
      authorizedUids: [uid],
      patientCode: 'PT-9003',
      name: 'Sophia Martinez',
      age: 44,
      ward: 'Ward-2A',
      assignedDoctorId: defaultDoc1.id,
      assignedDoctorName: defaultDoc1.name,
      activeAlertId: '',
      alertEpisodeCounter: 0,
      latestRiskProbability: 0.08,
      latestRiskCategory: 'LOW RISK',
      latestVitalsSummary: 'HR 72 | BP 118/76 | SpO2 98% | RR 14'
    };

    setPatients([defaultPt1, defaultPt2, defaultPt3]);

    const defaultAlert: ClinicalAlert = {
      id: 'alert_9001',
      ownerId: uid,
      authorizedUids: [uid],
      patientId: defaultPt1.id,
      patientName: defaultPt1.name,
      assignedDoctorId: defaultDoc1.id,
      assignedDoctorName: defaultDoc1.name,
      latestPredictionId: 'pred_9001',
      episodeNumber: 1,
      riskProbability: 0.88,
      riskCategory: 'HIGH RISK',
      prototypeThreshold: 0.50,
      abnormalFlags: 3,
      contributingSignals: [
        'SpO₂ drop to 89% (+35% risk impact)',
        'Tachycardia 128 BPM (+22% risk impact)',
        'Tachypnea 28 rpm (+25% risk impact)'
      ],
      status: 'NEW',
      occurrenceCount: 1
    };
    setAlerts([defaultAlert]);

    const defaultObs: VitalObservation = {
      id: 'obs_9001',
      ownerId: uid,
      authorizedUids: [uid],
      patientId: defaultPt1.id,
      heartRate: 128,
      systolicBp: 88,
      diastolicBp: 56,
      spo2: 89,
      respiratoryRate: 28,
      temperatureC: 38.8,
      patientAge: 68,
      recordedByName: 'Nurse Clara Barton'
    };
    setObservations([defaultObs]);

    // Also attempt writing to Firestore in background
    try {
      setDoc(doc(db, 'patients', defaultPt1.id), defaultPt1);
      setDoc(doc(db, 'patients', defaultPt2.id), defaultPt2);
      setDoc(doc(db, 'patients', defaultPt3.id), defaultPt3);
      setDoc(doc(db, 'doctors', defaultDoc1.id), defaultDoc1);
      setDoc(doc(db, 'doctors', defaultDoc2.id), defaultDoc2);
      setDoc(doc(db, 'alerts', defaultAlert.id), defaultAlert);
      setDoc(doc(db, 'vital_observations', defaultObs.id), defaultObs);
    } catch (e) {
      console.warn('Synthetic Firestore seed notice:', e);
    }
  };

  if (loadingAuth) {
    return (
      <div className="min-h-screen bg-slate-900 flex items-center justify-center text-white text-sm">
        Connecting to VitalGuard AI Telemetry...
      </div>
    );
  }

  if (!activeUid) {
    return (
      <LoginPage
        onSuccess={(role) => setUserRole(role)}
        onDemoLogin={(role, name, email) => {
          const demoUid = `demo_${Date.now()}`;
          setUserRole(role);
          setUserDisplayName(name);
          setDemoSession({ uid: demoUid, email });
          seedSyntheticInitialState(demoUid);
        }}
      />
    );
  }

  const handleLogout = async () => {
    if (authUser) {
      await signOut(auth);
    }
    setAuthUser(null);
    setDemoSession(null);
  };

  const handleSwitchRole = async (newRole: WorkspaceRole) => {
    setUserRole(newRole);
    if (authUser) {
      try {
        await updateDoc(doc(db, 'users', authUser.uid), {
          workspaceRole: newRole,
          updatedAt: serverTimestamp()
        });
      } catch (e) {
        console.warn('Role switch sync notice:', e);
      }
    }
  };

  const handleCreatePatient = async (data: {
    name: string;
    age: number;
    ward: string;
    patientCode: string;
    assignedDoctor?: Doctor;
  }) => {
    const docId = `pt_${Date.now()}`;
    const newPt: Patient = {
      id: docId,
      ownerId: activeUid,
      authorizedUids: [activeUid],
      patientCode: data.patientCode,
      name: data.name,
      age: data.age,
      ward: data.ward,
      assignedDoctorId: data.assignedDoctor?.id || '',
      assignedDoctorName: data.assignedDoctor?.name || '',
      alertEpisodeCounter: 0,
      latestRiskProbability: 0.05,
      latestRiskCategory: 'LOW RISK'
    };

    setPatients(prev => [newPt, ...prev]);

    if (authUser) {
      try {
        await setDoc(doc(db, 'patients', docId), {
          ...newPt,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });

        await addDoc(collection(db, 'audit_logs'), {
          ownerId: activeUid,
          authorizedUids: [activeUid],
          actorName: userDisplayName,
          actorRole: userRole,
          action: 'CREATE_PATIENT',
          targetType: 'Patient',
          targetId: docId,
          summary: `Registered patient ${data.name} (${data.patientCode}) in ${data.ward}`,
          createdAt: serverTimestamp()
        });
      } catch (e) {
        console.warn('Create patient Firestore write notice:', e);
      }
    }
  };

  const handleAssignDoctor = async (patient: Patient, doctor: Doctor) => {
    setPatients(prev => prev.map(p => p.id === patient.id ? { ...p, assignedDoctorId: doctor.id, assignedDoctorName: doctor.name } : p));

    if (authUser) {
      try {
        const patientRef = doc(db, 'patients', patient.id);
        await updateDoc(patientRef, {
          assignedDoctorId: doctor.id,
          assignedDoctorName: doctor.name,
          updatedAt: serverTimestamp()
        });

        await addDoc(collection(db, 'audit_logs'), {
          ownerId: activeUid,
          authorizedUids: [activeUid],
          actorName: userDisplayName,
          actorRole: userRole,
          action: 'ASSIGN_DOCTOR',
          targetType: 'Patient',
          targetId: patient.id,
          summary: `Assigned patient ${patient.name} to ${doctor.name}`,
          createdAt: serverTimestamp()
        });
      } catch (e) {
        console.warn('Assign doctor sync notice:', e);
      }
    }
  };

  const handleRecordVitalsSubmit = async ({ patient, vitals, prediction }: any) => {
    const obsId = `obs_${Date.now()}`;
    const newObs: VitalObservation = {
      id: obsId,
      ownerId: activeUid,
      authorizedUids: [activeUid],
      patientId: patient.id,
      heartRate: vitals.heartRate,
      systolicBp: vitals.systolicBp,
      diastolicBp: vitals.diastolicBp,
      spo2: vitals.spo2,
      respiratoryRate: vitals.respiratoryRate,
      temperatureC: vitals.temperatureC,
      patientAge: patient.age,
      recordedByName: userDisplayName
    };
    setObservations(prev => [newObs, ...prev]);

    const predId = `pred_${Date.now()}`;
    const newPred: PredictionRecord = {
      id: predId,
      ownerId: activeUid,
      authorizedUids: [activeUid],
      patientId: patient.id,
      observationId: obsId,
      modelName: prediction.modelName,
      riskProbability: prediction.riskProbability,
      riskCategory: prediction.riskCategory,
      prototypeThreshold: prediction.prototypeThreshold,
      abnormalCount: prediction.abnormalCount,
      abnormalSignals: prediction.abnormalSignals,
      modelContributions: prediction.modelContributions,
      featureSummary: prediction.featureSummary,
      predictionStatus: 'COMPLETED'
    };
    setPredictions(prev => [newPred, ...prev]);

    const summaryStr = `HR ${vitals.heartRate} | BP ${vitals.systolicBp}/${vitals.diastolicBp} | SpO2 ${vitals.spo2}% | RR ${vitals.respiratoryRate}`;
    let activeAlertId = patient.activeAlertId || '';
    let episodeNum = patient.alertEpisodeCounter || 0;

    if (prediction.shouldTriggerAlert) {
      if (!activeAlertId) {
        episodeNum += 1;
        const newAlertId = `alert_${Date.now()}`;
        activeAlertId = newAlertId;

        const newAlert: ClinicalAlert = {
          id: newAlertId,
          ownerId: activeUid,
          authorizedUids: [activeUid],
          patientId: patient.id,
          patientName: patient.name,
          assignedDoctorId: patient.assignedDoctorId || '',
          assignedDoctorName: patient.assignedDoctorName || '',
          latestPredictionId: predId,
          episodeNumber: episodeNum,
          riskProbability: prediction.riskProbability,
          riskCategory: prediction.riskCategory === 'LOW RISK' ? 'MODERATE RISK' : prediction.riskCategory,
          prototypeThreshold: prediction.prototypeThreshold,
          abnormalFlags: prediction.abnormalCount,
          contributingSignals: prediction.abnormalSignals,
          status: 'NEW',
          occurrenceCount: 1
        };
        setAlerts(prev => [newAlert, ...prev]);
        if (authUser) {
          try {
            await setDoc(doc(db, 'alerts', newAlertId), { ...newAlert, createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
          } catch (e) { console.warn('Alert doc write notice:', e); }
        }
      } else {
        setAlerts(prev => prev.map(a => a.id === activeAlertId ? {
          ...a,
          latestPredictionId: predId,
          riskProbability: prediction.riskProbability,
          riskCategory: prediction.riskCategory === 'LOW RISK' ? 'MODERATE RISK' : prediction.riskCategory,
          abnormalFlags: prediction.abnormalCount,
          contributingSignals: prediction.abnormalSignals,
          occurrenceCount: a.occurrenceCount + 1
        } : a));
      }
    }

    setPatients(prev => prev.map(p => p.id === patient.id ? {
      ...p,
      latestRiskProbability: prediction.riskProbability,
      latestRiskCategory: prediction.riskCategory,
      latestVitalsSummary: summaryStr,
      activeAlertId,
      alertEpisodeCounter: episodeNum
    } : p));

    if (authUser) {
      try {
        await setDoc(doc(db, 'vital_observations', obsId), { ...newObs, createdAt: serverTimestamp() });
        await setDoc(doc(db, 'predictions', predId), { ...newPred, createdAt: serverTimestamp() });
        await updateDoc(doc(db, 'patients', patient.id), {
          latestRiskProbability: prediction.riskProbability,
          latestRiskCategory: prediction.riskCategory,
          latestVitalsSummary: summaryStr,
          activeAlertId,
          alertEpisodeCounter: episodeNum,
          updatedAt: serverTimestamp()
        });
      } catch (e) {
        console.warn('Record vitals Firestore write notice:', e);
      }
    }
  };

  const handleAcknowledgeAlert = async (alert: ClinicalAlert) => {
    setAlerts(prev => prev.map(a => a.id === alert.id ? {
      ...a,
      status: 'ACKNOWLEDGED',
      acknowledgedBy: userDisplayName
    } : a));

    if (authUser) {
      try {
        const alertRef = doc(db, 'alerts', alert.id);
        await updateDoc(alertRef, {
          status: 'ACKNOWLEDGED',
          acknowledgedBy: userDisplayName,
          updatedAt: serverTimestamp()
        });
      } catch (e) {
        console.warn('Acknowledge alert sync notice:', e);
      }
    }
  };

  const handleResolveAlert = async (alert: ClinicalAlert, note: string) => {
    setAlerts(prev => prev.map(a => a.id === alert.id ? {
      ...a,
      status: 'RESOLVED',
      acknowledgedBy: userDisplayName,
      resolutionNote: note
    } : a));

    setPatients(prev => prev.map(p => p.id === alert.patientId ? { ...p, activeAlertId: '' } : p));

    if (authUser) {
      try {
        const alertRef = doc(db, 'alerts', alert.id);
        await updateDoc(alertRef, {
          status: 'RESOLVED',
          acknowledgedBy: userDisplayName,
          resolutionNote: note,
          updatedAt: serverTimestamp()
        });

        const patientRef = doc(db, 'patients', alert.patientId);
        await updateDoc(patientRef, {
          activeAlertId: '',
          updatedAt: serverTimestamp()
        });
      } catch (e) {
        console.warn('Resolve alert sync notice:', e);
      }
    }
  };

  const handleSaveThreshold = async (patient: Patient, thresholdData: Partial<PatientThreshold>) => {
    const threshId = patient.id;
    const newThresh: PatientThreshold = {
      id: threshId,
      ownerId: activeUid,
      authorizedUids: [activeUid],
      patientId: patient.id,
      patientName: patient.name,
      minHeartRate: thresholdData.minHeartRate || 50,
      maxHeartRate: thresholdData.maxHeartRate || 110,
      minSystolicBp: thresholdData.minSystolicBp || 90,
      maxSystolicBp: thresholdData.maxSystolicBp || 160,
      minDiastolicBp: 50,
      maxDiastolicBp: 100,
      minSpo2: thresholdData.minSpo2 || 92,
      minRespiratoryRate: thresholdData.minRespiratoryRate || 10,
      maxRespiratoryRate: thresholdData.maxRespiratoryRate || 24,
      minTemperatureC: thresholdData.minTemperatureC || 35.5,
      maxTemperatureC: thresholdData.maxTemperatureC || 38.3,
      alertsEnabled: thresholdData.alertsEnabled ?? true,
      updatedByName: userDisplayName
    };

    setThresholdsMap(prev => ({ ...prev, [patient.id]: newThresh }));

    if (authUser) {
      try {
        const threshRef = doc(db, 'patient_thresholds', threshId);
        await setDoc(threshRef, {
          ...newThresh,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });
      } catch (e) {
        console.warn('Save threshold sync notice:', e);
      }
    }
  };

  const newAlertsCount = alerts.filter(a => a.status === 'NEW').length;

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <Navbar
        userEmail={activeEmail}
        userRole={userRole}
        displayName={userDisplayName}
        onLogout={handleLogout}
        onSwitchRole={handleSwitchRole}
      />

      <div className="flex-1 flex max-w-7xl mx-auto w-full">
        <Sidebar
          currentTab={selectedPatient ? 'patients' : currentTab}
          onSelectTab={(tab) => {
            setSelectedPatient(null);
            setCurrentTab(tab);
          }}
          userRole={userRole}
          newAlertsCount={newAlertsCount}
        />

        <main className="flex-1 p-6 overflow-y-auto">
          {selectedPatient ? (
            <PatientDetailPage
              patient={selectedPatient}
              observations={observations}
              predictions={predictions}
              threshold={thresholdsMap[selectedPatient.id]}
              onBack={() => setSelectedPatient(null)}
              onOpenRecordVitalsModal={(p) => {
                setVitalsPatient(p);
                setIsRecordVitalsModalOpen(true);
              }}
              onOpenThresholdModal={(p) => {
                setThresholdPatient(p);
                setIsThresholdModalOpen(true);
              }}
            />
          ) : currentTab === 'dashboard' ? (
            userRole === 'DOCTOR' ? (
              <DoctorDashboard
                patients={patients}
                alerts={alerts}
                observations={observations}
                onSelectPatient={(p) => setSelectedPatient(p)}
                onOpenAlertModal={(a) => {
                  setSelectedAlert(a);
                  setIsAlertModalOpen(true);
                }}
                onOpenRecordVitalsModal={(p) => {
                  setVitalsPatient(p);
                  setIsRecordVitalsModalOpen(true);
                }}
              />
            ) : (
              <NurseDashboard
                patients={patients}
                doctors={doctors}
                alerts={alerts}
                observations={observations}
                onOpenRegisterModal={() => setIsRegisterModalOpen(true)}
                onOpenRecordVitalsModal={(p) => {
                  setVitalsPatient(p);
                  setIsRecordVitalsModalOpen(true);
                }}
                onSelectPatient={(p) => setSelectedPatient(p)}
              />
            )
          ) : currentTab === 'patients' ? (
            <PatientsPage
              patients={patients}
              doctors={doctors}
              onOpenRegisterModal={() => setIsRegisterModalOpen(true)}
              onOpenRecordVitalsModal={(p) => {
                setVitalsPatient(p);
                setIsRecordVitalsModalOpen(true);
              }}
              onSelectPatient={(p) => setSelectedPatient(p)}
              onAssignDoctor={handleAssignDoctor}
            />
          ) : currentTab === 'alerts' ? (
            <AlertsPage
              alerts={alerts}
              onOpenAlertModal={(a) => {
                setSelectedAlert(a);
                setIsAlertModalOpen(true);
              }}
            />
          ) : (
            <ThresholdsPage
              patients={patients}
              thresholdsMap={thresholdsMap}
              onOpenThresholdModal={(p) => {
                setThresholdPatient(p);
                setIsThresholdModalOpen(true);
              }}
            />
          )}
        </main>
      </div>

      <PatientModal
        isOpen={isRegisterModalOpen}
        onClose={() => setIsRegisterModalOpen(false)}
        doctors={doctors}
        onSubmit={handleCreatePatient}
      />

      <RecordVitalsModal
        isOpen={isRecordVitalsModalOpen}
        onClose={() => setIsRecordVitalsModalOpen(false)}
        patient={vitalsPatient}
        patientThreshold={vitalsPatient ? thresholdsMap[vitalsPatient.id] : undefined}
        onSubmit={handleRecordVitalsSubmit}
      />

      <AlertTriageModal
        isOpen={isAlertModalOpen}
        onClose={() => setIsAlertModalOpen(false)}
        alert={selectedAlert}
        onAcknowledge={handleAcknowledgeAlert}
        onResolve={handleResolveAlert}
      />

      <ThresholdConfigModal
        isOpen={isThresholdModalOpen}
        onClose={() => setIsThresholdModalOpen(false)}
        patient={thresholdPatient}
        currentThreshold={thresholdPatient ? thresholdsMap[thresholdPatient.id] : undefined}
        onSave={handleSaveThreshold}
      />
    </div>
  );
};
