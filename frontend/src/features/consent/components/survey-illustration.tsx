// A total station sighting a prism pole across contour lines.
export function SurveyIllustration({ className }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 400 200"
      fill="none"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden
      className={className}
    >
      <g className="stroke-border">
        <path d="M4 150C60 96 96 112 146 74s96-62 146-30 62 26 104 8" />
        <path d="M4 172c62-50 104-36 154-70s86-54 130-26 66 28 108 14" />
        <path d="M4 192c66-42 112-34 164-62s78-42 116-20 70 28 112 18" />
        <path d="M194 40c22-20 62-20 78-2" />
      </g>
      <path d="M20 188h360" className="stroke-muted-foreground" />
      <path
        d="M142 73h176"
        strokeDasharray="5 6"
        className="stroke-sidebar-primary"
      />
      <g className="fill-card stroke-foreground">
        <path d="M110 104 78 188M110 104v84M110 104l32 84" />
        <path d="M94 98h32v7H94z" />
        <path d="M100 91h20v7h-20z" />
        <path d="M98 48v-8h24v8" />
        <path d="M92 48h36v43H92z" />
        <path d="M82 65h56v16H82z" className="fill-primary" />
        <path d="M138 62h5v22h-5z" />
        <path d="M326 86v102" />
        <circle cx="326" cy="73" r="13" />
      </g>
      <path
        d="m326 65 7 12h-14z"
        className="fill-sidebar-primary stroke-sidebar-primary"
      />
    </svg>
  )
}
