import Link from "next/link";
import type { ReactNode } from "react";
import { LEGAL_PATH, LEGAL_TITLE, LEGAL_VERSIONS, currentVersion, formatLegalDate, type LegalDoc } from "@/lib/legal";

/** 약관·처리방침 공통 틀: 제목, 시행일, 본문, 다른 버전 링크 */
export function LegalPage({ doc, version, children }: { doc: LegalDoc; version: string; children: ReactNode }) {
  const isCurrent = version === currentVersion(doc);
  const others = LEGAL_VERSIONS[doc].filter((v) => v !== version);
  return (
    <article className="mx-auto max-w-2xl">
      <h1 className="text-xl font-bold">{LEGAL_TITLE[doc]}</h1>
      <p className="mt-1 text-sm text-muted">
        시행일 {formatLegalDate(version)}
        {!isCurrent && (
          <>
            {" · "}
            <span className="text-foreground">지난 버전이에요.</span>{" "}
            <Link href={LEGAL_PATH[doc]} className="underline">
              지금 버전 보기
            </Link>
          </>
        )}
      </p>

      <div className="legal mt-6 text-sm leading-relaxed">{children}</div>

      {others.length > 0 && (
        <section className="mt-10 border-t border-line pt-4 text-sm">
          <h2 className="font-medium">다른 버전</h2>
          <ul className="mt-2 space-y-1">
            {others.map((v) => (
              <li key={v}>
                <Link href={`${LEGAL_PATH[doc]}/${v}`} className="text-muted underline">
                  {formatLegalDate(v)} 시행
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}
    </article>
  );
}
