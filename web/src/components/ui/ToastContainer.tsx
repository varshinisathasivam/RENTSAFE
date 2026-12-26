import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';

export function ToastContainer() {
  const { toasts, dismissToast } = useAuth();

  if (toasts.length === 0) return null;

  return (
    <div className="no-print fixed bottom-4 right-4 z-[60] flex max-w-sm flex-col gap-2">
      {toasts.map((t) => {
        const styles =
          t.type === 'success'
            ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
            : t.type === 'error'
              ? 'border-rose-200 bg-rose-50 text-rose-900'
              : t.type === 'warning'
                ? 'border-amber-200 bg-amber-50 text-amber-900'
                : 'border-blue-200 bg-blue-50 text-blue-900';

        const Icon =
          t.type === 'success'
            ? CheckCircle2
            : t.type === 'error' || t.type === 'warning'
              ? AlertCircle
              : Info;

        return (
          <div
            key={t.id}
            className={`flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm shadow-md ${styles}`}
          >
            <Icon className="mt-0.5 h-4 w-4 shrink-0" />
            <span className="flex-1 font-medium">{t.text}</span>
            <button
              type="button"
              onClick={() => dismissToast(t.id)}
              className="rounded p-0.5 opacity-70 hover:opacity-100 cursor-pointer"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        );
      })}
    </div>
  );
}
