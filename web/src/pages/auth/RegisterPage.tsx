import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, UserPlus } from 'lucide-react';
import type { CountryCode } from 'libphonenumber-js';
import { Button, CountryPhoneInput, Input, Select } from '../../components/ui';
import { useAuth } from '../../context/AuthContext';
import { AuthLayout } from '../../layouts/AuthLayout';
import type { UserRole } from '../../types';
import { DEFAULT_COUNTRY_CODE, getCountryByCode, validatePhoneForCountry } from '../../utils/phone';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [phoneCountryCode, setPhoneCountryCode] = useState<CountryCode>(DEFAULT_COUNTRY_CODE);
  const [phoneCallingCode, setPhoneCallingCode] = useState<string>(
    getCountryByCode(DEFAULT_COUNTRY_CODE).callingCode
  );
  const [phone, setPhone] = useState('');
  const [role, setRole] = useState<UserRole>('tenant');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const validate = () => {
    const next: Record<string, string> = {};
    if (!name.trim()) next.name = 'Full name is required.';
    if (!email.trim()) {
      next.email = 'Email is required.';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      next.email = 'Enter a valid email address.';
    }
    const phoneCheck = validatePhoneForCountry(phone, phoneCountryCode);
    if (!phoneCheck.valid) {
      next.phone = phoneCheck.error || 'Enter a valid phone number.';
    }
    if (password.length < 6) next.password = 'Password must be at least 6 characters.';
    if (password !== confirmPassword) next.confirmPassword = 'Passwords do not match.';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    const res = register({
      name,
      email,
      password,
      role,
      phoneCountryCode,
      phoneCallingCode,
      phone,
    });
    if (res.success) {
      navigate('/dashboard');
    } else {
      setErrors({ form: res.message || 'Registration failed.' });
    }
  };

  return (
    <AuthLayout
      title="Create a demo account"
      subtitle="Register locally in your browser to test any RENTSAFE role."
    >
      {errors.form && (
        <div className="mb-4 flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-800">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{errors.form}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4" noValidate>
        <Input
          label="Full Name"
          placeholder="Jordan Taylor"
          value={name}
          onChange={(e) => setName(e.target.value)}
          error={errors.name}
          required
        />
        <Input
          label="Email Address"
          type="email"
          placeholder="jordan@example.com"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={errors.email}
          required
        />

        <CountryPhoneInput
          label="Phone Number"
          countryCode={phoneCountryCode}
          phone={phone}
          onCountryChange={(c) => {
            setPhoneCountryCode(c.code);
            setPhoneCallingCode(c.callingCode);
          }}
          onPhoneChange={(val) => setPhone(val)}
          error={errors.phone}
          required
        />

        <Select
          label="Account Role"
          value={role}
          onChange={(e) => setRole(e.target.value as UserRole)}
          options={[
            { value: 'tenant', label: 'Tenant' },
            { value: 'owner', label: 'Property Owner' },
            { value: 'manager', label: 'Property Manager' },
          ]}
        />

        <Input
          label="Password"
          type="password"
          placeholder="At least 6 characters"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={errors.password}
          required
        />
        <Input
          label="Confirm Password"
          type="password"
          placeholder="Re-enter password"
          value={confirmPassword}
          onChange={(e) => setConfirmPassword(e.target.value)}
          error={errors.confirmPassword}
          required
        />

        <Button type="submit" className="w-full" icon={<UserPlus className="h-4 w-4" />}>
          Create Demo Account
        </Button>

        <p className="text-center text-xs text-slate-600">
          Already have an account?{' '}
          <Link to="/login" className="font-medium text-blue-700 hover:underline">
            Sign in
          </Link>
        </p>
      </form>
    </AuthLayout>
  );
}
