import { lazy, Suspense } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import Login from "./pages/Login";
import Profile from "./pages/Profile";
import Farms from "./pages/Farms";
import FarmDetails from "./pages/FarmDetails";
import Dashboard from "./pages/Dashboard";
import Weather from "./pages/Weather";
import ProtectedRoute from "./components/ProtectedRoute";
import AppLayout from "./components/AppLayout";
import { homePath } from "./services/auth";

const WaterManagement = lazy(() => import("./pages/WaterManagement"));
const SolarEnergy = lazy(() => import("./pages/SolarEnergy"));
const Irrigation = lazy(() => import("./pages/Irrigation"));
const Alerts = lazy(() => import("./pages/Alerts"));
const Soil = lazy(() => import("./pages/Soil"));
const Admin = lazy(() => import("./pages/Admin"));
const pageFallback = <p className="page-status page-content">Loading...</p>;

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route path="/dashboard" element={<Dashboard />} />
            <Route path="/profile" element={<Profile />} />
            <Route path="/farms" element={<Farms />} />
            <Route path="/farms/:farmId" element={<FarmDetails />} />
            <Route path="/weather" element={<Weather />} />
            <Route path="/water" element={<Suspense fallback={pageFallback}><WaterManagement /></Suspense>} />
            <Route path="/solar" element={<Suspense fallback={pageFallback}><SolarEnergy /></Suspense>} />
            <Route path="/irrigation" element={<Suspense fallback={pageFallback}><Irrigation /></Suspense>} />
            <Route path="/alerts" element={<Suspense fallback={pageFallback}><Alerts /></Suspense>} />
            <Route path="/soil" element={<Suspense fallback={pageFallback}><Soil /></Suspense>} />
            <Route path="/admin" element={<Suspense fallback={pageFallback}><Admin /></Suspense>} />
          </Route>
        </Route>
        <Route path="*" element={<Navigate to={homePath()} replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
