"use client";

import { useEffect, useState } from "react";

/** 백엔드 Nickname.isValid와 같은 규칙 (API.md 2장) */
export const NICKNAME_RULE = /^[가-힣A-Za-z0-9_]{2,20}$/;

/**
 * 입력이 멈추면 닉네임을 쓸 수 있는지 확인한다.
 * 돌려주는 값: undefined = 아직 모름(규칙 위반·확인 중), true/false = 쓸 수 있는지
 * skip과 같은 닉네임(지금 내 닉네임)은 확인하지 않는다.
 */
export function useNicknameAvailability(trimmed: string, skip?: string): boolean | undefined {
  const [result, setResult] = useState<{ nickname: string; available: boolean } | null>(null);
  const check = NICKNAME_RULE.test(trimmed) && trimmed !== skip;

  useEffect(() => {
    if (!check) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      fetch(`/api/users/nickname-availability?nickname=${encodeURIComponent(trimmed)}`, { signal: controller.signal })
        .then((res) => (res.ok ? (res.json() as Promise<{ available: boolean }>) : null))
        .then((data) => {
          if (data) setResult({ nickname: trimmed, available: data.available });
        })
        .catch(() => {});
    }, 300);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [trimmed, check]);

  return check && result?.nickname === trimmed ? result.available : undefined;
}
