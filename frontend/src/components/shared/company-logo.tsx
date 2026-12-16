import logo from "@/assets/logo-dig-tran-vuong.png"
import { cn } from "@/lib/utils"

export function CompanyLogo({ className }: { className: string }) {
  return (
    <img
      src={logo}
      alt=""
      className={cn(
        "shrink-0 object-contain mix-blend-multiply dark:mix-blend-screen dark:filter-[invert(1)_grayscale(1)_brightness(1.7)]",
        className
      )}
    />
  )
}
