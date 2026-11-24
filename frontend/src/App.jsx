import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import Login from "./pages/Login";
import Profile from "./pages/Profile";
import Farms from "./pages/Farms";
import FarmDetails from "./pages/FarmDetails";
import ProtectedRoute from "./components/ProtectedRoute";
import { lazy, Suspense } from "react";
import Weather from "./pages/Weather";

// Loaded only when the user opens the page: Recharts stays out of the main bundle
const WaterManagement = lazy(() => import("./pages/WaterManagement"));
import AppLayout from "./components/AppLayout";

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
            <Route path="/weather" element={<Weather />} />
            <Route
              path="/water"
              element={
                <Suspense fallback={<p className="page-status page-content">Loading...</p>}>
                  <WaterManagement />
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