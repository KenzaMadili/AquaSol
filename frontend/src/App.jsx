import { lazy, Suspense } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import Login from "./pages/Login";
import Profile from "./pages/Profile";
import Farms from "./pages/Farms";
import FarmDetails from "./pages/FarmDetails";
import Dashboard from "./pages/Dashboard";
import ProtectedRoute from "./components/ProtectedRoute";
import AppLayout from "./components/AppLayout";
import { homePath } from "./services/auth";

// Page chargée à la demande : Recharts est lourd, inutile de le télécharger avant d'ouvrir la page.
const WaterManagement = lazy(() => import("./pages/WaterManagement"));

// Pages chargées à la demande : Recharts est lourd, inutile de le télécharger avant d'ouvrir la page.
const WaterManagement = lazy(() => import("./pages/WaterManagement"));
const SolarEnergy = lazy(() => import("./pages/SolarEnergy"));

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
            <Route
              path="/water"
              element={
                <Suspense fallback={pageFallback}>
                  <WaterManagement />
                </Suspense>
              }
            />
            <Route
              path="/solar"
              element={
                <Suspense fallback={pageFallback}>
                  <SolarEnergy />
                </Suspense>
              }
            />
          </Route>
        </Route>

        {/* Toute adresse inconnue renvoie vers la page d'accueil du rôle. */}
        <Route path="*" element={<Navigate to={homePath()} replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;