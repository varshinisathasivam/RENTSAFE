import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { KeyRound, LogOut, Moon, Save, Shield, Sun, UserCircle } from 'lucide-react';
import type { CountryCode } from 'libphonenumber-js';
import { Badge, Button, Card, CardHeader, CountryPhoneInput, Input, Textarea } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { authService } from '../services/authService';
import { getRoleLabel } from '../utils/formatters';
import { DEFAULT_COUNTRY_CODE, getCountryByCode, validatePhoneForCountry } from '../utils/phone';

export function ProfilePage() {
  const { user, updateUser, logout, notify } = useAuth();
  const { theme, setTheme } = useTheme();
  const navigate = useNavigate();

  const [name, setName] = useState(user?.name || '');
  const [phoneCountryCode, setPhoneCountryCode] = useState<CountryCode>(
    (user?.phoneCountryCode as CountryCode) || DEFAULT_COUNTRY_CODE
  );
  const [phoneCallingCode, setPhoneCallingCode] = useState(
    user?.phoneCallingCode || getCountryByCode(user?.phoneCountryCode || DEFAULT_COUNTRY_CODE).callingCode
  );
  const [phone, setPhone] = useState(user?.phone || '');
  const [phoneError, setPhoneError] = useState('');
  const [bio, setBio] = useState(user?.bio || '');
  const [avatarUrl, setAvatarUrl] = useState(user?.avatarUrl || '');

  const [prefs, setPrefs] = useState(
    user?.notificationPreferences || {
      inspectionReminders: true,
      maintenanceUpdates: true,
      rentalAlerts: true,
      acknowledgementAlerts: true,
    }
  );
  const [privacy, setPrivacy] = useState(
    user?.privacySettings || {
      sharePhoneWithCounterparty: true,
      stripExifWarningAcknowledged: true,
      activityVisibility: 'team' as const,
    }
  );

  // Change password state
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [pwError, setPwError] = useState('');

  if (!user) return null;

  const handleAvatarUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      notify('error', 'Please select a valid image file.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') setAvatarUrl(reader.result);
    };
    reader.readAsDataURL(file);
  };

  const handleSaveProfile = (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      notify('error', 'Name is required.');
      return;
    }
    const phoneCheck = validatePhoneForCountry(phone, phoneCountryCode);
    if (!phoneCheck.valid) {
      setPhoneError(phoneCheck.error || 'Enter a valid phone number.');
      notify('error', phoneCheck.error || 'Enter a valid phone number.');
      return;
    }
    setPhoneError('');
    updateUser({
      name: name.trim(),
      phoneCountryCode,
      phoneCallingCode,
      phone: phone.trim(),
      bio: bio.trim(),
      avatarUrl,
      notificationPreferences: prefs,
      privacySettings: privacy,
    });
  };

  const handleChangePassword = (e: React.FormEvent) => {
    e.preventDefault();
    if (!currentPassword || !newPassword) {
      setPwError('All password fields are required.');
      return;
    }
    if (newPassword.length < 6) {
      setPwError('New password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setPwError('New passwords do not match.');
      return;
    }
    const res = authService.changePassword(user.id, currentPassword, newPassword);
    if (!res.success) {
      setPwError(res.message || 'Password update failed.');
      return;
    }
    setPwError('');
    setCurrentPassword('');
    setNewPassword('');
    setConfirmPassword('');
    notify('success', 'Demo password updated in LocalStorage.');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Profile &amp; Settings
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Manage your demo profile, notification preferences, privacy controls, and password.
          </p>
        </div>
        <Button
          variant="outline"
          className="text-rose-600 border-rose-200 hover:bg-rose-50"
          icon={<LogOut className="h-4 w-4" />}
          onClick={() => {
            logout();
            navigate('/login');
          }}
        >
          Sign Out
        </Button>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        {/* Profile Info Form */}
        <Card className="lg:col-span-2">
          <CardHeader
            title="Profile Information"
            subtitle="Stored locally in your browser"
            action={<Badge tone="blue">{getRoleLabel(user.role)}</Badge>}
          />

          <form onSubmit={handleSaveProfile} className="space-y-5">
            <div className="flex flex-wrap items-center gap-4">
              {avatarUrl ? (
                <img
                  src={avatarUrl}
                  alt={name}
                  className="h-16 w-16 rounded-full border border-slate-200 object-cover"
                />
              ) : (
                <div className="flex h-16 w-16 items-center justify-center rounded-full bg-blue-50 text-blue-700">
                  <UserCircle className="h-9 w-9" />
                </div>
              )}
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Profile Image Preview (File API)
                </label>
                <input
                  type="file"
                  accept="image/*"
                  onChange={handleAvatarUpload}
                  className="block text-xs text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-blue-50 file:px-3 file:py-1.5 file:text-xs file:font-semibold file:text-blue-700"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <Input
                label="Full Name"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
              />
              <Input label="Email Address" value={user.email} disabled helperText="Demo identifier" />
            </div>

            <CountryPhoneInput
              label="Phone Number"
              countryCode={phoneCountryCode}
              phone={phone}
              onCountryChange={(c) => {
                setPhoneCountryCode(c.code);
                setPhoneCallingCode(c.callingCode);
              }}
              onPhoneChange={(val) => {
                setPhone(val);
                if (phoneError) setPhoneError('');
              }}
              error={phoneError}
              required
            />

            <Textarea
              label="Bio / Notes"
              rows={3}
              value={bio}
              onChange={(e) => setBio(e.target.value)}
            />

            {/* Notification Preferences */}
            <div className="border-t border-slate-200 pt-4">
              <h4 className="mb-3 text-sm font-semibold text-slate-900">
                Notification Preferences
              </h4>
              <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2 text-sm">
                {[
                  { key: 'inspectionReminders', label: 'Inspection Reminders' },
                  { key: 'maintenanceUpdates', label: 'Maintenance Updates' },
                  { key: 'rentalAlerts', label: 'Rental & Lease Alerts' },
                  { key: 'acknowledgementAlerts', label: 'Acknowledgement Requests' },
                ].map((item) => (
                  <label key={item.key} className="flex items-center gap-2 text-slate-700 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={prefs[item.key as keyof typeof prefs]}
                      onChange={(e) =>
                        setPrefs({ ...prefs, [item.key]: e.target.checked })
                      }
                      className="h-4 w-4 rounded border-slate-300 text-blue-700"
                    />
                    <span className="text-xs font-medium">{item.label}</span>
                  </label>
                ))}
              </div>
            </div>

            {/* Privacy Settings */}
            <div className="border-t border-slate-200 pt-4">
              <h4 className="mb-3 flex items-center gap-1.5 text-sm font-semibold text-slate-900">
                <Shield className="h-4 w-4 text-blue-700" /> Privacy Settings
              </h4>
              <div className="space-y-2.5 text-xs">
                <label className="flex items-center gap-2 text-slate-700 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={privacy.sharePhoneWithCounterparty}
                    onChange={(e) =>
                      setPrivacy({ ...privacy, sharePhoneWithCounterparty: e.target.checked })
                    }
                    className="h-4 w-4 rounded border-slate-300 text-blue-700"
                  />
                  <span>Share phone number with assigned tenant/owner</span>
                </label>
                <label className="flex items-center gap-2 text-slate-700 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={privacy.stripExifWarningAcknowledged}
                    onChange={(e) =>
                      setPrivacy({ ...privacy, stripExifWarningAcknowledged: e.target.checked })
                    }
                    className="h-4 w-4 rounded border-slate-300 text-blue-700"
                  />
                  <span>Acknowledge evidence privacy guidelines before uploading</span>
                </label>
              </div>
            </div>

            {/* Appearance / Theme Preference */}
            <div className="border-t border-slate-200 pt-4">
              <h4 className="mb-3 text-sm font-semibold text-slate-900">Appearance</h4>
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() => setTheme('light')}
                  className={`inline-flex items-center gap-2 rounded-lg border px-3.5 py-2 text-xs font-semibold transition-colors cursor-pointer ${
                    theme === 'light'
                      ? 'border-blue-700 bg-blue-50 text-blue-700'
                      : 'border-slate-200 bg-white text-slate-600 hover:bg-slate-50'
                  }`}
                >
                  <Sun className="h-4 w-4" />
                  Light Mode
                </button>
                <button
                  type="button"
                  onClick={() => setTheme('dark')}
                  className={`inline-flex items-center gap-2 rounded-lg border px-3.5 py-2 text-xs font-semibold transition-colors cursor-pointer ${
                    theme === 'dark'
                      ? 'border-blue-600 bg-blue-50 text-blue-700'
                      : 'border-slate-200 bg-white text-slate-600 hover:bg-slate-50'
                  }`}
                >
                  <Moon className="h-4 w-4" />
                  Dark Mode
                </button>
              </div>
            </div>

            <div className="flex justify-end pt-2">
              <Button type="submit" icon={<Save className="h-4 w-4" />}>
                Save Profile &amp; Preferences
              </Button>
            </div>
          </form>
        </Card>

        {/* Change Password */}
        <Card className="h-fit">
          <CardHeader
            title="Change Password"
            subtitle="Local demo password update"
          />
          <form onSubmit={handleChangePassword} className="space-y-4">
            {pwError && (
              <p className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                {pwError}
              </p>
            )}
            <Input
              label="Current Password"
              type="password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              required
            />
            <Input
              label="New Password"
              type="password"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              required
            />
            <Input
              label="Confirm New Password"
              type="password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              required
            />
            <Button type="submit" className="w-full" icon={<KeyRound className="h-4 w-4" />}>
              Update Password
            </Button>
          </form>
        </Card>
      </div>
    </div>
  );
}
