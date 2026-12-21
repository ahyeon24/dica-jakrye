import { LegalRoute, legalMetadata } from "@/components/legal/LegalRoute";
import { currentVersion } from "@/lib/legal";

export const metadata = legalMetadata("privacy");

export default function Page() {
  return <LegalRoute doc="privacy" version={currentVersion("privacy")} />;
}
