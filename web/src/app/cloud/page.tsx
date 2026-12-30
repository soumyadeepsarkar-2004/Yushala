"use client";

import { useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";
import { HEALTH_URL, REPO_URL } from "@/lib/catalog";

interface HealthData {
  status?: string;
  service?: string;
  storage?: string;
  cache?: string;
  supabaseCircuit?: string;
  latencyMs?: { p50: number; p95: number; p99: number; samples: number };
  users?: number;
  communityItems?: number;
}

export default function CloudPage() {
  const [data, setData] = useState<HealthData | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [checkedAt, setCheckedAt] = useState<string>("");

  const fetchHealth = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch(HEALTH_URL, { cache: "no-store" });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const json = (await res.json()) as HealthData;
      setData(json);
      setCheckedAt(new Date().toLocaleTimeString());
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to reach cloud backend right now."
      );
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchHealth();
  }, []);

  return (
    <div className="mx-auto max-w-[1380px] px-6 py-12 md:px-10 md:py-16">
      <header className="flex flex-col justify-between gap-6 border-b border-rule pb-8 sm:flex-row sm:items-end">
        <div>
          <h1 className="font-display text-5xl font-medium tracking-tight text-ink sm:text-6xl">
            Cloud status
          </h1>
          <p className="mt-3 max-w-2xl text-base text-muted">
            Live Render health backed by Supabase Postgres storage.
          </p>
        </div>
        <button
          type="button"
          onClick={fetchHealth}
          disabled={loading}
          className="btn-ghost w-fit"
        >
          <RefreshCw
            className={`h-4 w-4 ${loading ? "animate-spin" : ""}`}
            aria-hidden="true"
          />
          {loading ? "Checking" : "Refresh status"}
        </button>
      </header>

      <section className="well mt-8 p-6 sm:p-10">
        {error ? (
          <div>
            <h2 className="font-display text-3xl text-ink">
              Backend unreachable
            </h2>
            <p className="mt-2 text-sm text-muted">
              {error}. Render free instances may take up to a minute to wake
              after idle periods.
            </p>
          </div>
        ) : (
          <dl className="grid gap-8 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              {loading ? (
                <div className="h-12 w-28 animate-pulse rounded-md bg-paper-3" aria-hidden="true" />
              ) : (
                <dd className="figure text-5xl text-ink">
                  {data?.status === "ok" ? "Online" : "Checking"}
                </dd>
              )}
              <dt className="mt-1 text-sm text-muted">API status</dt>
            </div>
            <div>
              {loading ? (
                <div className="h-12 w-32 animate-pulse rounded-md bg-paper-3" aria-hidden="true" />
              ) : (
                <dd className="figure text-5xl text-ink">
                  {data?.storage ?? "unknown"}
                </dd>
              )}
              <dt className="mt-1 text-sm text-muted">Storage engine</dt>
            </div>
            <div>
              {loading ? (
                <div className="h-12 w-16 animate-pulse rounded-md bg-paper-3" aria-hidden="true" />
              ) : (
                <dd className="figure text-5xl text-ink">
                  {data?.communityItems ?? 0}
                </dd>
              )}
              <dt className="mt-1 text-sm text-muted">Community presets</dt>
            </div>
            <div>
              {loading ? (
                <div className="h-12 w-16 animate-pulse rounded-md bg-paper-3" aria-hidden="true" />
              ) : (
                <dd className="figure text-5xl text-ink">
                  {data?.latencyMs ? `${data.latencyMs.p95}ms` : `${data?.users ?? 0}`}
                </dd>
              )}
              <dt className="mt-1 text-sm text-muted">
                {data?.latencyMs ? "p95 API latency" : "Registered accounts"}
              </dt>
            </div>
          </dl>
        )}

        <div className="mt-8 border-t border-rule pt-6 text-sm text-muted">
          <p className="mono break-all text-xs text-ink-2">
            GET {HEALTH_URL}
          </p>
          {checkedAt && (
            <p className="mt-1 text-xs text-muted">Last checked {checkedAt}</p>
          )}
        </div>
      </section>

      <section className="mt-12 grid gap-8 border-t border-rule pt-10 md:grid-cols-3">
        <div>
          <h2 className="font-display text-2xl font-medium text-ink">
            Local audio isolation
          </h2>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            Practice WAV recordings remain exclusively on each user&apos;s
            phone. The cloud API stores sessions, custom ragas, and custom loops
            as compact JSON.
          </p>
        </div>
        <div>
          <h2 className="font-display text-2xl font-medium text-ink">
            Row-level security
          </h2>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            All six Postgres tables in Supabase have Row Level Security enabled.
            Clients communicate exclusively through authenticated API endpoints.
          </p>
        </div>
        <div>
          <h2 className="font-display text-2xl font-medium text-ink">
            Inspect the backend
          </h2>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            The server is zero-dependency Node.js with scrypt password hashing
            and HMAC-signed bearer tokens.{" "}
            <a
              href={`${REPO_URL}/tree/main/backend`}
              className="text-ink underline underline-offset-4 hover:text-ink-2"
            >
              Browse backend source
            </a>
            .
          </p>
        </div>
      </section>
    </div>
  );
}
