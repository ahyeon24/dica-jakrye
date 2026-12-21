import { LegalRoute, legalMetadata } from "@/components/legal/LegalRoute";
import { currentVersion } from "@/lib/legal";

export const metadata = legalMetadata("terms");

export default function Page() {
  return <LegalRoute doc="terms" version={currentVersion("terms")} />;
}
