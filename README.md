# 🛡️ RENTSAFE — Rental Evidence & Deposit Protection

[![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=white)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-Web%20%26%20Mobile-3178C6?logo=typescript&logoColor=white)](https://www.typescriptlang.org/)
[![Vite](https://img.shields.io/badge/Vite-8.4-646CFF?logo=vite&logoColor=white)](https://vite.dev/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-v4-06B6D4?logo=tailwindcss&logoColor=white)](https://tailwindcss.com/)
[![Expo](https://img.shields.io/badge/Expo-SDK%2058-000020?logo=expo&logoColor=white)](https://expo.dev/)
[![Frontend Only](https://img.shields.io/badge/Mode-Frontend--Only%20Demo-1D4ED8)](#16-data-persistence)

A modern, responsive **Web** and **Mobile** frontend platform for documenting rental property conditions, capturing local photographic evidence, recording demo acknowledgements, managing maintenance requests, and protecting security deposits — running **100% locally with zero API keys, zero paid services, and no external backend**.

> [!IMPORTANT]
> **Frontend-Only Application:** RENTSAFE currently operates strictly as a client-side application using browser `LocalStorage` (Web) and `AsyncStorage` (Mobile). There is **no backend server, no database integration, no cloud storage, and no cross-device synchronization**. Authentication is simulated locally for demonstration purposes only and is not production-secure.

---

## 📑 Table of Contents

1. [Project Overview](#1-project-overview)
2. [Problem Statement](#2-problem-statement)
3. [Project Objectives](#3-project-objectives)
4. [Key Features](#4-key-features)
5. [Web Application Features](#5-web-application-features)
6. [Mobile Application Features](#6-mobile-application-features)
7. [User Roles and Permissions](#7-user-roles-and-permissions)
8. [Technology Stack](#8-technology-stack)
9. [System Architecture](#9-system-architecture)
10. [Project Folder Structure](#10-project-folder-structure)
11. [Installation Requirements](#11-installation-requirements)
12. [Web Application Setup Instructions](#12-web-application-setup-instructions)
13. [Mobile Application Setup Instructions](#13-mobile-application-setup-instructions)
14. [Demo Login Credentials](#14-demo-login-credentials)
15. [Testing Instructions](#15-testing-instructions)
16. [Data Persistence](#16-data-persistence)
17. [Security and Privacy](#17-security-and-privacy)
18. [Current Limitations](#18-current-limitations)
19. [Future Enhancements](#19-future-enhancements)
20. [Contribution Guidelines](#20-contribution-guidelines)
21. [License Information](#21-license-information)

---

## 1. Project Overview

**RENTSAFE** brings transparency to residential leasing by providing a structured workspace where Tenants, Property Owners, Property Managers, and Administrators can manage properties, leases, move-in/move-out inspections, local photo evidence, acknowledgements, maintenance tickets, comparisons, and exportable reports.

The repository includes two standalone TypeScript frontend applications:
- **`web/`** — Full-featured web application built with React 19, TypeScript, Vite, Tailwind CSS v4, and React Router.
- **`mobile/`** — Cross-platform mobile application built with React Native, Expo, TypeScript, `expo-image-picker`, and `AsyncStorage`.

---

## 2. Problem Statement

Security deposit disputes between tenants and landlords frequently arise due to:
- Missing, informal, or poorly organized move-in and move-out inspection records.
- Scattered photographic evidence without room-level context or dates.
- Unclear maintenance tracking and lack of shared visibility across stakeholders.
- Manual, inconsistent reporting when comparing property conditions at lease end.

---

## 3. Project Objectives

- Provide a clean, structured **move-in and move-out inspection workflow** with room-by-room checklists and condition ratings.
- Enable **local, privacy-conscious evidence uploads and previews** without relying on paid third-party cloud storage.
- Support clear **role-based workflows** for Tenants, Property Owners, Property Managers, and Admins.
- Offer **objective move-in / move-out condition comparisons** and exportable PDF/CSV summaries.
- Deliver a **modular frontend service layer** that can later connect to a REST API backend without rewriting UI components.
- Support both **Light Mode and Dark Mode** with persistent user preference on Web and Mobile.

---

## 4. Key Features

- 🔐 **Demo Authentication & Profile Management** — Login, registration, forgot/reset password demo flow, profile editing, avatar preview, notification/privacy preferences, and password change UI.
- 🌍 **Complete International Country & Phone Selector** — Powered by `libphonenumber-js` (240+ countries and territories), defaulting to **India (`+91` 🇮🇳)**, searchable by country name, flag emoji, calling code, or ISO code, with country-specific validation and separate storage of region code, calling code, and phone number.
- 🌗 **Persistent Light Mode & Dark Mode** — Smooth theme toggle in both Web and Mobile headers and Profile/Settings screens, persisted locally (`LocalStorage` / `AsyncStorage`).
- 🏠 **Property & Rental Management** — Full CRUD, search, filters, lease date validation, security deposit tracking, end-rental flow, and rental history.
- 📋 **Inspection Checklists** — Step-by-step Move-In and Move-Out inspections across `Living Room`, `Bedroom`, `Kitchen`, `Bathroom`, `Balcony`, and `Other Areas` with `Excellent`, `Good`, `Fair`, and `Damaged` ratings.
- 📸 **Local Evidence Management** — Browser File API (Web) and camera/gallery picker (Mobile) with preview-before-save, original-file preservation flags, and privacy warnings.
- ✅ **Demo Inspection Acknowledgements** — Tenant and Owner accept / request-changes workflows with comments and explicit non-legal-signature disclaimers.
- 🔧 **Maintenance Tracking** — Create tickets, attach images, filter by priority/status, assign managers, update status, and post comments.
- 🔄 **Move-In / Move-Out Comparison** — Side-by-side room condition, notes, and evidence comparison highlighting improvements and deteriorations with an objective non-liability disclaimer.
- 📊 **Reports & Exports** — Property, Rental, Inspection, Maintenance, and Comparison reports with Print, client-side PDF (`jspdf` + `jspdf-autotable`), and CSV export.
- 🔔 **In-App Notifications** — Role-scoped alerts, reactive unread badge counters, mark as read, and mark all as read.

---

## 5. Web Application Features

Located in `web/`:
- Responsive sidebar navigation with mobile drawer and sticky header containing **Light/Dark theme toggle**, notification bell with live unread badge, and user profile link.
- Reusable UI design system (`Button`, `Input` with password visibility toggle, `Select`, `Textarea`, `CountryPhoneInput`, `Card`, `Badge`, `Modal`, `ConfirmDialog`, `EmptyState`, `ToastContainer`).
- Complete page suite:
  - **Auth**: `/login`, `/register`, `/forgot-password`, `/reset-password`
  - **Core**: `/dashboard`, `/properties`, `/rentals`, `/inspections`, `/evidence`, `/acknowledgements`, `/maintenance`, `/comparison`, `/reports`, `/notifications`, `/profile`
- Printable report layouts (`@media print`), client-side PDF generation (`jspdf` + `jspdf-autotable`), and CSV downloads.
- Pre-paint theme script in `web/index.html` to prevent light-mode flash on page refresh when Dark Mode is active.
- Automated unit and component tests using Vitest and React Testing Library.

---

## 6. Mobile Application Features

Located in `mobile/`:
- Clean bottom-tab navigation across **Dashboard**, **Properties**, **Inspections**, **Maintenance**, and **Profile**.
- **AuthScreen**: Demo Sign In / Register with quick role login buttons and theme toggle.
- **DashboardScreen**: Summary KPI cards, quick-action navigation buttons, and recent alerts.
- **PropertiesRentalsScreen**: Toggleable Properties and Rentals lists showing availability, term dates, rent, and security deposit details.
- **InspectionEvidenceScreen**: Interactive room checklist toggles, condition rating chips, **Expo camera & gallery image picker** (`expo-image-picker`) with permission handling, privacy warning banner, and local evidence gallery.
- **MaintenanceScreen**: Horizontal property selector chips, new maintenance request form with priority chips, and Manager/Owner/Admin status advancement (`Pending` → `In Progress` → `Completed`).
- **NotificationsProfileScreen**: User profile details, Light/Dark appearance selector, Sign Out button, and tap-to-mark-read notifications.
- Persistent **Light Mode / Dark Mode** and demo state using `@react-native-async-storage/async-storage`.

---

## 7. User Roles and Permissions

| Capability | Tenant | Property Owner | Property Manager | Admin |
|------------|:------:|:--------------:|:----------------:|:-----:|
| View Dashboard & Notifications | ✅ | ✅ | ✅ | ✅ |
| Browse Properties & Rentals | ✅ *(assigned)* | ✅ *(owned)* | ✅ *(all)* | ✅ *(all)* |
| Add / Edit / Delete Properties | ❌ | ✅ | ✅ | ✅ |
| Create / Edit / End Rentals | ❌ | ✅ | ✅ | ✅ |
| Create / Edit Inspections | ❌ | ✅ | ✅ | ✅ |
| View Inspection History | ✅ | ✅ | ✅ | ✅ |
| Upload & Preview Local Evidence | ✅ | ✅ | ✅ | ✅ |
| Remove Evidence *(authorized demo workflow)* | ❌ | ❌ | ✅ | ✅ |
| Submit Demo Inspection Acknowledgement | ✅ | ✅ | View Only | View Only |
| Create Maintenance Request & Comment | ✅ | ✅ | ✅ | ✅ |
| Update Maintenance Status & Assignment | ❌ | ✅ | ✅ | ✅ |
| Compare Move-In / Move-Out | ✅ | ✅ | ✅ | ✅ |
| View & Export Reports (PDF / CSV / Print) | ✅ | ✅ | ✅ | ✅ |
| Edit Profile, Theme & Preferences | ✅ | ✅ | ✅ | ✅ |

---

## 8. Technology Stack

### Web Frontend (`web/package.json`)

| Category | Technology | Version |
|----------|-----------|---------|
| UI Library | React / React DOM | `^19.3.1` |
| Language | TypeScript | `~7.1.2` |
| Build Tool | Vite | `^8.4.5` |
| Styling | Tailwind CSS / `@tailwindcss/vite` | `^4.3.5` |
| Routing | React Router (`react-router-dom`) | `^7.18.8` |
| Icons | Lucide React (`lucide-react`) | `^1.96.0` |
| Phone & Country Data | `libphonenumber-js` | `^1.13.19` |
| PDF Generation | `jspdf` / `jspdf-autotable` | `^4.2.1` / `^5.0.9` |
| Testing | Vitest / Testing Library / `jsdom` | `^5.1.2` / `^16.3.3` / `^29.1.1` |
| Linting | `oxlint` | `^1.98.0` |

### Mobile Frontend (`mobile/package.json`)

| Category | Technology | Version |
|----------|-----------|---------|
| Framework | Expo | `~58.1.5` |
| UI Runtime | React / React Native | `19.3.0` / `0.88.2` |
| Language | TypeScript | `~6.0.3` |
| Media Picker | `expo-image-picker` | `~58.0.10` |
| Local Persistence | `@react-native-async-storage/async-storage` | `2.2.0` |
| Status Bar | `expo-status-bar` | `~58.0.6` |

---

## 9. System Architecture

RENTSAFE uses a modular **local service layer** designed so backend REST APIs can be plugged in later without rewriting UI components:

```text
┌──────────────────────────────────────────────────────────┐
│                 Web UI (React + Vite)                    │
│   Pages  ──►  Context (Auth / Theme)  ──►  UI System     │
└───────────────────────────┬──────────────────────────────┘
                            │
                            ▼
┌──────────────────────────────────────────────────────────┐
│            Service Layer (web/src/services/)             │
│  authService • propertyService • rentalService           │
│  inspectionService • evidenceService • maintenanceService│
│  notificationService • reportService • apiClient         │
└───────────────────────────┬──────────────────────────────┘
                            │
                            ▼
┌──────────────────────────────────────────────────────────┐
│         Browser LocalStorage + File API (Offline)        │
│    (Seeded from local TypeScript mock datasets)          │
└──────────────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────────────┐
│             Mobile UI (React Native + Expo)              │
│  Screens  ──►  MobileAppContext  ──►  theme.ts           │
└───────────────────────────┬──────────────────────────────┘
                            │
                            ▼
┌──────────────────────────────────────────────────────────┐
│         AsyncStorage + expo-image-picker (Local)         │
└──────────────────────────────────────────────────────────┘
```

---

## 10. Project Folder Structure

```text
RENTSAFE/
├── .gitignore
├── README.md
├── web/
│   ├── index.html
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   └── src/
│       ├── components/ui/         # Reusable design system & CountryPhoneInput
│       ├── context/               # AuthContext, ThemeContext
│       ├── data/                  # Mock users, properties, rentals, inspections, evidence, maintenance, notifications
│       ├── layouts/               # DashboardLayout, AuthLayout
│       ├── pages/                 # All application pages
│       │   └── auth/              # Login, Register, ForgotPassword, ResetPassword
│       ├── services/              # LocalStorage service layer & reportService
│       ├── test/                  # Vitest setup & rentsafe.test.tsx
│       ├── types/                 # Shared TypeScript interfaces
│       ├── utils/                 # storage.ts, formatters.ts, phone.ts
│       ├── App.tsx                # React Router routes & providers
│       └── index.css              # Tailwind CSS v4 + dark mode styling
└── mobile/
    ├── App.tsx                    # App shell, header, theme toggle & bottom tabs
    ├── app.json                   # Expo configuration
    ├── LICENSE                    # MIT License (Expo template notice)
    ├── package.json
    ├── tsconfig.json
    └── src/
        ├── context/               # MobileAppContext (AsyncStorage persistence)
        ├── data/                  # Local mock datasets
        ├── screens/               # Auth, Dashboard, Properties/Rentals, Inspections/Evidence, Maintenance, Notifications/Profile
        ├── theme.ts               # Light & Dark mobile color palettes
        └── types/                 # Mobile TypeScript interfaces
```

---

## 11. Installation Requirements

- **Node.js**: v20 or newer *(verified in this workspace with `v24.13.0`)*
- **npm**: v10 or newer *(verified in this workspace with `11.6.2`)*
- **Web Browser**: Modern Chrome, Edge, Firefox, or Safari
- **Mobile Testing *(optional)***: Expo Go app on Android/iOS, or an Android Emulator / iOS Simulator

---

## 12. Web Application Setup Instructions

```bash
# 1. Navigate to the web directory
cd web

# 2. Install dependencies
npm install

# 3. Start the development server
npm run dev

# 4. Build for production
npm run build

# 5. Preview the production build
npm run preview
```

---

## 13. Mobile Application Setup Instructions

```bash
# 1. Navigate to the mobile directory
cd mobile

# 2. Install dependencies
npm install

# 3. Start the Expo development server
npx expo start

# Optional platform shortcuts:
npm run android   # Launch on Android emulator/device
npm run ios       # Launch on iOS simulator (macOS only)
npm run web       # Launch Expo web preview
```

---

## 14. Demo Login Credentials

All demo accounts are defined locally in `web/src/data/mockUsers.ts` and `mobile/src/data/mockData.ts` for frontend testing only:

| Role | Name | Email | Password |
|------|------|-------|----------|
| **Tenant** | Alex Morgan | `tenant@rentsafe.demo` | `Password123!` |
| **Property Owner** | Daniel Vance | `owner@rentsafe.demo` | `Password123!` |
| **Property Manager** | Elena Rostova | `manager@rentsafe.demo` | `Password123!` |
| **Admin** | Marcus Sterling | `admin@rentsafe.demo` | `Password123!` |

*(Web also includes an additional seeded Tenant account: `priya.nair@rentsafe.demo` / `Password123!`.)*

---

## 15. Testing Instructions

### Web Application
```bash
cd web

# Run unit & component tests (Vitest)
npm test

# Type-check & build production bundle
npm run build

# Run linter (if supported by your OS environment)
npm run lint
```

### Mobile Application
```bash
cd mobile

# Run TypeScript type check
npx tsc --noEmit
```

> **Note:** On some Windows environments with Application Control policies, the native `oxlint` binary may be blocked from executing. In that case, `tsc -b` (run via `npm run build`) provides full TypeScript checking.

---

## 16. Data Persistence

- **Web (`LocalStorage`)**: All keys are namespaced with `rentsafe_v1_` (`users`, `session`, `properties`, `rentals`, `inspections`, `evidence`, `maintenance`, `notifications`, `activities`, and `theme`). Refreshing the browser preserves your session, edits, uploaded previews, and selected theme.
- **Mobile (`AsyncStorage`)**: Persists session user, demo users, inspections, evidence previews, maintenance tickets, notifications, and theme under `rentsafe_mobile_state_v1`.
- **No Cross-Device Sync**: Because storage is strictly local to each browser or mobile device, changes made on Web do not automatically sync to Mobile (or between different browsers).
- **Resetting Demo Data**: Clearing browser site data / `localStorage` (Web) or clearing app storage (Mobile) resets the application back to its initial seeded mock datasets.

---

## 17. Security and Privacy

- **Demo Authentication Disclaimer**: Passwords and session IDs are stored in plain client-side storage for demo purposes only. **Never enter real passwords, banking credentials, or sensitive personal information.**
- **Evidence Privacy Warning**: Both Web and Mobile display a privacy reminder before image capture or upload:
  > *"Please avoid capturing people, identity documents or unrelated personal belongings."*
- **Local-Only Images**: Uploaded images remain local to the device/browser via the File API / `expo-image-picker` and are never transmitted to external cloud services. Original evidence data URLs are kept separate from preview references.
- **Inspection Acknowledgements Disclaimer**: Acknowledgements are explicitly labeled as **demo records**, not legally verified electronic signatures.
- **Move-In / Move-Out Comparison Disclaimer**: Comparisons summarize manually entered conditions and local evidence; they **do not** prove who caused any damage.

---

## 18. Current Limitations

- **Frontend-only**: No REST API backend, relational database, or server-side authorization is connected yet.
- **No cross-device synchronization**: Data is isolated per browser/device (`LocalStorage` / `AsyncStorage`).
- **No real email/SMS delivery**: Forgot Password and Notifications operate solely in-app for demo purposes.
- **LocalStorage size limits**: Storing many large high-resolution base64 images in browser `LocalStorage` can hit typical browser quota limits (~5–10 MB per origin).
- **No automated visual E2E tests**: Testing currently uses Vitest/jsdom on Web and `tsc --noEmit` on Mobile rather than browser/device screenshot automation.
- **Bundle size notice (Web)**: Client-side PDF generation (`jspdf` / `html2canvas`) and complete phone metadata (`libphonenumber-js`) produce a large bundle; dynamic imports for PDF export are recommended for further optimization.

---

## 19. Future Enhancements

- Connect the service layer (`web/src/services/` & mobile context) to a production backend (e.g., Spring Boot REST API + PostgreSQL/MySQL).
- Replace demo authentication with secure server-side auth (JWT / OAuth 2.0 + hashed passwords).
- Move evidence images to encrypted cloud/object storage with signed URLs and automated EXIF stripping.
- Add legally compliant electronic signatures and audit timestamps.
- Add email/push notifications for inspection reminders, maintenance updates, and lease expirations.
- Add automated end-to-end tests (Playwright / Detox) and CI/CD pipelines.

---

## 20. Contribution Guidelines

1. Fork or branch from `main` using a descriptive branch name (`feature/...`, `fix/...`, `perf/...`, `docs/...`).
2. Keep pull requests focused on a single logical change.
3. Follow Conventional Commits (e.g., `fix(auth): ...`, `feat(properties): ...`, `docs: ...`).
4. Run verification commands before opening a PR:
   - `cd web && npm test && npm run build`
   - `cd mobile && npx tsc --noEmit`
5. Never commit `node_modules/`, `dist/`, `.expo/`, `.env*`, API keys, tokens, or secrets.

---

## 21. License Information

- No root-level license file is currently included in this repository.
- The `mobile/` folder retains the **MIT License** from the Expo template (`Copyright (c) 2015-present 650 Industries, Inc. (aka Expo)`), available at [`mobile/LICENSE`](./mobile/LICENSE).
- Contact the repository owner before redistributing or using this project commercially.
