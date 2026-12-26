import React, { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { AlertCircle, CheckCircle2, KeyRound } from 'lucide-react';
import { Button, Input } from '../../components/ui';
import { AuthLayout } from '../../layouts/AuthLayout';
import { authService } from '../../services/authService';

export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();

  const [email, setEmail] = useState(params.get('email') || '');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim()) {
      setError('Email is required.');
      return;
    }
    if (newPassword.length < 6) {
      setError('New password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    const res = authService.resetPasswordDemo(email, newPassword);
    if (!res.success) {
      setError(res.message || 'Unable to reset demo password.');
      return;
    }
    setError('');
    setDone(true);
  };

  return (
    <AuthLayout
      title="Reset Password (Demo)"
      subtitle="Update your local demo account password stored in LocalStorage."
    >
      {done ? (
        <div className="space-y-4">
          <div className="flex items-start gap-2.5 rounded-lg border border-emerald-200 bg-emerald-50 p-3.5 text-sm text-emerald-900">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
            <span>Demo password updated successfully. You can now sign in.</span>
          </div>
          <Button className="w-full" onClick={() => navigate('/login')}>
            Go to Sign In
          </Button>
        </div>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          {error && (
            <div className="flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}
          <Input
            label="Account Email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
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
            Update Demo Password
          </Button>
        </form>
      )}

      <p className="mt-5 text-center text-xs text-slate-600">
        <Link to="/login" className="font-medium text-blue-700 hover:underline">
          Back to Sign In
        </Link>
      </p>
    </AuthLayout>
  );
}
