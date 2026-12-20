import { Link, useLocation } from 'react-router-dom';
import { Clock, ShieldCheck, TrainFront } from 'lucide-react';
import { Button } from './ui/button';

export function Navbar() {
  const { pathname } = useLocation();

  return (
    <>
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-primary focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-primary-foreground"
      >
        Skip to main content
      </a>
      <header className="sticky top-0 z-30 border-b border-border/90 bg-card/95 backdrop-blur-sm">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-3 sm:px-6">
          <Link
            to="/"
            className="flex min-w-0 items-center gap-2.5 rounded-lg text-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
          >
            <span className="relative flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-sm">
              <TrainFront className="h-5 w-5" aria-hidden="true" />
              <span
                className="absolute -right-1 -top-1 flex h-4 w-4 items-center justify-center rounded-full bg-amber-400 text-slate-950 ring-2 ring-card"
                aria-hidden="true"
              >
                <Clock className="h-2.5 w-2.5 stroke-[2.75]" />
              </span>
            </span>
            <div className="min-w-0">
              <span className="block truncate text-base font-bold leading-tight tracking-tight">Late Pass</span>
              <span className="block truncate text-xs text-muted-foreground">Connection risk assistant</span>
            </div>
          </Link>

          <nav aria-label="Primary navigation" className="flex shrink-0 items-center gap-1.5">
            <Button asChild variant={pathname === '/' ? 'default' : 'ghost'} size="sm">
              <Link to="/">Check route</Link>
            </Button>
            <Button asChild variant={pathname.startsWith('/verify') ? 'default' : 'ghost'} size="sm">
              <Link to="/verify">
                <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                Verify pass
              </Link>
            </Button>
          </nav>
        </div>
      </header>
    </>
  );
}
