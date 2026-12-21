import { LegalRoute, legalMetadata } from "@/components/legal/LegalRoute";
import { currentVersion } from "@/lib/legal";

export const metadata = legalMetadata("privacyConsent");

export default function Page() {
  return <LegalRoute doc="privacyConsent" version={currentVersion("privacyConsent")} />;
}
