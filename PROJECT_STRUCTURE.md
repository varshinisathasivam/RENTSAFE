# Project Structure

```text
RENTSAFE/
├── .gitignore
├── README.md
├── DEVELOPMENT_GUIDE.md
├── PROJECT_STRUCTURE.md
├── TESTING_REPORT.md
├── SECURITY.md
├── CONTRIBUTING.md
├── CHANGELOG.md
├── web/
│   ├── index.html
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   └── src/
│       ├── components/ui/      # Reusable design system (Button, Input, CountryPhoneInput, Modal, Card, Badge, etc.)
│       ├── context/            # AuthContext, ThemeContext
│       ├── data/               # Local mock datasets (users, properties, rentals, inspections, evidence, maintenance, notifications)
│       ├── layouts/            # DashboardLayout, AuthLayout
│       ├── pages/              # Dashboard, Properties, Rentals, Inspections, Evidence, Acknowledgements, Maintenance, Comparison, Reports, Notifications, Profile
│       │   └── auth/           # Login, Register, ForgotPassword, ResetPassword
│       ├── services/           # LocalStorage service layer & apiClient abstraction
│       ├── test/               # Vitest setup & test suite
│       ├── types/              # Shared TypeScript interfaces
│       ├── utils/              # storage.ts, formatters.ts, phone.ts
│       ├── App.tsx             # React Router routes & providers
│       └── index.css           # Tailwind CSS v4 + dark mode tokens
└── mobile/
    ├── App.tsx                 # Main shell, header theme toggle, bottom tab navigation
    ├── app.json
    ├── package.json
    ├── tsconfig.json
    └── src/
        ├── context/            # MobileAppContext (AsyncStorage persistence)
        ├── data/               # Local mock data
        ├── screens/            # Auth, Dashboard, Properties/Rentals, Inspections/Evidence, Maintenance, Notifications/Profile
        ├── theme.ts            # Light & Dark mobile color palettes
        └── types/              # Mobile TypeScript interfaces
```
