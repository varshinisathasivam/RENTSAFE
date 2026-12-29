interface PageLoaderProps {
  label?: string;
}

export function PageLoader({ label = 'Loading page…' }: PageLoaderProps) {
  return (
    <div
      role="status"
      aria-live="polite"
      aria-busy="true"
      className="flex min-h-[50vh] w-full flex-col items-center justify-center gap-3 px-4 py-12 text-slate-600 dark:text-slate-300"
    >
      <div
        aria-hidden="true"
        className="h-8 w-8 animate-spin rounded-full border-3 border-slate-200 border-t-blue-700 dark:border-slate-700 dark:border-t-blue-400"
      />
      <span className="text-sm font-medium">{label}</span>
    </div>
  );
}
