import { Link, useLocation } from 'react-router-dom';
import { ShieldCheck, TrainFront } from 'lucide-react';

export function Navbar() {
  const { pathname } = useLocation();

  return (
    <header className="border-b border-slate-200 bg-white">
      <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-3.5 sm:px-6">
        <Link to="/" className="flex items-center gap-2.5 text-slate-900">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-slate-900 text-white">
            <TrainFront className="h-5 w-5" aria-hidden="true" />
          </span>
          <div>
            <span className="block text-base font-semibold leading-tight tracking-tight">Late Pass</span>
            <span className="block text-xs text-slate-500">Fog-mode connection monitor</span>
          </div>
        </Link>

        <nav className="flex items-center gap-2 text-sm">
          <Link
            to="/"
            className={`rounded-md px-3 py-1.5 font-medium transition-colors ${
              pathname === '/'
                ? 'bg-slate-900 text-white'
                : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
            }`}
          >
            Journey planner
          </Link>
          <Link
            to="/verify/LP-demo-check"
            className={`inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 font-medium transition-colors ${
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
  );
}
