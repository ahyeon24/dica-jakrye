"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { apiSend, ME_CHANGED } from "@/lib/client";
import type { Notices } from "@/lib/types";

/**
 * 내 알림 (설정 화면 맨 위, 이슈 #18). 신고 처리 결과를 게시자와 신고한 회원에게 알린다.
 * 목록을 보면 모두 읽음으로 바꾸고 헤더의 개수를 다시 읽게 한다. 90일이 지난 알림은 서버가 지운다.
 */
export function NoticeList() {
  // undefined = 불러오는 중, null = 불러오지 못함
  const [data, setData] = useState<Notices | null | undefined>(undefined);

  useEffect(() => {
    let cancelled = false;
    fetch("/api/me/notices", { credentials: "same-origin" })
      .then((res) => (res.ok ? (res.json() as Promise<Notices>) : null))
      .then((notices) => {
        if (cancelled) return;
        setData(notices);
        if (notices && notices.unreadCount > 0) {
          apiSend("POST", "/api/me/notices/read")
            .then(() => window.dispatchEvent(new Event(ME_CHANGED)))
            .catch(() => {});
        }
      })
      .catch(() => {
        if (!cancelled) setData(null);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <section id="notices" className="space-y-2">
      <h2 className="text-sm font-medium">알림</h2>
      {data === undefined && <p className="text-sm text-muted">불러오는 중…</p>}
      {data === null && <p className="text-sm text-muted">알림을 불러오지 못했어요.</p>}
      {data && data.items.length === 0 && <p className="text-sm text-muted">새 알림이 없어요.</p>}
      {data && data.items.length > 0 && (
        <ul className="divide-y divide-line rounded-lg border border-line bg-card text-sm">
          {data.items.map((n) => (
            <li key={n.id} className="flex gap-2 px-3 py-2.5">
              {/* 이번에 처음 보는 알림 표시 */}
              <span
                aria-hidden
                className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${n.read ? "bg-transparent" : "bg-red-600"}`}
              />
              <div className="min-w-0 flex-1">
                <p>{n.message}</p>
                <p className="mt-0.5 text-xs text-muted">
                  {new Date(n.createdAt).toLocaleDateString("ko-KR")}
                  {n.photoId !== null && (
                    <>
                      {" · "}
                      <Link href={`/photos/${n.photoId}`} className="underline">
                        작례 보기
                      </Link>
                    </>
                  )}
                </p>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
