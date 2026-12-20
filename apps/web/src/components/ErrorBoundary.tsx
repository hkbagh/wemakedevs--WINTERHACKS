import { Component, type ErrorInfo, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle } from 'lucide-react';
import { Alert, AlertDescription, AlertTitle } from './ui/alert';
import { Button } from './ui/button';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
}

export class ErrorBoundary extends Component<Props, State> {
  state: State = { hasError: false };

  static getDerivedStateFromError(): State {
    return { hasError: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    console.error('Unhandled UI error:', error, info.componentStack);
  }

  render() {
    if (this.state.hasError) {
      return (
        <main className="mx-auto max-w-2xl px-4 py-12 sm:px-6">
          <Alert variant="destructive" className="p-6">
            <AlertTriangle className="h-4 w-4" aria-hidden="true" />
            <AlertTitle>Something went wrong</AlertTitle>
            <AlertDescription className="mt-1">
              An unexpected error occurred while rendering this view.
            </AlertDescription>
            <div className="mt-4">
              <Button asChild size="sm">
                <Link to="/" onClick={() => this.setState({ hasError: false })}>
                  Return to planner
                </Link>
              </Button>
            </div>
          </Alert>
        </main>
      );
    }

    return this.props.children;
  }
}
