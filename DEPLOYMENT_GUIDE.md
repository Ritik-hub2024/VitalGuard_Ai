# VitalGuard AI — Deployment Guide

---

## 1. Overview

VitalGuard AI consists of an Android Client, a React Web Dashboard, and a Firebase Backend.

---

## 2. Cloud Firestore Deployment

Deploy Firestore security rules using Firebase CLI:
```bash
firebase deploy --only firestore:rules
```

---

## 3. Web Dashboard Hosting Deployment

Deploy static production bundle to Firebase Hosting:
```bash
cd web
npm run build
firebase deploy --only hosting
```

---

## 4. Android Release APK Build

To assemble a signed release APK:
```bash
./gradlew app:assembleRelease
```
Output location: `app/build/outputs/apk/release/app-release.apk`
