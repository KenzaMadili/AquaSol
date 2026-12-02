import { Navigate, Outlet } from "react-router";
import { isAuthenticated } from "../services/auth";

function ProtectedRoute() {
  return isAuthenticated() ? <Outlet /> : <Navigate to="/api/auth/login" replace />;
}

export default ProtectedRoute;