import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { Navbar } from './components/Navbar';
import { PlannerPage } from './pages/PlannerPage';
import { DashboardPage } from './pages/DashboardPage';
import { VerifyPage } from './pages/VerifyPage';

export function App() {
  return (
    <BrowserRouter>
      <div className="min-h-screen bg-slate-50 text-slate-900">
        <Navbar />
        <Routes>
          <Route path="/" element={<PlannerPage />} />
          <Route path="/journey/:id" element={<DashboardPage />} />
          <Route path="/verify" element={<VerifyPage />} />
          <Route path="/verify/:passId" element={<VerifyPage />} />
        </Routes>
      </div>
    </BrowserRouter>
  );
}

export default App;
