interface RagaSparklineProps {
  degrees: number[];
  activeIndex?: number | null;
  className?: string;
}

/** Minimal melodic contour sparkline drawn from real RagaCatalog lehraDegrees. */
export function RagaSparkline({
  degrees,
  activeIndex = null,
  className = "h-7 w-28",
}: RagaSparklineProps) {
  const pts = degrees.length >= 2 ? degrees : [0, 4, 7, 12];
  const w = 120;
  const h = 28;
  const padX = 4;
  const padY = 4;
  const maxD = Math.max(11, ...pts);
  const minD = Math.min(0, ...pts);
  const span = maxD - minD || 1;

  const coords = pts.map((d, i) => {
    const x = padX + (i / (pts.length - 1)) * (w - padX * 2);
    const y = h - padY - ((d - minD) / span) * (h - padY * 2);
    return [x, y] as const;
  });

  const path = coords
    .map(([x, y], i) => `${i === 0 ? "M" : "L"}${x.toFixed(1)},${y.toFixed(1)}`)
    .join(" ");

  const peakIdx = pts.indexOf(Math.max(...pts));
  const dotIdx =
    activeIndex !== null && activeIndex >= 0 && activeIndex < coords.length
      ? activeIndex
      : peakIdx;
  const [dx, dy] = coords[dotIdx] ?? coords[0];

  return (
    <svg
      viewBox={`0 0 ${w} ${h}`}
      fill="none"
      aria-label="Melodic contour chart"
      className={className}
    >
      <path
        d={path}
        stroke="var(--color-ink-2)"
        strokeWidth="1.25"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx={dx} cy={dy} r="2.75" fill="var(--color-accent)" />
    </svg>
  );
}
