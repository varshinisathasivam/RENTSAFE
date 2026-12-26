# 🛡️ RENTSAFE — Rental Evidence & Deposit Protection

RENTSAFE is a frontend-only **Web** and **Mobile** platform for managing rental properties, move-in/move-out inspections, local photographic evidence, maintenance requests, and deposit protection. It runs completely locally using `LocalStorage` (Web) and `AsyncStorage` (Mobile) with zero API keys, no external backend, and no cross-device synchronization.

## Key Features
- Role-based demo authentication, profiles, and password change UI.
- Complete international country selector (`libphonenumber-js`, 240+ regions, default India `+91`) with country-specific phone validation.
- Persistent **Light Mode** and **Dark Mode** across Web and Mobile.
- Properties & Rentals CRUD with search, filters, date validation, and deposit tracking.
- 3-step Move-In / Move-Out inspection checklists and local evidence upload/preview with privacy notices.
- Demo acknowledgements, maintenance tracking with comments/status, and side-by-side condition comparisons.
- Client-side PDF/CSV/Print reports and in-app notifications.

## Technology Stack
| Layer | Web (`web/`) | Mobile (`mobile/`) |
|-------|--------------|--------------------|
| Core | React 19, Vite 8.4, TypeScript | Expo SDK 58, React Native 0.88, TypeScript |
| UI & Data | Tailwind CSS v4, Lucide Icons, `react-router-dom`, `LocalStorage` | StyleSheet, `theme.ts`, `AsyncStorage` |
| Utilities | `libphonenumber-js`, `jspdf`, `jspdf-autotable`, Vitest | `expo-image-picker`, `tsc --noEmit` |

## User Roles
- **Tenant** — Views assigned rentals, uploads evidence, submits maintenance requests, and records demo acknowledgements.
- **Property Owner** — Manages owned properties/rentals, reviews inspections, updates maintenance, and submits demo acknowledgements.
- **Property Manager** — Oversees all properties, rentals, inspections, authorized evidence removal, and maintenance updates.
- **Admin** — Full platform access to all demo records, reports, and authorized evidence removal.

## Project Structure
```text
RENTSAFE/
├── web/src/      # components/, context/, data/, layouts/, pages/, services/, test/, types/, utils/
└── mobile/       # App.tsx, src/{context/, data/, screens/, theme.ts, types/}
```

## Getting Started
Requires **Node.js 20+** and **npm 10+**.

```bash
# Web application
cd web && npm install && npm run dev

# Mobile application (Expo)
cd mobile && npm install && npx expo start
```

## Demo Login Credentials
| Role | Email | Password |
|------|-------|----------|
| Tenant | `tenant@rentsafe.demo` | `Password123!` |
| Property Owner | `owner@rentsafe.demo` | `Password123!` |
| Property Manager | `manager@rentsafe.demo` | `Password123!` |
| Admin | `admin@rentsafe.demo` | `Password123!` |

## Testing Commands
```bash
cd web && npm test && npm run build
cd mobile && npx tsc --noEmit
```

## Current Limitations
- Frontend-only demo: no backend API, database, real authentication, or email/SMS alerts.
- Data is stored locally per device/browser with no cross-device sync and browser `LocalStorage` size limits for images.
- Acknowledgements are demo records (not legally verified e-signatures); comparisons do not prove damage fault.

## Future Scope
- Integrate a Spring Boot REST API with a relational database and JWT/OAuth authentication.
- Add encrypted cloud storage, legally verified e-signatures, push/email notifications, and E2E tests.
