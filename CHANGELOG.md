# Changelog

All notable changes to RENTSAFE are documented in this file.

## [Unreleased]

### Added
- Project documentation suite (`README.md`, `DEVELOPMENT_GUIDE.md`, `PROJECT_STRUCTURE.md`, `TESTING_REPORT.md`, `SECURITY.md`, `CONTRIBUTING.md`, `CHANGELOG.md`).

### Planned / Pending Review (Open PRs)
- `feature/auth-security-improvements` (PR #1): input sanitization, validation utilities, stale session cleanup, and profile privilege-escalation guards.
- `feature/property-validation` (PR #2): duplicate property prevention, role checks, and field bounds validation.
- `feature/rental-workflow-improvements` (PR #3): date-range validation, active-unit conflict prevention, ended-rental reopening guard, and deposit summary helper.
- `perf/report-export-code-splitting` (PR #4): on-demand dynamic import of `jspdf` / `jspdf-autotable` (-44% initial web JS bundle) and CSV formula-injection neutralization.
- `feature/mobile-storage-reliability` (PR #5): AsyncStorage shape validation, storage error state, mobile input helpers, and role guards.

## [1.0.0] — 2026-12-26

### Added
- Complete RENTSAFE Web frontend (`web/`) with React 19, TypeScript, Vite, Tailwind CSS v4, React Router, Lucide Icons, and client-side PDF/CSV reporting.
- Complete RENTSAFE Mobile frontend (`mobile/`) with React Native, Expo, TypeScript, `expo-image-picker`, and `AsyncStorage`.
- Searchable international country selector and country-specific phone validation (`libphonenumber-js`, 240+ regions, default India `+91`).
- Persistent Light Mode and Dark Mode theme switching across both Web and Mobile.
- Removed the top header Demo Mode banner while preserving LocalStorage persistence and demo authentication.
