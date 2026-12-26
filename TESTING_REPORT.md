# Testing Report

Baseline verification on `main` (`1a5f76a`):

## Web (`web/`)

- **Unit & Component Tests (`npm test`)**: **Passed**
  - Test Files: `1 passed (1)` (`src/test/rentsafe.test.tsx`)
  - Tests: `8 passed (8)`
  - Coverage includes:
    - Demo authentication, profile updates, password change, and LocalStorage persistence
    - Property CRUD with LocalStorage persistence
    - Rental creation, inspection acknowledgement, and maintenance status progression
    - Authorized evidence removal workflow and notification read state
    - Privacy warnings, demo record notices, and non-liability disclaimers
    - Complete international country list (>230 regions), shared calling codes (`+1`, `+44`), search by name/flag/code, and country-specific phone validation (including all seeded demo accounts)
    - Registration defaulting to India (`+91`) and saving `phoneCountryCode`, `phoneCallingCode`, and `phone` separately
    - Removal of the top Demo Mode banner and Light/Dark theme persistence in LocalStorage
- **Production Build (`npm run build`)**: **Passed**
  - `tsc -b && vite build` succeeded with 0 TypeScript errors.

## Mobile (`mobile/`)

- **TypeScript Check (`npx tsc --noEmit`)**: **Passed** (0 errors).

## Known Environment Notes

- `oxlint` native binary (`@oxlint/binding-win32-x64-msvc`) is blocked by local Windows Application Control policy; TypeScript strict compilation (`tsc -b`) serves as the primary static check.
- Automated visual/screenshot E2E tests in a real browser or Expo simulator have not yet been configured.
