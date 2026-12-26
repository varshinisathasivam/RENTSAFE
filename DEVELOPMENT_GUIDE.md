# Development Guide

## Prerequisites

- Node.js 20+ (verified on Node.js v24.13.0)
- npm 10+ (verified on npm 11.6.2)
- Expo Go app (optional, for testing the mobile app on a physical device)

## Web Development (`web/`)

```bash
cd web
npm install
npm run dev      # Start Vite dev server
npm test         # Run Vitest suite
npm run build    # Type-check with tsc -b and build production bundle to dist/
npm run preview  # Preview production build locally
```

## Mobile Development (`mobile/`)

```bash
cd mobile
npm install
npx expo start       # Start Expo Metro bundler
npx tsc --noEmit     # Type-check TypeScript files
```

## Architecture Notes

- **Service Layer Abstraction**: All web data operations live in `web/src/services/` and return typed `ApiResponse<T>` envelopes from `apiClient.ts`. To integrate a Spring Boot REST API later, replace the LocalStorage calls inside each service without rewriting UI components.
- **Theme Management**:
  - Web uses `ThemeContext` (`web/src/context/ThemeContext.tsx`) toggling `.dark` on `<html>`, persisted at `rentsafe_v1_theme` in LocalStorage.
  - Mobile uses `MobileAppContext` (`mobile/src/context/MobileAppContext.tsx`) with `getThemeColors(theme)` from `mobile/src/theme.ts`, persisted in AsyncStorage.
- **International Phone Handling**: Uses `libphonenumber-js` in `web/src/utils/phone.ts` and `web/src/components/ui/CountryPhoneInput.tsx`. Region code (`phoneCountryCode`), calling code (`phoneCallingCode`), and national phone (`phone`) are stored separately.
