// Project each row of the elevation grid onto an isometric plane.
const rows = Array.from({ length: 41 }, (_, row) =>
  Array.from({ length: 41 }, (_, column) => {
    const x = column - 20
    const y = row - 20
    const height =
      146 * Math.exp(-((x + 6) ** 2 + (y + 4) ** 2) / 98) +
      94 * Math.exp(-((x - 10) ** 2 + (y + 6) ** 2) / 62) +
      48 * Math.exp(-((x - 3) ** 2 + (y - 10) ** 2) / 60)
    return { x: 260 + 6 * (x - y), y: Math.round(220 + 3 * (x + y) - height) }
  })
)

export function TerrainIllustration() {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 520 370"
      className="mx-auto h-full min-h-0 w-full max-w-lg text-primary [@media(max-height:500px)]:hidden"
    >
      <path
        d="M20 234 260 354 500 234 260 114Z"
        fill="currentColor"
        opacity=".09"
      />
      <g stroke="currentColor" strokeWidth=".9" fill="var(--background)">
        {rows.slice(1).map((row, i) => (
          <g key={i}>
            <polygon
              points={[...rows[i], ...row.slice().reverse()]
                .map(({ x, y }) => [x, y].join(","))
                .join(" ")}
            />
            {row.map(
              ({ x, y }, j) =>
                j % 4 === 0 && (
                  <line
                    key={j}
                    x1={rows[i][j].x}
                    y1={rows[i][j].y}
                    x2={x}
                    y2={y}
                    opacity=".45"
                  />
                )
            )}
          </g>
        ))}
      </g>
    </svg>
  )
}
