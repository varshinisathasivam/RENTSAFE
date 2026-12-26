import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CheckCircle2, Mail } from 'lucide-react';
import { Button, Input } from '../../components/ui';
import { AuthLayout } from '../../layouts/AuthLayout';
import { authService } from '../../services/authService';

export function ForgotPasswordPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [error, setError] = useState('');
  const [found, setFound] = useState(false);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      setError('Please enter a valid email address.');
      return;
    }
    const exists = authService
      .getAllUsers()
      .some((u) => u.email.toLowerCase() === email.trim().toLowerCase());
    if (!exists) {
      setError('No local demo account matches that email.');
      return;
    }
    setError('');
    setFound(true);
  };

  return (
    <AuthLayout
      title="Forgot password (Demo)"
      subtitle="Verify your local demo email to proceed to the demo password reset screen."
    >
      {found ? (
        <div className="space-y-4">
          <div className="flex items-start gap-2.5 rounded-lg border border-emerald-200 bg-emerald-50 p-3.5 text-sm text-emerald-900">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
            <span>
              Demo account verified for <strong>{email}</strong>. Since there is no email server,
              continue directly to reset your demo password.
            </span>
          </div>
          <Button
            className="w-full"
            onClick={() => navigate(`/reset-password?email=${encodeURIComponent(email)}`)}
          >
            Continue to Reset Password
          </Button>
        </div>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <Input
            label="Demo Account Email"
            type="email"
            placeholder="tenant@rentsafe.demo"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            error={error}
            required
          />
          <Button type="submit" className="w-full" icon={<Mail className="h-4 w-4" />}>
            Verify Email
          </Button>
        </form>
      )}

      <p className="mt-5 text-center text-xs text-slate-600">
        Remembered your password?{' '}
        <Link to="/login" className="font-medium text-blue-700 hover:underline">
          Back to Sign In
        </Link>
      </p>
    </AuthLayout>
  );
}
