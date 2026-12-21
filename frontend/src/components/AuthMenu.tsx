"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { apiSend, ME_CHANGED } from "@/lib/client";
import type { Me } from "@/lib/types";

/** 헤더 오른쪽: 로그인 안 했으면 "로그인", 했으면 닉네임과 로그아웃 */
export function AuthMenu() {
  const pathname = usePathname();
  const router = useRouter();
  // undefined = 확인 중, null = 로그인 안 함
  const [me, setMe] = useState<Me | null | undefined>(undefined);
  // 주소가 그대로여도 닉네임을 바꾸면(설정 화면) 다시 읽는다
  const [version, setVersion] = useState(0);

  useEffect(() => {
    const onChange = () => setVersion((v) => v + 1);
    window.addEventListener(ME_CHANGED, onChange);
    return () => window.removeEventListener(ME_CHANGED, onChange);
  }, []);

  useEffect(() => {
    let cancelled = false;
    fetch("/api/me", { credentials: "same-origin" })
      .then((res) => (res.ok ? (res.json() as Promise<Me>) : null))
      .then((data) => {
        if (!cancelled) setMe(data);
      })
      .catch(() => {
        if (!cancelled) setMe(null);
      });
    return () => {
      cancelled = true;
    };
  }, [pathname, version]);

  async function logout() {
    try {
      await apiSend("POST", "/api/auth/logout");
    } finally {
      setMe(null);
      router.refresh();
    }
  }

  if (me === undefined) return <span className="h-5 w-16" aria-hidden />;

  if (!me) {
    // 로그인·가입 화면에서는 돌아갈 곳으로 자기 자신을 넘기지 않는다
    const back = pathname === "/login" || pathname === "/signup" ? "/" : pathname;
    return (
      <Link href={`/login?redirect=${encodeURIComponent(back)}`} className="text-sm text-muted hover:text-foreground">
        로그인
      </Link>
    );
  }

  return (
    <div className="flex items-center gap-3 text-sm">
      {me.role === "ADMIN" && (
        <Link href="/admin/reports" className="text-muted hover:text-foreground">
          관리
        </Link>
      )}
      <Link href={`/users/${encodeURIComponent(me.nickname)}`} className="font-medium hover:underline">
        {me.nickname}
      </Link>
      {me.unreadNoticeCount > 0 && (
        <Link
          href="/settings#notices"
          aria-label={`안 읽은 알림 ${me.unreadNoticeCount}개`}
          className="rounded-full bg-red-600 px-1.5 text-xs font-semibold leading-5 text-white"
        >
          {me.unreadNoticeCount > 9 ? "9+" : me.unreadNoticeCount}
        </Link>
      )}
      <button type="button" onClick={logout} className="text-muted hover:text-foreground">
        로그아웃
      </button>
    </div>
  );
}
