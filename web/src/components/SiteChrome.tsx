"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { Menu, X } from "lucide-react";
import { HEALTH_URL, RELEASES_URL, REPO_URL } from "@/lib/catalog";

const NAV_ITEMS = [
  { href: "/ragas", label: "Ragas" },
  { href: "/taals", label: "Taals" },
  { href: "/instruments", label: "Instruments" },
  { href: "/contribute", label: "Contribute" },
  { href: "/guide", label: "Guide" },
  { href: "/cloud", label: "Cloud" },
];

export function SiteHeader() {
  const pathname = usePathname();
  const [open, setOpen] = useState(false);

  return (
    <header className="sticky top-0 z-[300] border-b border-rule bg-paper/95 backdrop-blur-sm">
      <div className="mx-auto flex h-[72px] max-w-[1380px] items-center justify-between gap-6 px-6 md:px-10">
        <Link
          href="/"
          aria-label="Yushala home"
          className="font-display text-[26px] font-medium tracking-tight text-ink"
        >
          Yushala
        </Link>

        <nav
          aria-label="Primary"
          className="hidden items-center gap-8 md:flex"
        >
          {NAV_ITEMS.map((item) => {
            const active = pathname === item.href;
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`text-sm font-medium transition-colors ${
                  active ? "text-ink" : "text-muted hover:text-ink"
                }`}
              >
                {item.label}
              </Link>
            );
          })}
          <a
            href={RELEASES_URL}
            className="inline-flex min-h-[40px] items-center rounded-pill px-4 text-sm font-medium text-ink shadow-[inset_0_0_0_1px_var(--color-rule-strong)] transition-colors hover:bg-paper-2"
          >
            Download APK
          </a>
        </nav>

        <button
          type="button"
          aria-label={open ? "Close menu" : "Open menu"}
          aria-expanded={open}
          onClick={() => setOpen((v) => !v)}
          className="inline-flex h-11 w-11 items-center justify-center rounded-pill text-ink shadow-[inset_0_0_0_1px_var(--color-rule-strong)] md:hidden"
        >
          {open ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </div>

      {open && (
        <nav
          aria-label="Mobile"
          className="border-t border-rule bg-paper-2 px-6 py-4 md:hidden"
        >
          <div className="flex flex-col gap-3">
            {NAV_ITEMS.map((item) => (
              <Link
                key={item.href}
                href={item.href}
                onClick={() => setOpen(false)}
                className="py-1.5 text-base font-medium text-ink"
              >
                {item.label}
              </Link>
            ))}
            <a
              href={RELEASES_URL}
              onClick={() => setOpen(false)}
              className="btn-ember mt-2 w-full"
            >
              Download APK
            </a>
          </div>
        </nav>
      )}
    </header>
  );
}

export function SiteFooter() {
  return (
    <footer className="mt-24 border-t border-rule bg-paper">
      <div className="mx-auto max-w-[1380px] px-6 py-16 md:px-10">
        <div className="flex flex-col justify-between gap-12 border-b border-rule pb-12 md:flex-row md:items-end">
          <div className="max-w-md">
            <Link
              href="/"
              className="font-display text-5xl font-medium tracking-tight text-ink sm:text-6xl"
            >
              Yushala
            </Link>
            <p className="mt-4 text-sm text-muted">
              Open-source Hindustani classical accompaniment for Android. Built
              for daily riyaz, offline first.
            </p>
          </div>

          <div className="grid grid-cols-2 gap-x-12 gap-y-6 text-sm sm:grid-cols-3">
            <div>
              <h2 className="mb-3 font-sans text-sm font-medium text-muted">
                Studio
              </h2>
              <ul className="space-y-2.5 text-ink-2">
                <li>
                  <Link href="/ragas" className="hover:text-ink">
                    112 ragas
                  </Link>
                </li>
                <li>
                  <Link href="/taals" className="hover:text-ink">
                    61 taals
                  </Link>
                </li>
                <li>
                  <Link href="/instruments" className="hover:text-ink">
                    Instruments
                  </Link>
                </li>
              </ul>
            </div>
            <div>
              <h2 className="mb-3 font-sans text-sm font-medium text-muted">
                Resources
              </h2>
              <ul className="space-y-2.5 text-ink-2">
                <li>
                  <Link href="/guide" className="hover:text-ink">
                    User guide
                  </Link>
                </li>
                <li>
                  <Link href="/cloud" className="hover:text-ink">
                    Cloud status
                  </Link>
                </li>
                <li>
                  <Link href="/contribute" className="hover:text-ink">
                    Contribute samples
                  </Link>
                </li>
                <li>
                  <a href={RELEASES_URL} className="hover:text-ink">
                    Android APK
                  </a>
                </li>
              </ul>
            </div>
            <div>
              <h2 className="mb-3 font-sans text-sm font-medium text-muted">
                Source
              </h2>
              <ul className="space-y-2.5 text-ink-2">
                <li>
                  <a href={REPO_URL} className="hover:text-ink">
                    GitHub repository
                  </a>
                </li>
                <li>
                  <a href={HEALTH_URL} className="hover:text-ink">
                    API health
                  </a>
                </li>
                <li>
                  <a
                    href={`${REPO_URL}/blob/main/backend/supabase-schema.sql`}
                    className="hover:text-ink"
                  >
                    Postgres schema
                  </a>
                </li>
              </ul>
            </div>
          </div>
        </div>

        <p className="pt-8 text-xs text-muted">
          Maintained by soumyadeepsarkar-2004. Audio recordings stay locally on
          each device; cloud backup stores lightweight JSON metadata only.
        </p>
      </div>
    </footer>
  );
}
