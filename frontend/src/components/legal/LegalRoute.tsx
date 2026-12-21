import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { LEGAL_TITLE, LEGAL_VERSIONS, currentVersion, type LegalDoc } from "@/lib/legal";
import { LegalPage } from "./LegalPage";
import { LEGAL_BODY } from "./registry";

/** /terms, /terms/[version] 같은 경로가 함께 쓰는 도우미. 본문은 빌드할 때 정적으로 만든다 */
export function legalStaticParams(doc: LegalDoc) {
  return LEGAL_VERSIONS[doc].map((version) => ({ version }));
}

export function legalMetadata(doc: LegalDoc, version?: string): Metadata {
  // 없는 버전이면 404 화면이 나가므로 기본 제목만
  const old = version && version !== currentVersion(doc) && LEGAL_VERSIONS[doc].includes(version);
  return { title: old ? `${LEGAL_TITLE[doc]} (${version} 시행)` : LEGAL_TITLE[doc] };
}

export function LegalRoute({ doc, version }: { doc: LegalDoc; version: string }) {
  const Body = LEGAL_BODY[doc][version];
  if (!Body) notFound();
  return (
    <LegalPage doc={doc} version={version}>
      <Body />
    </LegalPage>
  );
}
