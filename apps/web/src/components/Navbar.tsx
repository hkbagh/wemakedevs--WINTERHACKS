import { Link, useLocation } from 'react-router-dom';
import { ShieldCheck, TrainFront } from 'lucide-react';

export function Navbar() {
  const { pathname } = useLocation();

  return (
    <>
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-slate-900 focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-white"
      >
        Skip to main content
      </a>
      <header className="sticky top-0 z-30 border-b border-slate-200/90 bg-white/95 backdrop-blur-sm">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-3 sm:px-6">
          <Link
            to="/"
            className="flex min-w-0 items-center gap-2.5 rounded-lg text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
          >
            <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-slate-900 text-white">
              <TrainFront className="h-5 w-5" aria-hidden="true" />
            </span>
            <div className="min-w-0">
              <span className="block truncate text-base font-bold leading-tight tracking-tight">Late Pass</span>
              <span className="block truncate text-xs text-slate-500">Connection risk &amp; disruption assistant</span>
            </div>
          </Link>

          <nav aria-label="Primary navigation" className="flex shrink-0 items-center gap-1.5 text-sm">
            <Link
              to="/"
              className={`rounded-lg px-3 py-1.5 font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 ${
                pathname === '/'
                  ? 'bg-slate-900 text-white'
                  : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
              }`}
            >
              Planner
            </Link>
            <Link
              to="/verify"
              className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900 ${
                pathname.startsWith('/verify')
                  ? 'bg-slate-900 text-white'
                  : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
              }`}
            >
              <ShieldCheck className="h-4 w-4" aria-hidden="true" />
              Verify pass
            </Link>
          </nav>
        </div>
      </header>
    </>
  );
}
