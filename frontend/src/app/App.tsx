import { Navigate, Route, Routes, useLocation } from "react-router";
import { motion } from "framer-motion";
import { MobileBottomNav } from "@/components/MobileBottomNav";
import { AgendaPage } from "@/features/agenda/AgendaPage";
import { LoginPage } from "@/features/auth/LoginPage";
import { RegisterPage } from "@/features/auth/RegisterPage";
import { ChatPage } from "@/features/chat/ChatPage";
import { PANEL_ROLES, RequireAuth } from "@/features/auth/RequireAuth";
import { PanelEstablishmentPage } from "@/features/owner/PanelEstablishmentPage";
import { PanelHomePage } from "@/features/owner/PanelHomePage";
import { HomePage } from "@/features/discovery/HomePage";
import { EstablishmentPage } from "@/features/point/EstablishmentPage";

export function App() {
  const location = useLocation();
  return (
    <>
      {/* Entrada leve a cada rota (MotionConfig reducedMotion="user" desliga o deslocamento com prefers-reduced-motion). */}
      <motion.div
        key={location.pathname}
        initial={{ opacity: 0, y: 6 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.18, ease: "easeOut" }}
        className="overflow-x-clip"
      >
        <Routes location={location}>
          <Route path="/" element={<HomePage />} />
          <Route path="/agenda" element={<AgendaPage />} />
          <Route path="/entrar" element={<LoginPage />} />
          <Route path="/cadastro" element={<RegisterPage />} />
          <Route path="/estabelecimentos/:establishmentId" element={<EstablishmentPage />} />
          <Route path="/estabelecimentos/:establishmentId/chat" element={<ChatPage />} />
          <Route
            path="/painel"
            element={
              <RequireAuth roles={PANEL_ROLES}>
                <PanelHomePage />
              </RequireAuth>
            }
          />
          <Route
            path="/painel/estabelecimentos/:establishmentId"
            element={
              <RequireAuth roles={PANEL_ROLES}>
                <PanelEstablishmentPage />
              </RequireAuth>
            }
          />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </motion.div>
      <MobileBottomNav />
    </>
  );
}
