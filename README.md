# 🛡️ RENTSAFE — Rental Evidence & Deposit Protection

[![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=white)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-Web%20%26%20Mobile-3178C6?logo=typescript&logoColor=white)](https://www.typescriptlang.org/)
[![Vite](https://img.shields.io/badge/Vite-8.4-646CFF?logo=vite&logoColor=white)](https://vite.dev/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-v4-06B6D4?logo=tailwindcss&logoColor=white)](https://tailwindcss.com/)
[![Expo](https://img.shields.io/badge/Expo-SDK%2058-000020?logo=expo&logoColor=white)](https://expo.dev/)

A responsive **Web** and **Mobile** frontend platform for move-in/move-out inspections, local photo evidence, maintenance tracking, and deposit protection — running **100% locally with zero API keys and no external backend**.

> [!IMPORTANT]
> **Frontend-Only Demo:** Data persists locally in `LocalStorage` (Web) and `AsyncStorage` (Mobile). There is no backend, database, cloud storage, or cross-device sync. Authentication is simulated locally and is not production-secure.

## Table of Contents

- [Overview & Problem Statement](#overview--problem-statement)
- [Key Features](#key-features)
- [Web Application Features](#web-application-features)
- [Mobile Application Features](#mobile-application-features)
- [User Roles](#user-roles)
- [Technology Stack](#technology-stack)
- [Project Folder Structure](#project-folder-structure)
- [Installation & Setup](#installation--setup)
- [Demo Login Credentials](#demo-login-credentials)
- [Testing Instructions](#testing-instructions)
- [Data Persistence](#data-persistence)
- [Limitations & Future Enhancements](#limitations--future-enhancements)
- [Contributing](#contributing)
- [License](#license)

## Overview & Problem Statement

Deposit disputes often stem from missing move-in/move-out records, disorganized photos, and unclear maintenance histories. **RENTSAFE** provides a structured, role-based workspace where tenants, owners, managers, and admins document room conditions, attach local evidence, record demo acknowledgements, compare inspections, and export reports.

## Key Features

- **Demo Auth & Profiles**: Login, register, forgot/reset password demo flow, avatar preview, preferences, and password change UI.
- **International Country & Phone Selector**: Complete `libphonenumber-js` dataset (240+ regions), defaulting to **India (`+91` 🇮🇳)**, searchable by name, flag, calling code, or ISO code with country-specific validation.
- **Light & Dark Mode**: Persistent theme toggle across Web and Mobile.
- **Properties & Rentals**: CRUD, search/filters, date validation, deposit tracking, end-rental flow, and history.
- **Inspections & Evidence**: 3-step Move-In/Move-Out checklists (`Excellent` / `Good` / `Fair` / `Damaged`), local uploads, preview-before-save, original-file preservation, and privacy warnings.
- **Acknowledgements, Maintenance & Comparison**: Demo accept/request-changes records, maintenance tickets with comments/priority/status, and side-by-side condition comparisons.
- **Reports & Notifications**: Print, client-side PDF (`jspdf`), and CSV exports; in-app role-scoped alerts with unread counts.

## Web Application Features

- Responsive sidebar + mobile drawer and header with **theme toggle**, notification bell, and profile link.
- Reusable UI system (`Button`, `Input`, `Select`, `Textarea`, `CountryPhoneInput`, `Card`, `Badge`, `Modal`, `ConfirmDialog`, `EmptyState`, `ToastContainer`).
- Routes: `/login`, `/register`, `/forgot-password`, `/reset-password`, `/dashboard`, `/properties`, `/rentals`, `/inspections`, `/evidence`, `/acknowledgements`, `/maintenance`, `/comparison`, `/reports`, `/notifications`, `/profile`.
- Printable reports (`@media print`), client-side PDF/CSV export, and Vitest + React Testing Library suite.

## Mobile Application Features

- Bottom tabs: **Dashboard**, **Properties**, **Inspections**, **Maintenance**, **Profile**.
- Interactive checklists, condition chips, camera/gallery picker (`expo-image-picker`) with privacy notice, property-scoped maintenance requests with status progression, notifications, and persistent Light/Dark mode.

## User Roles

| Capability | Tenant | Owner | Manager | Admin |
|------------|:------:|:-----:|:-------:|:-----:|
| Dashboard, Notifications & Profile | ✅ | ✅ | ✅ | ✅ |
| Properties & Rentals CRUD | View | ✅ | ✅ | ✅ |
| Create / Edit Inspections | ❌ | ✅ | ✅ | ✅ |
| Upload & Preview Evidence | ✅ | ✅ | ✅ | ✅ |
| Remove Evidence *(demo workflow)* | ❌ | ❌ | ✅ | ✅ |
| Demo Acknowledgements | ✅ | ✅ | View | View |
| Create Maintenance / Comment | ✅ | ✅ | ✅ | ✅ |
| Update Maintenance Status | ❌ | ✅ | ✅ | ✅ |
| Comparison & Reports (PDF/CSV/Print) | ✅ | ✅ | ✅ | ✅ |

## Technology Stack

| Layer | Web (`web/package.json`) | Mobile (`mobile/package.json`) |
|-------|--------------------------|--------------------------------|
| Framework | React `^19.3.1`, Vite `^8.4.5` | Expo `~58.1.5`, React Native `0.88.2` |
| Language | TypeScript `~7.1.2` | TypeScript `~6.0.3` |
| Styling / UI | Tailwind CSS `^4.3.5`, `lucide-react` `^1.96.0` | StyleSheet + `theme.ts` |
| Routing / Data | `react-router-dom` `^7.18.8`, `LocalStorage` | Tab Shell, `AsyncStorage` `2.2.0` |
| Media / Phone | File API, `libphonenumber-js` `^1.13.19` | `expo-image-picker` `~58.0.10` |
| Reports / Test | `jspdf` `^4.2.1`, `jspdf-autotable` `^5.0.9`, Vitest `^5.1.2`, `oxlint` | `tsc --noEmit` |

## Project Folder Structure

```text
RENTSAFE/
├── README.md
├── web/src/
│   ├── components/ui/   # Design system & CountryPhoneInput
│   ├── context/         # AuthContext, ThemeContext
│   ├── data/            # Local mock datasets
│   ├── layouts/         # DashboardLayout, AuthLayout
│   ├── pages/           # App & auth pages
│   ├── services/        # LocalStorage service layer & apiClient
│   ├── test/            # Vitest setup & tests
│   ├── types/           # TypeScript interfaces
│   └── utils/           # storage.ts, formatters.ts, phone.ts
└── mobile/
    ├── App.tsx          # Shell, theme toggle & bottom tabs
    └── src/             # context/, data/, screens/, theme.ts, types/
```

## Installation & Setup

Requires **Node.js 20+** and **npm 10+** (verified on `v24.13.0` / `11.6.2`).

```bash
# Web Frontend
cd web
npm install
npm run dev      # Start dev server (npm run build && npm run preview for prod)

# Mobile App (Expo)
cd mobile
npm install
npx expo start   # Or: npm run android | npm run ios | npm run web
```

## Demo Login Credentials

| Role | Email | Password |
|------|-------|----------|
| Tenant | `tenant@rentsafe.demo` | `Password123!` |
| Property Owner | `owner@rentsafe.demo` | `Password123!` |
| Property Manager | `manager@rentsafe.demo` | `Password123!` |
| Admin | `admin@rentsafe.demo` | `Password123!` |

*(Web also seeds a second tenant: `priya.nair@rentsafe.demo` / `Password123!`.)*

## Testing Instructions

```bash
cd web && npm test && npm run build   # Vitest + tsc -b + Vite build (optional: npm run lint)
cd mobile && npx tsc --noEmit         # Mobile TypeScript check
```

## Data Persistence

- **Web (`LocalStorage`)**: Uses `rentsafe_v1_*` keys for users, session, properties, rentals, inspections, evidence, maintenance, notifications, activities, and theme.
- **Mobile (`AsyncStorage`)**: Uses `rentsafe_mobile_state_v1` for session, users, inspections, evidence, maintenance, notifications, and theme.
- **Reset**: Clear browser site data (Web) or app storage (Mobile) to restore initial mock data.
- **Privacy & Disclaimers**: Avoid capturing people, ID documents, or personal belongings. Acknowledgements are demo records (not legal e-signatures), and comparisons do not prove damage fault.

## Limitations & Future Enhancements

- **Current Limitations**: Frontend-only (no backend, DB, or real auth), no cross-device sync, no email/SMS, browser `LocalStorage` quota (~5–10 MB) for base64 images, and no automated visual E2E suite.
- **Future Enhancements**: Spring Boot REST API + SQL database, JWT/OAuth auth with hashed passwords, encrypted cloud object storage, legally verified e-signatures, push/email alerts, and Playwright/Detox E2E tests.

## Contributing

1. Branch from `main` (`feature/...`, `fix/...`, `perf/...`, `docs/...`).
2. Keep PRs focused and follow Conventional Commits.
3. Run `npm test && npm run build` (Web) and `npx tsc --noEmit` (Mobile).
4. Never commit `node_modules/`, `dist/`, `.expo/`, `.env*`, or secrets.

## License

No root license file is currently included. `mobile/` retains the **MIT License** from the Expo template ([`mobile/LICENSE`](./mobile/LICENSE)).
