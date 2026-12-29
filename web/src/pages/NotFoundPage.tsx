import { ArrowLeft, Compass, Home } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Button } from '../components/ui/Button';
import { useAuth } from '../context/AuthContext';

export function NotFoundPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const homePath = user ? '/dashboard' : '/login';
  const homeLabel = user ? 'Back to Dashboard' : 'Go to Sign In';

  return (
    <main
      aria-labelledby="not-found-title"
      className="flex min-h-screen items-center justify-center bg-slate-50 px-4 py-12 dark:bg-slate-950"
    >
      <div className="w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-8 text-center shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-blue-50 text-blue-700 dark:bg-blue-950/60 dark:text-blue-400">
          <Compass className="h-7 w-7" aria-hidden="true" />
        </div>
        <p className="text-sm font-semibold tracking-wider text-blue-700 uppercase dark:text-blue-400">
          Error 404
        </p>
        <h1
          id="not-found-title"
          className="mt-2 text-2xl font-bold text-slate-900 dark:text-slate-100"
        >
          Page not found
        </h1>
        <p className="mt-2 text-sm text-slate-600 dark:text-slate-400">
          The page you tried to open does not exist or may have been moved.
        </p>
        <div className="mt-6 flex flex-col justify-center gap-3 sm:flex-row">
          <Button
            type="button"
            variant="primary"
            icon={<Home className="h-4 w-4" aria-hidden="true" />}
            onClick={() => navigate(homePath, { replace: true })}
          >
            {homeLabel}
          </Button>
          <Button
            type="button"
            variant="outline"
            icon={<ArrowLeft className="h-4 w-4" aria-hidden="true" />}
            onClick={() => navigate(-1)}
          >
            Go Back
          </Button>
        </div>
      </div>
    </main>
  );
}
