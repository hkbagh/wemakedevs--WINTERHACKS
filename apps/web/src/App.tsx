import { lazy, Suspense } from 'react';
import { BrowserRouter, Link, Route, Routes } from 'react-router-dom';
import { ErrorBoundary } from './components/ErrorBoundary';
import { Navbar } from './components/Navbar';
import { Button } from './components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from './components/ui/card';
import { Skeleton } from './components/ui/skeleton';
import { PlannerPage } from './pages/PlannerPage';

const DashboardPage = lazy(() => import('./pages/DashboardPage'));
const VerifyPage = lazy(() => import('./pages/VerifyPage'));

function RouteLoadingFallback() {
  return (
    <main id="main-content" className="mx-auto max-w-5xl space-y-4 px-4 py-8 sm:px-6" aria-busy="true">
      <Skeleton className="h-8 w-64" />
      <Skeleton className="h-40 w-full" />
    </main>
  );
}

function NotFoundPage() {
  return (
    <main id="main-content" className="mx-auto max-w-2xl px-4 py-12 sm:px-6">
      <Card>
        <CardHeader>
          <CardTitle className="text-xl">Page not found</CardTitle>
          <CardDescription className="text-sm">The requested route does not exist.</CardDescription>
        </CardHeader>
        <CardContent>
          <Button asChild>
            <Link to="/">Go to journey planner</Link>
          </Button>
        </CardContent>
      </Card>
    </main>
  );
}

export function App() {
  return (
    <BrowserRouter>
      <div className="min-h-screen bg-background text-foreground">
        <Navbar />
        <ErrorBoundary>
          <Suspense fallback={<RouteLoadingFallback />}>
            <Routes>
              <Route path="/" element={<PlannerPage />} />
              <Route path="/journey/:id" element={<DashboardPage />} />
              <Route path="/verify" element={<VerifyPage />} />
              <Route path="/verify/:passId" element={<VerifyPage />} />
              <Route path="*" element={<NotFoundPage />} />
            </Routes>
          </Suspense>
        </ErrorBoundary>
      </div>
    </BrowserRouter>
  );
}

export default App;
