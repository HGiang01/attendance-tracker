import { useState, type ReactNode } from "react"
import { useTranslation } from "react-i18next"
import { useNavigate } from "react-router"
import { Button } from "@/components/ui/button"
import { useGrantConsent } from "../api/consents"
import { ConsentCard } from "./consent-card"
import { ConsentGate } from "./consent-gate"

function LocationPhotoPrompt({ userId }: { userId: string }) {
  const { t } = useTranslation("consent")
  const navigate = useNavigate()
  const grant = useGrantConsent(userId, "LOCATION_PHOTO")
  const [declined, setDeclined] = useState(false)

  if (declined)
    return (
      <ConsentCard
        title={t("location.declinedTitle")}
        subtitle={t("location.subtitle")}
        text={t("location.declinedText")}
      >
        <Button variant="outline" onClick={() => setDeclined(false)}>
          {t("location.review")}
        </Button>
        <Button
          onClick={() => navigate("/requests/new?type=ATTENDANCE_ADJUSTMENT")}
        >
          {t("location.sendRequest")}
        </Button>
      </ConsentCard>
    )
  return (
    <ConsentCard
      title={t("location.title")}
      subtitle={t("location.subtitle")}
      text={t("location.text")}
    >
      <Button
        variant="outline"
        disabled={grant.isPending}
        onClick={() => setDeclined(true)}
      >
        {t("decline")}
      </Button>
      <Button disabled={grant.isPending} onClick={() => grant.mutate()}>
        {t("agree")}
      </Button>
    </ConsentCard>
  )
}

export function LocationPhotoConsent({
  userId,
  children,
}: {
  userId: string
  children: ReactNode
}) {
  return (
    <ConsentGate
      userId={userId}
      purpose="LOCATION_PHOTO"
      prompt={<LocationPhotoPrompt userId={userId} />}
    >
      {children}
    </ConsentGate>
  )
}
