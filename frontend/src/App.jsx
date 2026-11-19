import { BrowserRouter, Navigate, Route, Routes } from "react-router";
import Login from "./pages/Login";
import Profile from "./pages/Profile";
import Farms from "./pages/Farms";
import FarmDetails from "./pages/FarmDetails";
import ProtectedRoute from "./components/ProtectedRoute";
import WaterManagement from "./pages/WaterManagement";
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
            <Route path="/water" element={<WaterManagement />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/profile" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;