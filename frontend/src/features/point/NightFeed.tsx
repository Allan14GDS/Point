import { EyeOff, Users } from "lucide-react";
import type { CheckinFeed } from "@/features/checkin/api";
import { vibeIcon } from "@/features/checkin/vibeIcons";
import { vibeLabel } from "@/features/checkin/vibes";
import { formatTime } from "@/lib/format";

const people = (n: number) => (n === 1 ? "1 pessoa" : `${n} pessoas`);

/** "Como está agora": resumo das vibes da noite e os check-ins públicos (anônimos só entram nos números). */
export function NightFeed({
  feed,
  timeZone,
  loadingMore,
  onLoadMore,
}: {
  feed: CheckinFeed;
  timeZone: string;
  loadingMore: boolean;
  onLoadMore: () => void;
}) {
  return (
    <section aria-labelledby="feed-title" className="rounded-2xl border border-line bg-card p-5 shadow-soft">
      <h2 id="feed-title" className="text-lg font-bold tracking-tight text-ink">
        Como está agora
      </h2>
      <p className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted tabular-nums" aria-live="polite">
        <span className="inline-flex items-center gap-1.5">
          <Users size={16} strokeWidth={1.8} aria-hidden />
          {feed.totalCount === 0 ? "Ninguém fez check-in nesta noite ainda." : `${people(feed.totalCount)} no point nesta noite`}
        </span>
        {feed.anonymousCount > 0 && (
          <span className="inline-flex items-center gap-1.5">
            <EyeOff size={14} strokeWidth={1.8} aria-hidden />
            {feed.anonymousCount} anônim{feed.anonymousCount === 1 ? "a" : "as"}
          </span>
        )}
      </p>

      {feed.topVibes.length > 0 && (
        <ul className="mt-4 flex flex-wrap gap-2" aria-label="Clima mais marcado da noite">
          {feed.topVibes.map((v) => {
            const Icon = vibeIcon(v.tag);
            return (
              <li key={v.tag} className="inline-flex items-center gap-1.5 rounded-full bg-hot-bg px-3 py-1 text-sm font-medium text-hot">
                <Icon size={14} strokeWidth={1.8} aria-hidden />
                {vibeLabel(v.tag)} <span className="font-bold tabular-nums">{v.count}</span>
              </li>
            );
          })}
        </ul>
      )}

      {feed.items.length > 0 ? (
        <ol className="relative mt-5 space-y-5">
          <span aria-hidden className="absolute top-2 bottom-2 left-[17px] w-px bg-hair" />
          {feed.items.map((c) => (
            <li key={c.id} className="relative flex gap-3">
              <span aria-hidden className="relative z-10 grid size-9 shrink-0 place-items-center rounded-full bg-peach text-sm font-bold text-hot ring-4 ring-card">
                {c.name.trim().charAt(0).toUpperCase()}
              </span>
              <div className="min-w-0 flex-1">
                <p className="text-sm">
                  <span className="font-semibold text-ink">{c.name}</span> <span className="text-muted">@{c.username}</span>
                  <span className="text-muted tabular-nums"> · {formatTime(c.createdAt, timeZone)}</span>
                </p>
                {c.vibeTags.length > 0 && (
                  <ul className="mt-1.5 flex flex-wrap gap-1.5">
                    {c.vibeTags.map((t) => {
                      const Icon = vibeIcon(t);
                      return (
                        <li key={t} className="inline-flex items-center gap-1 rounded-full bg-peach px-2 py-0.5 text-xs font-medium text-muted">
                          <Icon size={12} strokeWidth={1.8} aria-hidden />
                          {vibeLabel(t)}
                        </li>
                      );
                    })}
                  </ul>
                )}
                {c.caption && <p className="mt-1.5 text-sm break-words text-ink">{c.caption}</p>}
              </div>
            </li>
          ))}
        </ol>
      ) : (
        feed.totalCount === 0 && <p className="mt-4 text-sm text-muted">Seja a primeira pessoa a contar como está o clima.</p>
      )}

      {feed.hasNext && (
        <button
          type="button"
          onClick={onLoadMore}
          disabled={loadingMore}
          className="mt-5 min-h-11 w-full rounded-full bg-peach text-sm font-semibold text-hot hover:bg-peach-strong disabled:opacity-60"
        >
          {loadingMore ? "Carregando…" : "Ver mais"}
        </button>
      )}
    </section>
  );
}
