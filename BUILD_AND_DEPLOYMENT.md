# VitalGuard AI — Build and Deployment Guide

---

## 1. Prerequisites & Environment Setup

- **Java JDK:** JDK 17 or JDK 21 (or Android Studio JBR).
- **Android Studio:** Android Studio Ladybug / Jellyfish or newer.
- **Node.js & npm:** Node.js v18+ and npm v9+ for Web Dashboard.
- **Gradle:** Gradle 8.x / 9.x (cached locally).

---

## 2. Building the Android Application

1. Open a terminal in the root project directory `C:/Users/ratho/Downloads/vitalguard-ai/`.
2. Build the Debug APK using Gradle:
   ```bash
   ./gradlew app:assembleDebug --no-configuration-cache
   ```
3. Verified Output Location:
   `app/build/outputs/apk/debug/app-debug.apk`

---

## 3. Building the Web Clinical Dashboard

1. Navigate to the `web/` directory:
   ```bash
   cd web
   ```
2. Install npm dependencies:
   ```bash
   npm install --no-audit --no-fund --legacy-peer-deps
   ```
3. Run local development server:
   ```bash
   npm run dev
   ```
   (Access dashboard at `http://localhost:3000`)

4. Build production static bundle:
   ```bash
   npm run build
   ```
5. Verified Output Location:
   `web/dist/` (contains `index.html`, `assets/index-*.js`, `assets/index-*.css`)

---

## 4. Firebase Hosting & Rules Deployment

To deploy Firestore security rules and Web Dashboard to Firebase:
```bash
firebase deploy --only firestore:rules,hosting
```
