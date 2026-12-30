/** A surveyor punching in on site, or a manager with a checked list. */
export function RoleIllustration({
  role,
  className,
}: {
  role: "employee" | "manager"
  className?: string
}) {
  return (
    <svg
      viewBox="0 0 200 160"
      fill="none"
      strokeWidth="2.5"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden
      className={className}
    >
      <path d="M8 150h184" className="stroke-muted-foreground" />
      {role === "employee" ? (
        <g className="fill-card stroke-foreground">
          <path d="M58 104v46M82 104v46" />
          <path d="M44 108V86a16 16 0 0 1 16-16h20a16 16 0 0 1 16 16v22z" />
          <path d="m56 71 14 15 14-15" />
          <circle cx="70" cy="46" r="16" />
          <path d="M52 44a18 18 0 0 1 36 0z" className="fill-primary" />
          <path d="M46 44h48" />
          <path d="m96 90 16 8" />
          <rect x="110" y="78" width="18" height="32" rx="2" />
          <path d="M160 92v58M160 92l-18 58M160 92l18 58" />
          <path d="M148 66h24v26h-24z" />
          <path d="M142 74h36v10h-36z" className="fill-primary" />
          <path
            d="M119 66c-9-11-13-17-13-23a13 13 0 0 1 26 0c0 6-4 12-13 23z"
            className="fill-sidebar-primary stroke-sidebar-primary"
          />
          <circle cx="119" cy="43" r="4" className="fill-card stroke-none" />
        </g>
      ) : (
        <g className="fill-card stroke-foreground">
          <path d="M36 118V90a18 18 0 0 1 18-18h24a18 18 0 0 1 18 18v28z" />
          <path d="m54 72 12 14 12-14" />
          <path d="m66 86-5 8 5 20 5-20z" className="fill-primary" />
          <circle cx="66" cy="46" r="18" />
          <path
            d="M48 44c0-14 8-20 18-20s18 6 18 20c-8 0-14-3-18-8-4 5-10 8-18 8z"
            className="fill-primary"
          />
          <path d="M16 118h168v10H16zM28 128v22M172 128v22" />
          <path d="M118 30h58v76h-58z" />
          <path d="M136 24h22v12h-22z" className="fill-primary" />
          <path
            d="m127 52 4 4 7-8M127 70l4 4 7-8M127 88l4 4 7-8"
            className="stroke-sidebar-primary"
          />
          <path d="M146 53h20M146 71h20M146 89h20" />
        </g>
      )}
    </svg>
  )
}
