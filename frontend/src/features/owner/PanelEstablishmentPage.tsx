import { useState } from "react";
import { Link, useParams } from "react-router";
import { Skeleton } from "@/components/Skeleton";
import { AlertTriangle, CalendarDays, ChevronLeft, Clock, ExternalLink, Lock, SearchX, SlidersHorizontal, WifiOff } from "lucide-react";
import { ChatStatusBadge } from "@/features/chat/ChatStatusBadge";
import { CenteredMessage } from "@/components/CenteredMessage";
import { useAuth } from "@/features/auth/AuthContext";
import { SUBSCRIPTION_LABEL } from "./api";
import { AgendaTab } from "./AgendaTab";
import { HoursTab } from "./HoursTab";
import { PanelShell, type PanelTab } from "./PanelShell";
import { ProfileTab } from "./ProfileTab";
import { useOwnerEstablishment } from "./useOwnerEstablishment";

const TABS = [
  { id: "perfil", label: "Perfil", icon: SlidersHorizontal },
  { id: "horarios", label: "Horários & Exceções", icon: Clock },
  { id: "agenda", label: "Agenda", icon: CalendarDays },
] as const satisfies readonly PanelTab[];
type TabId = (typeof TABS)[number]["id"];

/** Painel de um point: sidebar no desktop, abas no mobile. Todas ficam montadas (só escondidas) para não perder edições em andamento. */
export function PanelEstablishmentPage() {
  const { establishmentId = "" } = useParams();
  const { token } = useAuth();
  const { detail, setDetail, load, refreshStatus, retry } = useOwnerEstablishment(establishmentId, token);
  const [tab, setTab] = useState<TabId>("perfil");

  if (load === "not-found") {
    return <CenteredMessage icon={SearchX} title="Esse point não existe." description="O link pode estar errado." />;
  }
  if (load === "forbidden") {
    return <CenteredMessage icon={Lock} title="Esse point não é seu." description="Você só pode gerenciar os points da sua conta." />;
  }
  if (load === "error") {
    return (
      <CenteredMessage icon={WifiOff} title="Não deu para abrir o painel." description="Verifique sua conexão e tente de novo.">
        <button
          type="button"
          onClick={retry}
          className="mt-4 min-h-11 rounded-full bg-brand px-5 text-sm font-bold text-on-brand hover:bg-brand-hover"
        >
          Tentar de novo
        </button>
      </CenteredMessage>
    );
  }
  if (load === "loading" || !detail || !token) {
    return (
      <PanelShell>
        <div aria-busy className="space-y-4">
          <Skeleton className="h-9 w-56" />
          <Skeleton className="h-64" />
        </div>
      </PanelShell>
    );
  }

  return (
    <PanelShell tabs={TABS} activeTab={tab} onTab={(id) => setTab(id as TabId)}>
      <Link to="/painel" className="mb-3 inline-flex items-center gap-1 text-sm font-semibold text-hot hover:underline">
        <ChevronLeft size={16} strokeWidth={1.8} aria-hidden />
        Meus locais
      </Link>
      <header className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <h1 className="text-2xl leading-tight font-extrabold tracking-tight text-ink sm:text-3xl">{detail.name}</h1>
          <div className="mt-2">
            <ChatStatusBadge status={detail.status} timeZone={detail.timezone} />
          </div>
        </div>
        <Link
          to={`/estabelecimentos/${detail.id}`}
          className="inline-flex min-h-11 items-center gap-2 rounded-full border border-line bg-raised px-4 text-sm font-semibold text-ink shadow-soft transition-colors hover:bg-peach"
        >
          Ver página pública
          <ExternalLink size={16} strokeWidth={1.8} aria-hidden className="text-muted" />
        </Link>
      </header>

      {!detail.manageable && (
        <p role="alert" className="mt-5 flex items-start gap-3 rounded-2xl bg-danger-bg px-4 py-3.5 text-sm text-danger ring-1 ring-danger/20">
          <AlertTriangle size={18} strokeWidth={1.8} aria-hidden className="mt-0.5 shrink-0" />
          <span>
            <span className="font-bold">{SUBSCRIPTION_LABEL[detail.subscriptionStatus]}:</span> você pode ver os dados, mas as
            alterações ficam bloqueadas até regularizar a assinatura.
          </span>
        </p>
      )}

      <div className="mt-6">
        <div id="panel-perfil" role="tabpanel" aria-label="Perfil" hidden={tab !== "perfil"}>
          <ProfileTab detail={detail} token={token} onSaved={setDetail} />
        </div>
        <div id="panel-horarios" role="tabpanel" aria-label="Horários e exceções" hidden={tab !== "horarios"}>
          <HoursTab
            detail={detail}
            token={token}
            onHoursSaved={(hours) => setDetail((d) => (d ? { ...d, regularHours: hours.regularHours, status: hours.status } : d))}
            onOverridesChanged={refreshStatus}
          />
        </div>
        <div id="panel-agenda" role="tabpanel" aria-label="Agenda e promoções" hidden={tab !== "agenda"}>
          <AgendaTab detail={detail} token={token} />
        </div>
      </div>
    </PanelShell>
  );
}
