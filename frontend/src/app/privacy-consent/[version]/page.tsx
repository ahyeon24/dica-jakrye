import type { Metadata } from "next";
import { Suspense } from "react";
import { LegalRoute, legalMetadata, legalStaticParams } from "@/components/legal/LegalRoute";

type Props = PageProps<"/privacy-consent/[version]">;

// 있는 버전은 빌드할 때 만든다. 없는 버전은 LegalRoute에서 404 (notFound는 Suspense 안에서 부른다)
export function generateStaticParams() {
  return legalStaticParams("privacyConsent");
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return legalMetadata("privacyConsent", (await params).version);
}

export default function Page({ params }: Props) {
  return (
    <Suspense fallback={<p className="text-sm text-muted">불러오는 중…</p>}>
      <Content params={params} />
    </Suspense>
  );
}

async function Content({ params }: Pick<Props, "params">) {
  const { version } = await params;
  return <LegalRoute doc="privacyConsent" version={version} />;
}
