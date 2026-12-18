import { Check, MapPinOff } from "lucide-react"
export function OfficeBuilding({ inside }: { inside: boolean }) {
  return (
    <svg
      viewBox="0 0 180 132"
      className="h-auto max-h-full w-44 max-w-full"
      aria-hidden="true"
    >
      <g stroke="currentColor" className="text-muted-foreground" fill="none">
        <path opacity=".45" d="M16 126H164 M30 126V68H66 M114 58H148V126" />
        <path d="M65 126V28H115V126 M70 28V19H110V28 M90 19V6" />
      </g>
      <g className="fill-sidebar-primary">
        <circle cx="90" cy="6" r="3" />
        <path d="M81 126V107H99V126H96V110H84V126Z" />
      </g>
      {[39, 50, 123, 134].map((x) =>
        [78, 91, 104].map((y) => (
          <rect
            key={x + "-" + y}
            x={x}
            y={y}
            width="6"
            height="7"
            className="fill-muted-foreground/30"
          />
        ))
      )}
      {Array.from({ length: 12 }, (_, i) => (
        <rect
          key={i}
          x={71 + (i % 3) * 14}
          y={37 + Math.floor(i / 3) * 17}
          width="10"
          height="10"
          className={
            [0, 2, 4, 6, 8, 11].includes(i)
              ? "fill-sidebar-primary"
              : "fill-muted-foreground/25 stroke-muted-foreground/50"
          }
        />
      ))}
      <circle
        cx="144"
        cy="28"
        r="13"
        className={
          inside
            ? "fill-green-700 stroke-green-500"
            : "fill-muted stroke-muted-foreground"
        }
      />
      {inside ? (
        <Check x={136} y={20} width={16} height={16} className="text-white" />
      ) : (
        <MapPinOff x={136} y={20} width={16} height={16} />
      )}
    </svg>
  )
}
