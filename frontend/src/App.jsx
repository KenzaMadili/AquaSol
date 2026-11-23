import { lazy, Suspense } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import Login from "./pages/Login";
import Profile from "./pages/Profile";
import Farms from "./pages/Farms";
import FarmDetails from "./pages/FarmDetails";
import ProtectedRoute from "./components/ProtectedRoute";
import AppLayout from "./components/AppLayout";

// Chargée à la demande : Recharts est lourd, inutile de le télécharger avant d'ouvrir la page.
const SolarEnergy = lazy(() => import("./pages/SolarEnergy"));

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />

        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route path="/profile" element={<Profile />} />
            <Route path="/farms" element={<Farms />} />
            <Route path="/farms/:farmId" element={<FarmDetails />} />
            <Route
              path="/solar"
              element={
                <Suspense fallback={<p className="page-status page-content">Loading...</p>}>
                  <SolarEnergy />
                </Suspense>
              }
            />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/profile" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;