# RENTSAFE — Rental Evidence & Deposit Protection Platform

RENTSAFE is a complete **frontend-only** rental management, inspection checklist, evidence gallery, and deposit protection platform built for **Web** (React + TypeScript + Vite) and **Mobile** (React Native + Expo + TypeScript).

> **Important:** This repository runs completely locally with **zero API keys**, **zero paid services**, and **no external backend**. Data persists in browser `LocalStorage` (web) and `AsyncStorage` (mobile). Authentication is simulated locally for demonstration purposes and is not production-secure.

## Key Features

- **Role-Based Demo Authentication**: Tenant, Property Owner, Property Manager, and Admin demo accounts with login, registration, forgot/reset password demo flow, profile management, and password change.
- **Complete International Country & Phone Selector**: Powered by `libphonenumber-js` (240+ countries/territories), defaulting to India (`IN`, `+91`), with search by name, flag emoji, calling code, or ISO code and country-specific validation.
- **Light Mode & Dark Mode**: Persistent theme toggle on both web (`LocalStorage`) and mobile (`AsyncStorage`).
- **Property Management**: Full CRUD, search, status/type filters, File API image upload & preview, and delete confirmation.
- **Rental Management**: Lease creation, tenant assignment, date validation, security deposit tracking, end-rental flow, and rental history.
- **Inspection Management**: 3-step Move-In / Move-Out checklist wizard across Living Room, Bedroom, Kitchen, Bathroom, Balcony, and Other Areas with condition ratings (`Excellent`, `Good`, `Fair`, `Damaged`).
- **Evidence Management**: Local image upload & preview (original files preserved untouched), privacy warning banner, filters, preview modal, and authorized Manager/Admin removal workflow.
- **Inspection Acknowledgements**: Tenant and Owner demo accept / request-changes workflow with comments and explicit non-legal-signature disclaimers.
- **Maintenance Management**: Request creation, priority & status tracking, manager assignment, comments, and supporting image upload.
- **Move-In / Move-Out Comparison**: Side-by-side room condition, note, and evidence comparison with non-liability disclaimer.
- **Reports & Exports**: Printable views, client-side PDF (`jspdf` + `jspdf-autotable`), and CSV export.
- **In-App Notifications**: Role-scoped alerts, unread badges, mark as read, and mark all as read.

## Demo Login Credentials (Frontend Demo Only)

All demo accounts share password `Password123!`:

| Role | Email |
|------|-------|
| Tenant | `tenant@rentsafe.demo` |
| Property Owner | `owner@rentsafe.demo` |
| Property Manager | `manager@rentsafe.demo` |
| Admin | `admin@rentsafe.demo` |

## Quick Start

### Web Frontend
```bash
cd web
npm install
npm run dev
```

### Mobile Application (Expo)
```bash
cd mobile
npm install
npx expo start
```

## Verification Commands

```bash
# Web tests & production build
cd web
npm test
npm run build

# Mobile TypeScript check
cd mobile
npx tsc --noEmit
```

## Documentation Index

- [DEVELOPMENT_GUIDE.md](./DEVELOPMENT_GUIDE.md)
- [PROJECT_STRUCTURE.md](./PROJECT_STRUCTURE.md)
- [TESTING_REPORT.md](./TESTING_REPORT.md)
- [SECURITY.md](./SECURITY.md)
- [CONTRIBUTING.md](./CONTRIBUTING.md)
- [CHANGELOG.md](./CHANGELOG.md)
