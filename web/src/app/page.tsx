import Link from "next/link";
import { Download } from "lucide-react";
import { HeroAcousticStage } from "@/components/HeroAcousticStage";
import { StudioWorkbench } from "@/components/StudioWorkbench";
import { RagaLedgerSample } from "@/components/RagaLedgerSample";
import { RELEASES_URL, REPO_URL } from "@/lib/catalog";

const COMPARISON_ROWS: Array<[string, string, string, string]> = [
  ["Price", "Free and open-source", "Paid", "Paid plus upgrade"],
  ["Offline play", "No login required", "License check", "License check"],
  ["Ragas and shruti editor", "112 ragas", "Limited", "110+"],
  ["Rhythmic cycles (taals)", "61 taals", "Included", "60+"],
  ["Tanpura models", "10 dual stereo", "6 models", "10 models"],
  ["Tabla and manjeera", "3 tablas, 6 manjeeras", "2 tablas, 3 manjeeras", "3 tablas, 6 manjeeras"],
  ["Harmonium, lehra, swarmandal", "Yes, with vibraphone", "No vibraphone", "Yes"],
  ["Per-instrument FX chain", "EQ, reverb, comp, ADSR", "Limited", "Yes"],
  ["Just intonation and 432 Hz", "Both tuning modes", "Limited", "Yes"],
  ["Pitch tuner and autotune", "Included", "No", "Included"],
  ["Mic-mixed WAV recording", "44.1 kHz stereo, local", "Limited", "Included"],
  ["USB and Bluetooth MIDI", "Included", "No", "Included"],
  ["Optional cloud backup", "Render and Supabase", "Account", "Account"],
];

export default function HomePage() {
  return (
    <>
      {/* Band 1: Stage Hero (fits 1280x800 cleanly) */}
      <section className="mx-auto grid max-w-[1380px] items-center gap-12 px-6 py-12 md:px-10 lg:min-h-[calc(100svh-72px)] lg:grid-cols-[minmax(0,0.85fr)_minmax(0,1.15fr)] lg:gap-14 lg:py-16">
        <div className="max-w-xl">
          <h1 className="font-display text-[clamp(3.15rem,6.2vw,5.4rem)] font-medium leading-[1.01] tracking-[-0.025em] text-ink">
            Riyaz, tuned to the shruti.
          </h1>
          <p className="mt-6 max-w-md text-lg leading-relaxed text-ink-2">
            Real-time tanpura, tabla, harmonium, swarmandal, tuner, and WAV
            recording on Android.
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <a href={RELEASES_URL} className="btn-ember">
              <Download className="h-4 w-4" aria-hidden="true" />
              Download APK
            </a>
            <a href="#workbench" className="btn-ghost">
              Hear the studio
            </a>
          </div>
        </div>

        <HeroAcousticStage />
      </section>

      {/* Band 2: Monumental typographic statement */}
      <section className="border-y border-rule bg-paper-2">
        <div className="mx-auto max-w-[1380px] px-6 py-24 md:px-10 md:py-32">
          <h2 className="max-w-5xl font-display text-[clamp(2.75rem,6.5vw,5.75rem)] font-medium leading-[1.0] tracking-[-0.025em] text-ink">
            One hundred twelve ragas, tuned in real time.
          </h2>
          <div className="mt-10 flex flex-col justify-between gap-6 border-t border-rule pt-8 sm:flex-row sm:items-center">
            <p className="max-w-xl text-base text-muted">
              Every scale uses authentic Hindustani just intonation ratios, with
              microtonal shruti offsets editable per swara. Audio stays on your
              device; optional cloud sync stores JSON presets only.
            </p>
            <Link href="/ragas" className="btn-ghost w-fit shrink-0">
              Explore the library
            </Link>
          </div>
        </div>
      </section>

      {/* Band 3: Real Playable Web Audio Studio Workbench */}
      <StudioWorkbench />

      {/* Band 4: Real Raga Sparkline Ledger with Audition */}
      <RagaLedgerSample />

      {/* Band 5: Film & Verified Figures */}
      <section className="border-y border-rule bg-paper-2">
        <div className="mx-auto max-w-[1380px] px-6 py-24 md:px-10">
          <div className="grid gap-12 lg:grid-cols-[minmax(0,1.45fr)_minmax(0,1fr)] lg:items-center">
            <div
              className="overflow-hidden rounded-card bg-paper"
              style={{ boxShadow: "var(--shadow-card)" }}
            >
              <video
                src="/assets/yushala-promo.mp4"
                controls
                playsInline
                poster="/assets/promo-poster.jpg"
                className="aspect-video w-full object-cover"
              />
            </div>

            <div className="space-y-8">
              <h2 className="font-display text-4xl font-medium tracking-tight text-ink sm:text-5xl">
                Built for daily riyaz
              </h2>
              <p className="text-base text-muted">
                Every instrument renders natively in Kotlin at 44.1 kHz stereo
                with no subscriptions, ads, or license servers.
              </p>

              <dl className="grid grid-cols-2 gap-x-8 gap-y-6 border-t border-rule pt-6">
                <div>
                  <dd className="figure text-5xl text-ink">112</dd>
                  <dt className="mt-1 text-sm text-muted">Classical ragas</dt>
                </div>
                <div>
                  <dd className="figure text-5xl text-ink">61</dd>
                  <dt className="mt-1 text-sm text-muted">Traditional taals</dt>
                </div>
                <div>
                  <dd className="figure text-5xl text-ink">10</dd>
                  <dt className="mt-1 text-sm text-muted">Tanpura models</dt>
                </div>
                <div>
                  <dd className="figure text-5xl text-ink">44.1</dd>
                  <dt className="mt-1 text-sm text-muted">kHz stereo WAV</dt>
                </div>
              </dl>

              <div className="flex flex-wrap gap-3">
                <Link href="/instruments" className="btn-ghost">
                  All instruments
                </Link>
                <a
                  href="/assets/yushala-reel.mp4"
                  download
                  className="btn-ghost"
                >
                  Download reel (9:16)
                </a>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Band 6: Feature Matrix (hairlines only, sentence case) */}
      <section className="mx-auto max-w-[1380px] px-6 py-24 md:px-10">
        <div className="mb-10 max-w-2xl">
          <h2 className="font-display text-4xl font-medium tracking-tight text-ink sm:text-5xl">
            Yushala alongside iShala
          </h2>
          <p className="mt-3 text-base text-muted">
            Full capability comparison across Standard and Pro tiers.
          </p>
        </div>

        <div className="overflow-x-auto">
          <table className="kiln-table w-full min-w-[640px]">
            <thead>
              <tr>
                <th>Feature</th>
                <th>Yushala</th>
                <th>iShala Standard</th>
                <th>iShala Pro</th>
              </tr>
            </thead>
            <tbody>
              {COMPARISON_ROWS.map(([feat, yushala, std, pro]) => (
                <tr key={feat}>
                  <td className="text-sm font-medium text-ink">{feat}</td>
                  <td className="text-sm text-ink">{yushala}</td>
                  <td className="text-sm text-muted">{std}</td>
                  <td className="text-sm text-muted">{pro}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Band 7: Closing Download Band */}
      <section className="mx-auto max-w-[1380px] px-6 pb-8 md:px-10">
        <div className="well flex flex-col justify-between gap-8 p-8 sm:p-14 lg:flex-row lg:items-center">
          <div className="max-w-xl">
            <h2 className="font-display text-4xl font-medium tracking-tight text-ink sm:text-5xl">
              Install and start playing offline.
            </h2>
            <p className="mt-4 text-base text-muted">
              Download the Android APK from GitHub Releases, or inspect the
              Kotlin audio engine, Node.js API, and Supabase Postgres schema.
            </p>
          </div>
          <div className="flex flex-wrap gap-3">
            <a href={RELEASES_URL} className="btn-ember">
              <Download className="h-4 w-4" aria-hidden="true" />
              Download APK
            </a>
            <a href={REPO_URL} className="btn-ghost">
              Inspect source
            </a>
          </div>
        </div>
      </section>
    </>
  );
}
