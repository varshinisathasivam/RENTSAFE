import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, KeyRound, LogIn } from 'lucide-react';
import { Button, Input } from '../../components/ui';
import { useAuth } from '../../context/AuthContext';
import { AuthLayout } from '../../layouts/AuthLayout';
import type { UserRole } from '../../types';

const DEMO_ACCOUNTS: { role: UserRole; label: string; email: string }[] = [
  { role: 'tenant', label: 'Tenant', email: 'tenant@rentsafe.demo' },
  { role: 'owner', label: 'Property Owner', email: 'owner@rentsafe.demo' },
  { role: 'manager', label: 'Property Manager', email: 'manager@rentsafe.demo' },
  { role: 'admin', label: 'Admin', email: 'admin@rentsafe.demo' },
];

export function LoginPage() {
  const { login, loginDemo } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState<{ email?: string; password?: string; form?: string }>({});

  const validate = () => {
    const next: typeof errors = {};
    if (!email.trim()) {
      next.email = 'Email address is required.';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      next.email = 'Please enter a valid email address.';
    }
    if (!password) {
      next.password = 'Password is required.';
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    const res = login(email, password);
    if (res.success) {
      navigate('/dashboard');
    } else {
      setErrors({ form: res.message || 'Sign in failed.' });
    }
  };

  const handleDemoLogin = (role: UserRole) => {
    loginDemo(role);
    navigate('/dashboard');
  };

  return (
    <AuthLayout
      title="Sign in to your account"
      subtitle="Access your rental properties, inspections, and evidence records."
    >
      <div className="mb-4 rounded-lg border border-blue-100 bg-blue-50/80 px-3.5 py-2.5 text-xs text-blue-900">
        <strong>Demo Notice:</strong> Authentication is simulated locally in your browser using
        LocalStorage. No external backend or API keys are used.
      </div>

      {errors.form && (
        <div className="mb-4 flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-800">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{errors.form}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4" noValidate>
        <Input
          label="Email Address"
          type="email"
          placeholder="tenant@rentsafe.demo"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={errors.email}
          required
        />

        <Input
          label="Password"
          type="password"
          placeholder="Enter your password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={errors.password}
          required
        />

        <div className="flex items-center justify-between text-xs">
          <Link to="/forgot-password" className="font-medium text-blue-700 hover:underline">
            Forgot password?
          </Link>
          <Link to="/register" className="font-medium text-blue-700 hover:underline">
            Create demo account
          </Link>
        </div>

        <Button type="submit" className="w-full" icon={<LogIn className="h-4 w-4" />}>
          Sign In
        </Button>
      </form>

      <div className="mt-6 border-t border-slate-200 pt-5">
        <div className="mb-3 flex items-center justify-between">
          <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Quick Demo Login
          </span>
          <span className="text-[11px] text-slate-400">Password: Password123!</span>
        </div>
        <div className="grid grid-cols-2 gap-2">
          {DEMO_ACCOUNTS.map((acc) => (
            <button
              key={acc.role}
              type="button"
              onClick={() => handleDemoLogin(acc.role)}
              className="flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-left text-xs transition-colors hover:border-blue-300 hover:bg-blue-50 cursor-pointer"
            >
              <KeyRound className="h-3.5 w-3.5 shrink-0 text-blue-700" />
              <div className="min-w-0">
                <span className="block font-semibold text-slate-800">{acc.label}</span>
                <span className="block truncate text-[10px] text-slate-500">{acc.email}</span>
              </div>
            </button>
          ))}
        </div>
      </div>
    </AuthLayout>
  );
}
