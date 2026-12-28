import { motion } from "framer-motion";
import { UserRound } from "lucide-react";
import { formatTime } from "@/lib/format";
import type { ChatMessage } from "./types";

/** Agrupa mensagens seguidas do mesmo autor em até 5 min (esconde nome repetido). */
const GROUP_MS = 5 * 60_000;

function sameGroup(prev: ChatMessage | undefined, cur: ChatMessage): boolean {
  if (!prev || !prev.author || !cur.author) return false;
  return (
    prev.author.id === cur.author.id &&
    new Date(cur.createdAt).getTime() - new Date(prev.createdAt).getTime() < GROUP_MS
  );
}

export function MessageList({
  messages,
  currentUserId,
  timeZone,
}: {
  messages: ChatMessage[];
  currentUserId: string | null;
  timeZone?: string;
}) {
  return (
    <ol className="space-y-0.5" aria-label="Mensagens">
      {messages.map((m, i) => {
        const mine = m.author !== null && m.author.id === currentUserId;
        const grouped = sameGroup(messages[i - 1], m);
        const next = messages[i + 1];
        const continues = next !== undefined && sameGroup(m, next);
        return (
          <motion.li
            key={m.id}
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.2 }}
            className={`flex items-end gap-2 ${mine ? "justify-end" : "justify-start"} ${grouped ? "" : "pt-3"}`}
          >
            {!mine && (
              <span
                aria-hidden
                className={`grid size-8 shrink-0 place-items-center rounded-full bg-peach text-xs font-bold text-hot ${
                  continues ? "invisible" : ""
                }`}
              >
                {m.author ? m.author.name.trim().charAt(0).toUpperCase() : <UserRound size={14} strokeWidth={1.8} />}
              </span>
            )}
            <div className={`flex min-w-0 max-w-[80%] flex-col ${mine ? "items-end" : "items-start"}`}>
              {!grouped && !mine && (
                <span className="mb-0.5 px-1 text-xs font-semibold text-muted">
                  {m.author ? (
                    <>
                      {m.author.name} <span className="font-normal text-muted/70">@{m.author.username}</span>
                    </>
                  ) : (
                    <span className="italic">Conta removida</span>
                  )}
                </span>
              )}
              <div
                className={`rounded-2xl px-3.5 py-2 break-words whitespace-pre-wrap ${
                  mine
                    ? "rounded-br-md bg-[#F96316] text-white shadow-xs"
                    : "rounded-bl-md border border-line bg-white text-[#1C1E21]"
                }`}
              >
                {m.content}
                <time
                  dateTime={m.createdAt}
                  className={`ml-2 inline-block align-bottom text-[11px] tabular-nums ${mine ? "text-white/80" : "text-muted"}`}
                >
                  {formatTime(m.createdAt, timeZone)}
                </time>
              </div>
            </div>
          </motion.li>
        );
      })}
    </ol>
  );
}
