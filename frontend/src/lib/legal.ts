// 이용약관·개인정보처리방침의 버전과 운영자 정보 (PRD F9, 이슈 #2)
//
// 버전 = 시행일. 백엔드 app.terms(application.yml)와 같은 값이어야 한다. 가입 동의 기록(terms_agreement)에 남는 값이다.
// 지금 날짜는 임시값이다. 배포할 때 실제 공개일로 바꾼다 (이슈 #6 체크리스트).
// 약관을 고치면: 본문 컴포넌트를 새로 만들고 아래 versions 맨 앞에 추가한다. 예전 버전은 지우지 않는다. (ERD 3.10)

export const SERVICE_NAME = "디카작례"; // 서비스 이름이 정해지면 바꾼다 (이슈 #9)

export const OPERATOR = {
  name: "심아현",
  email: "dicajakrye@gmail.com",
} as const;

export type LegalDoc = "terms" | "privacy" | "privacyConsent";

/** 버전은 최신이 맨 앞 */
export const LEGAL_VERSIONS: Record<LegalDoc, readonly string[]> = {
  terms: ["2026-11-01"],
  privacy: ["2026-11-01"],
  privacyConsent: ["2026-11-01"],
};

export const LEGAL_TITLE: Record<LegalDoc, string> = {
  terms: "이용약관",
  privacy: "개인정보처리방침",
  privacyConsent: "개인정보 수집·이용 안내",
};

export const LEGAL_PATH: Record<LegalDoc, string> = {
  terms: "/terms",
  privacy: "/privacy",
  privacyConsent: "/privacy-consent",
};

export function currentVersion(doc: LegalDoc): string {
  return LEGAL_VERSIONS[doc][0];
}

/** "2026-11-01" → "2026년 11월 1일" */
export function formatLegalDate(version: string): string {
  const [y, m, d] = version.split("-").map(Number);
  return `${y}년 ${m}월 ${d}일`;
}
