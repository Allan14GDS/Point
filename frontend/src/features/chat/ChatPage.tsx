import { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import { ThemeToggle } from "@/components/ThemeToggle";
import { Link, useLocation, useParams } from "react-router";
import { useReducedMotion } from "framer-motion";
import { ArrowLeft, LogIn, MessageCircle, Moon } from "lucide-react";
import { Ban, SearchX, WifiOff } from "lucide-react";
import { CenteredMessage } from "@/components/CenteredMessage";
import { useAuth } from "@/features/auth/AuthContext";
import { formatUpcoming } from "@/lib/format";
import { ChatComposer } from "./ChatComposer";
import { ChatStatusBadge } from "./ChatStatusBadge";
import { MessageList } from "./MessageList";
import { useChatRoom } from "./useChatRoom";

/** Distância do fim da lista abaixo da qual mensagens novas rolam a tela automaticamente. */
const STICK_THRESHOLD = 120;

export function ChatPage() {
  const { establishmentId = "" } = useParams();
  const { token, user, isAuthenticated, logout } = useAuth();
  const location = useLocation();
  const room = useChatRoom(establishmentId, token);
  const reduceMotion = useReducedMotion();

  const [sendError, setSendError] = useState<string | null>(null);
  /** O backend respondeu CHAT_CLOSED: bloqueia até o status voltar a "aberto". */
  const [closedByServer, setClosedByServer] = useState(false);

  const scrollRef = useRef<HTMLDivElement>(null);
  const stickToBottom = useRef(true);
  /** Distância até o fim antes de inserir mensagens antigas no topo (para manter a posição). */
  const prependAnchor = useRef<number | null>(null);

  const isOpen = room.establishment?.status.open ?? false;
  useEffect(() => {
    if (isOpen) setClosedByServer(false);
  }, [isOpen]);
  const canWrite = isOpen && !closedByServer;

  const onScroll = useCallback(() => {
    const el = scrollRef.current;
    if (el) stickToBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < STICK_THRESHOLD;
  }, []);

  // Ajusta a rolagem sempre que a lista muda, antes de pintar (sem "pulo" visual).
  useLayoutEffect(() => {
    const el = scrollRef.current;
    if (!el) return;
    if (prependAnchor.current !== null) {
      el.scrollTop = el.scrollHeight - prependAnchor.current;
      prependAnchor.current = null;
    } else if (stickToBottom.current) {
      el.scrollTo({ top: el.scrollHeight, behavior: reduceMotion || el.scrollTop === 0 ? "auto" : "smooth" });
    }
  }, [room.messages, reduceMotion]);

  // A área da lista encolhe quando aparecem o aviso de encerrado, o erro ou o teclado virtual:
  // quem estava no fim continua vendo a última mensagem.
  const ready = room.load === "ready";
  useEffect(() => {
    const el = scrollRef.current;
    if (!el || !ready) return;
    const observer = new ResizeObserver(() => {
      if (stickToBottom.current) el.scrollTop = el.scrollHeight;
    });
    observer.observe(el);
    return () => observer.disconnect();
  }, [ready]);

  async function loadOlder() {
    const el = scrollRef.current;
    if (el) prependAnchor.current = el.scrollHeight - el.scrollTop;
    const ok = await room.loadOlder();
    if (!ok) prependAnchor.current = null;
  }

  async function handleSend(content: string): Promise<boolean> {
    setSendError(null);
    stickToBottom.current = true;
    const result = await room.send(content);
    if (result.ok) return true;
    if (result.reason === "unauthorized") {
      // Sessão expirada: limpa e o rodapé passa a oferecer "Entrar" (volta a este chat após o login).
      logout();
      return false;
    }
    if (result.reason === "closed") setClosedByServer(true);
    setSendError(result.message);
    return false;
  }

  if (room.load === "not-found") {
    return (
      <CenteredMessage icon={SearchX} title="Esse point não existe mais." description="Ele pode ter saído do Point ou o link está errado." />
    );
  }
  if (room.load === "unavailable") {
    return (
      <CenteredMessage icon={Ban}
        title="Esse point não está disponível no momento."
        description="O estabelecimento está com a assinatura inativa. Volte mais tarde."
      />
    );
  }
  if (room.load === "error") {
    return (
      <CenteredMessage icon={WifiOff} title="Não deu para abrir o chat." description="Verifique sua conexão e tente de novo.">
        <button
          type="button"
          onClick={room.retry}
          className="mt-4 min-h-11 rounded-full bg-brand px-5 text-sm font-bold text-on-brand hover:bg-brand-hover"
        >
          Tentar de novo
        </button>
      </CenteredMessage>
    );
  }

  const est = room.establishment;
  const status = est?.status;
  const closed = room.load === "ready" && status !== undefined && !canWrite;

  return (
    <div className="mx-auto flex h-dvh max-w-2xl flex-col border-x border-line bg-canvas light:bg-[#FAF5EF]">
      <header className="flex items-center gap-3 border-b border-line bg-card/85 px-4 py-3 backdrop-blur-xl">
        <Link
          to={`/estabelecimentos/${establishmentId}`}
          aria-label="Voltar para a página do point"
          className="grid size-10 shrink-0 place-items-center rounded-full bg-peach text-hot transition-colors hover:bg-peach-strong"
        >
          <ArrowLeft size={20} strokeWidth={1.8} aria-hidden />
        </Link>
        <div className="min-w-0 flex-1">
          {est ? (
            <>
              <h1 className="truncate text-base leading-tight font-extrabold tracking-tight text-ink">{est.name}</h1>
              <div className="mt-1">
                <ChatStatusBadge status={est.status} timeZone={est.timezone} />
              </div>
            </>
          ) : (
            <div aria-hidden className="space-y-2">
              <div className="skeleton h-5 w-40 rounded-lg" />
              <div className="skeleton h-5 w-32 rounded-full" />
            </div>
          )}
        </div>
        <ThemeToggle />
      </header>

      <div
        ref={scrollRef}
        onScroll={onScroll}
        aria-busy={room.load === "loading"}
        className="flex-1 overflow-y-auto overscroll-contain px-4 py-3"
      >
        {room.load === "loading" && (
          <div aria-hidden className="space-y-3 py-4">
            <p className="sr-only">Carregando conversa…</p>
            <div className="skeleton h-10 w-2/3 rounded-2xl" />
            <div className="skeleton h-14 w-1/2 rounded-2xl" />
            <div className="skeleton ml-auto h-10 w-3/5 rounded-2xl" />
            <div className="skeleton h-10 w-2/5 rounded-2xl" />
          </div>
        )}

        {room.load === "ready" && (
          <>
            {room.hasOlder && (
              <div className="mb-3 text-center">
                <button
                  type="button"
                  onClick={loadOlder}
                  disabled={room.loadingOlder}
                  className="min-h-10 rounded-full bg-peach px-4 text-xs font-semibold text-hot hover:bg-peach-strong disabled:opacity-60"
                >
                  {room.loadingOlder ? "Carregando…" : "Carregar anteriores"}
                </button>
                {room.olderError && (
                  <p role="alert" className="mt-1 text-xs text-danger">
                    Não deu para carregar. Tente de novo.
                  </p>
                )}
              </div>
            )}

            {room.messages.length === 0 ? (
              <EmptyChat open={canWrite} />
            ) : (
              <MessageList messages={room.messages} currentUserId={user?.id ?? null} timeZone={est?.timezone} />
            )}
          </>
        )}
      </div>

      {closed && status && <ClosedCard nextOpensAt={status.nextOpensAt} timeZone={est?.timezone} notice={sendError} />}
      {isAuthenticated ? (
        <ChatComposer
          disabled={room.load !== "ready" || !canWrite}
          closed={closed}
          onSend={handleSend}
          error={closed ? null : sendError}
          onClearError={() => setSendError(null)}
        />
      ) : (
        !closed && <SignInPrompt from={location.pathname} notice={sendError} />
      )}
    </div>
  );
}

/** Chat encerrado (CHAT_CLOSED): o histórico segue legível; o card informa a próxima abertura no fuso do local. */
function ClosedCard({ nextOpensAt, timeZone, notice }: { nextOpensAt: string | null; timeZone?: string; notice: string | null }) {
  return (
    <div role="status" className="border-t border-line bg-card/85 px-4 pt-3 pb-4 backdrop-blur-xl">
      {notice && (
        <p role="alert" className="mb-2 text-sm text-danger">
          {notice}
        </p>
      )}
      <div className="flex items-start gap-3 rounded-2xl border border-line bg-card p-4 shadow-soft">
        <span aria-hidden className="grid size-10 shrink-0 place-items-center rounded-full bg-peach text-hot">
          <Moon size={20} strokeWidth={1.8} />
        </span>
        <div>
          <p className="font-bold text-ink">Chat encerrado</p>
          <p className="text-sm text-muted">
            {nextOpensAt
              ? `Novas mensagens liberadas quando o local abrir, ${formatUpcoming(nextOpensAt, timeZone)}. O histórico continua aqui.`
              : "O local está fechado agora. O histórico continua disponível."}
          </p>
        </div>
      </div>
    </div>
  );
}

function EmptyChat({ open }: { open: boolean }) {
  return (
    <div className="flex h-full flex-col items-center justify-center px-6 py-10 text-center">
      <span aria-hidden className="mb-4 grid size-16 place-items-center rounded-full bg-peach text-hot">
        {open ? <MessageCircle size={28} strokeWidth={1.8} /> : <Moon size={28} strokeWidth={1.8} />}
      </span>
      <p className="font-bold text-ink">{open ? "Puxe o primeiro assunto da noite" : "Nenhuma mensagem nesta noite"}</p>
      <p className="mt-1 max-w-xs text-sm text-muted">
        {open
          ? "Conte como está o clima: lotação, música, energia do lugar. A galera de olho aqui vai gostar."
          : "Quando o local abrir, o chat volta e a galera conta como está o ambiente."}
      </p>
    </div>
  );
}

/** Visitante: lê o chat, mas só envia depois de entrar. O login devolve para esta mesma página. */
function SignInPrompt({ from, notice }: { from: string; notice: string | null }) {
  return (
    <div className="border-t border-line bg-card/85 px-4 pt-3 pb-4 backdrop-blur-xl">
      {notice && (
        <p role="alert" className="mb-2 text-sm text-danger">
          {notice}
        </p>
      )}
      <p className="mb-2 text-sm text-muted">Entre para comentar como está o clima.</p>
      <Link
        to="/entrar"
        state={{ from }}
        className="flex min-h-12 items-center justify-center gap-2 rounded-full bg-brand px-4 text-sm font-bold text-on-brand shadow-soft transition-colors hover:bg-brand-hover"
      >
        <LogIn size={18} strokeWidth={1.8} aria-hidden />
        Entrar para participar
      </Link>
    </div>
  );
}
