import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { DashboardLayout } from '../layouts/DashboardLayout';
import { AcknowledgementsPage } from '../pages/AcknowledgementsPage';
import { LoginPage } from '../pages/auth/LoginPage';
import { RegisterPage } from '../pages/auth/RegisterPage';
import { ComparisonPage } from '../pages/ComparisonPage';
import { EvidencePage } from '../pages/EvidencePage';
import { ALL_COUNTRIES, filterCountries, validatePhoneForCountry } from '../utils/phone';
import { authService } from '../services/authService';
import { evidenceService } from '../services/evidenceService';
import { inspectionService } from '../services/inspectionService';
import { maintenanceService } from '../services/maintenanceService';
import { notificationService } from '../services/notificationService';
import { propertyService } from '../services/propertyService';
import { rentalService } from '../services/rentalService';

describe('RENTSAFE Local Services & Persistence', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('authenticates demo users, updates profile/password, and persists session in LocalStorage', () => {
    const res = authService.login('tenant@rentsafe.demo', 'Password123!');
    expect(res.success).toBe(true);
    expect(res.data?.role).toBe('tenant');

    const restored = authService.getCurrentUser();
    expect(restored?.email).toBe('tenant@rentsafe.demo');

    const updatedProfile = authService.updateProfile(restored!.id, { name: 'Alex Updated' });
    expect(updatedProfile.success).toBe(true);
    expect(authService.getCurrentUser()?.name).toBe('Alex Updated');

    const pwRes = authService.changePassword(restored!.id, 'Password123!', 'NewPass123!');
    expect(pwRes.success).toBe(true);

    authService.logout();
    expect(authService.getCurrentUser()).toBeNull();
  });

  it('performs Property CRUD with LocalStorage persistence', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    const initialCount = propertyService.list().data.length;

    const created = propertyService.create(
      {
        name: 'Test Villa',
        address: '100 Main St',
        city: 'Austin',
        state: 'TX',
        postalCode: '78701',
        type: 'House',
        rooms: 4,
        totalUnits: 1,
        availableUnits: 1,
        status: 'Available',
        description: 'Test property',
        ownerId: 'usr-owner-1',
        managerId: manager.id,
        monthlyRentDefault: 2400,
      },
      manager
    );

    expect(created.success).toBe(true);
    expect(propertyService.list().data.length).toBe(initialCount + 1);

    const updated = propertyService.update(created.data.id, { status: 'Occupied' }, manager);
    expect(updated.data?.status).toBe('Occupied');

    const deleted = propertyService.remove(created.data.id, manager);
    expect(deleted.success).toBe(true);
    expect(propertyService.list().data.length).toBe(initialCount);
  });

  it('creates rentals, records acknowledgements, and updates maintenance status', () => {
    const manager = authService.loginAsDemoRole('manager').data!;
    const rental = rentalService.create(
      {
        propertyId: 'prop-1',
        propertyName: 'Oakwood Residences',
        unitNumber: 'Unit 9C',
        tenantId: 'usr-tenant-1',
        tenantName: 'Alex Morgan',
        ownerId: 'usr-owner-1',
        managerId: manager.id,
        startDate: '2026-06-01',
        endDate: '2027-05-31',
        monthlyRent: 2300,
        securityDeposit: 2300,
        status: 'Active',
      },
      manager
    );
    expect(rental.success).toBe(true);

    const tenant = authService.loginAsDemoRole('tenant').data!;
    const ackRes = inspectionService.submitAcknowledgement(
      'insp-2',
      tenant,
      'Accepted',
      'Looks accurate'
    );
    expect(ackRes.success).toBe(true);
    expect(ackRes.data?.tenantAck.status).toBe('Accepted');

    const maint = maintenanceService.create(
      {
        propertyId: 'prop-1',
        propertyName: 'Oakwood Residences',
        roomName: 'Kitchen',
        title: 'Cabinet latch loose',
        description: 'Needs tightening',
        priority: 'Low',
        requestedById: tenant.id,
        requestedByName: tenant.name,
      },
      tenant
    );
    expect(maint.success).toBe(true);

    const statusRes = maintenanceService.updateStatus(maint.data.id, 'Completed', manager);
    expect(statusRes.data?.status).toBe('Completed');
  });

  it('enforces authorized evidence removal workflow and updates notifications', () => {
    const tenant = authService.loginAsDemoRole('tenant').data!;
    const manager = authService.loginAsDemoRole('manager').data!;
    const evList = evidenceService.list().data;
    expect(evList.length).toBeGreaterThan(0);

    const denied = evidenceService.removeAuthorized(evList[0].id, tenant, 'test');
    expect(denied.success).toBe(false);

    const allowed = evidenceService.removeAuthorized(evList[0].id, manager, 'Duplicate');
    expect(allowed.success).toBe(true);

    const beforeUnread = notificationService.unreadCount('manager');
    notificationService.markAllAsRead('manager');
    expect(notificationService.unreadCount('manager')).toBe(0);
    expect(beforeUnread).toBeGreaterThanOrEqual(0);
  });

  it('renders LoginPage, EvidencePage privacy warning, AcknowledgementsPage demo notice, and ComparisonPage disclaimer', () => {
    authService.loginAsDemoRole('tenant');
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter>
            <LoginPage />
            <EvidencePage />
            <AcknowledgementsPage />
            <ComparisonPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>
    );
    expect(screen.getByText(/Sign in to your account/i)).toBeInTheDocument();
    expect(
      screen.getByText(/Please avoid capturing people, identity documents or unrelated personal belongings/i)
    ).toBeInTheDocument();
    expect(screen.getByText(/not legally verified electronic signatures/i)).toBeInTheDocument();
    expect(screen.getByText(/does not prove who caused any damage/i)).toBeInTheDocument();
  });

  it('provides complete international countries, handles shared calling codes, searches by name/flag/code, and validates by country', () => {
    expect(ALL_COUNTRIES.length).toBeGreaterThan(230);

    const plusOne = filterCountries('+1');
    const codesInPlusOne = plusOne.map((c) => c.code);
    expect(codesInPlusOne).toContain('US');
    expect(codesInPlusOne).toContain('CA');

    expect(filterCountries('India').some((c) => c.code === 'IN' && c.callingCode === '+91')).toBe(
      true
    );
    expect(filterCountries('🇮🇳').some((c) => c.code === 'IN')).toBe(true);
    expect(filterCountries('+44').some((c) => c.code === 'GB')).toBe(true);

    expect(validatePhoneForCountry('9876543210', 'IN').valid).toBe(true);
    expect(validatePhoneForCountry('12345', 'IN').valid).toBe(false);
    expect(validatePhoneForCountry('2025550173', 'US').valid).toBe(true);

    // Ensure every seeded demo user has a valid phone number for their country code
    const allUsers = authService.getAllUsers();
    for (const u of allUsers) {
      expect(
        validatePhoneForCountry(u.phone, (u.phoneCountryCode || 'IN') as 'IN' | 'US').valid
      ).toBe(true);
    }
  });

  it('defaults RegisterPage to India (+91) and saves countryCode, callingCode, and phone separately in LocalStorage', () => {
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter>
            <RegisterPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>
    );

    const selectorBtn = screen.getByRole('button', { name: /Select country calling code/i });
    expect(selectorBtn).toHaveTextContent('+91');

    fireEvent.click(selectorBtn);
    const searchInput = screen.getByLabelText('Search country');
    fireEvent.change(searchInput, { target: { value: 'Canada' } });
    fireEvent.click(screen.getByRole('button', { name: /Canada/i }));
    expect(selectorBtn).toHaveTextContent('+1');

    fireEvent.change(screen.getByLabelText(/Full Name/i), { target: { value: 'Liam Chen' } });
    fireEvent.change(screen.getByLabelText(/Email Address/i), {
      target: { value: 'liam.chen@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/Phone Number/i), {
      target: { value: '4165550199' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), { target: { value: 'Secret123!' } });
    fireEvent.change(screen.getByLabelText(/Confirm Password/i), {
      target: { value: 'Secret123!' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Create Demo Account/i }));

    const savedUser = authService.getCurrentUser();
    expect(savedUser?.email).toBe('liam.chen@example.com');
    expect(savedUser?.phoneCountryCode).toBe('CA');
    expect(savedUser?.phoneCallingCode).toBe('+1');
    expect(savedUser?.phone).toBe('4165550199');
  });

  it('removes the Frontend Demo Mode banner and persists Light/Dark theme toggle in LocalStorage', () => {
    document.documentElement.classList.remove('dark');
    authService.loginAsDemoRole('manager');

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter>
            <DashboardLayout>
              <div>Dashboard Content</div>
            </DashboardLayout>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>
    );

    expect(
      screen.queryByText(/Frontend Demo Mode • LocalStorage Persistence/i)
    ).not.toBeInTheDocument();

    // Defaults to Light Mode
    expect(document.documentElement.classList.contains('dark')).toBe(false);

    // Toggle to Dark Mode
    const toggleBtn = screen.getByRole('button', { name: /Switch to dark mode/i });
    fireEvent.click(toggleBtn);
    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(JSON.parse(window.localStorage.getItem('rentsafe_v1_theme') || '"light"')).toBe('dark');

    // Toggle back to Light Mode
    const lightBtn = screen.getByRole('button', { name: /Switch to light mode/i });
    fireEvent.click(lightBtn);
    expect(document.documentElement.classList.contains('dark')).toBe(false);
    expect(JSON.parse(window.localStorage.getItem('rentsafe_v1_theme') || '"dark"')).toBe('light');
  });
});
