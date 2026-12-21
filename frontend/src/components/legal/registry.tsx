import type { ComponentType } from "react";
import type { LegalDoc } from "@/lib/legal";
import { PrivacyConsentV1 } from "./PrivacyConsentV1";
import { PrivacyV1 } from "./PrivacyV1";
import { TermsV1 } from "./TermsV1";

/** 버전별 본문. 새 버전을 만들면 여기와 lib/legal.ts의 LEGAL_VERSIONS에 같이 추가한다 */
export const LEGAL_BODY: Record<LegalDoc, Record<string, ComponentType>> = {
  terms: { "2026-11-01": TermsV1 },
  privacy: { "2026-11-01": PrivacyV1 },
  privacyConsent: { "2026-11-01": PrivacyConsentV1 },
};
