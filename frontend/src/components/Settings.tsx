"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { apiSend, ClientApiError, ME_CHANGED } from "@/lib/client";
import { NICKNAME_RULE, useNicknameAvailability } from "@/lib/nickname";
import { NoticeList } from "./NoticeList";
import type { Me } from "@/lib/types";

const PROVIDER_LABEL: Record<Me["provider"], string> = { GOOGLE: "구글", KAKAO: "카카오" };

/**
 * 설정 (와이어프레임 "설정", PRD F10): 알림, 닉네임 변경, 로그인 방식, 로그아웃, 약관 링크, 회원 탈퇴
 */
export function Settings() {
  const router = useRouter();
  // undefined = 확인 중
  const [me, setMe] = useState<Me | undefined>(undefined);

  useEffect(() => {
    fetch("/api/me", { credentials: "same-origin" })
      .then((res) => {
        if (res.status === 401) {
          router.replace(`/login?redirect=${encodeURIComponent("/settings")}`);
          return null;
        }
        return res.ok ? (res.json() as Promise<Me>) : null;
      })
      .then((data) => {
        if (data) setMe(data);
      })
      .catch(() => {});
  }, [router]);

  async function logout() {
    try {
      await apiSend("POST", "/api/auth/logout");
    } finally {
      router.replace("/");
      router.refresh();
    }
  }

  if (!me) return <p className="text-sm text-muted">불러오는 중…</p>;

  return (
    <div className="space-y-6">
      <NoticeList />

      <div className="border-t border-line pt-5">
        <NicknameSection me={me} onChanged={setMe} />
      </div>

      <section className="space-y-3 border-t border-line pt-5 text-sm">
        <div className="flex items-center justify-between">
          <span className="text-muted">로그인</span>
          <span>{PROVIDER_LABEL[me.provider]}</span>
        </div>
        <button type="button" onClick={logout} className="w-full rounded-lg border border-line py-2.5 font-medium">
          로그아웃
        </button>
      </section>

      <section className="flex gap-4 border-t border-line pt-5 text-sm">
        <Link href="/privacy" className="font-semibold hover:underline">
          개인정보처리방침
        </Link>
        <Link href="/terms" className="text-muted hover:underline">
          이용약관
        </Link>
      </section>

      <WithdrawSection photoCount={me.photoCount} />
    </div>
  );
}

function NicknameSection({ me, onChanged }: { me: Me; onChanged: (me: Me) => void }) {
  const router = useRouter();
  const [nickname, setNickname] = useState(me.nickname);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);

  const trimmed = nickname.trim();
  const ruleOk = NICKNAME_RULE.test(trimmed);
  const changed = trimmed !== me.nickname;
  const available = useNicknameAvailability(trimmed, me.nickname);
  const canSave = changed && ruleOk && available !== false && !saving;

  async function save(e: React.FormEvent) {
    e.preventDefault();
    if (!canSave) return;
    setSaving(true);
    setMessage(null);
    try {
      const updated = await apiSend<Me>("PATCH", "/api/me", { nickname: trimmed });
      onChanged(updated);
      setNickname(updated.nickname);
      window.dispatchEvent(new Event(ME_CHANGED));
      setMessage({ ok: true, text: "닉네임을 바꿨어요. 프로필 주소도 바뀌어요." });
      router.refresh();
    } catch (err) {
      setMessage({ ok: false, text: err instanceof ClientApiError ? err.message : "저장하지 못했어요." });
    } finally {
      setSaving(false);
    }
  }

  let hint = "프로필 주소에 쓰여요. 실명은 피하는 걸 권해요.";
  if (changed && trimmed && !ruleOk) hint = "2~20자의 한글·영문·숫자·밑줄(_)만 쓸 수 있어요.";
  else if (changed && available === true) hint = "쓸 수 있는 닉네임이에요.";
  else if (changed && available === false) hint = "이미 쓰고 있는 닉네임이에요.";

  return (
    <form onSubmit={save} className="space-y-2">
      <label htmlFor="nickname" className="text-sm font-medium">
        닉네임
      </label>
      <div className="flex gap-2">
        <input
          id="nickname"
          value={nickname}
          onChange={(e) => {
            setNickname(e.target.value);
            setMessage(null);
          }}
          maxLength={20}
          autoComplete="off"
          className="min-w-0 flex-1 rounded-lg border border-line bg-card px-3 py-2 outline-none focus:border-foreground"
        />
        <button
          type="submit"
          disabled={!canSave}
          className="shrink-0 rounded-lg bg-foreground px-4 text-sm font-medium text-background disabled:opacity-40"
        >
          {saving ? "저장 중…" : "저장"}
        </button>
      </div>
      <p className={`text-xs ${message ? (message.ok ? "text-foreground" : "text-red-600") : "text-muted"}`}>
        {message ? message.text : hint}
      </p>
    </form>
  );
}

/** 탈퇴: 확인 창에서 안내를 읽고 체크해야 버튼이 켜진다 (와이어프레임 "탈퇴 확인") */
function WithdrawSection({ photoCount }: { photoCount: number }) {
  const router = useRouter();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [confirmed, setConfirmed] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function open() {
    setConfirmed(false);
    setError(null);
    dialogRef.current?.showModal();
  }

  async function withdraw() {
    if (!confirmed || submitting) return;
    setSubmitting(true);
    setError(null);
    try {
      await apiSend("DELETE", "/api/me", { confirm: true });
      dialogRef.current?.close();
      router.replace("/");
      router.refresh();
    } catch (err) {
      setError(err instanceof ClientApiError ? err.message : "탈퇴하지 못했어요. 잠시 후 다시 시도해 주세요.");
      setSubmitting(false);
    }
  }

  return (
    <section className="border-t border-line pt-5">
      <button type="button" onClick={open} className="text-sm text-red-600 underline">
        회원 탈퇴
      </button>

      {/* 휴대폰에서는 아래에서 올라오는 시트, 넓은 화면에서는 가운데 창 (ARCHITECTURE.md 2.1) */}
      <dialog
        ref={dialogRef}
        aria-labelledby="withdraw-title"
        className="mx-auto mb-0 mt-auto w-full max-w-md rounded-t-2xl bg-card p-5 text-foreground backdrop:bg-black/40 sm:mb-auto sm:rounded-2xl"
      >
        <div className="space-y-4">
          <h2 id="withdraw-title" className="text-lg font-bold">
            정말 탈퇴할까요?
          </h2>
          <p className="text-sm">
            {photoCount > 0 ? (
              <>
                올린 작례 <strong>{photoCount.toLocaleString()}장</strong>이 모두 삭제되고 되돌릴 수 없어요.
              </>
            ) : (
              "회원 정보가 삭제되고 되돌릴 수 없어요."
            )}
          </p>
          <ul className="list-disc space-y-1 pl-5 text-xs text-muted">
            <li>닉네임과 로그인 정보가 지워지고, 같은 계정으로 다시 가입하면 새 회원이 돼요.</li>
            <li>내가 남긴 신고 기록은 &quot;탈퇴한 사용자&quot;로 남아요.</li>
          </ul>
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" checked={confirmed} onChange={(e) => setConfirmed(e.target.checked)} />
            위 내용을 확인했어요
          </label>
          {error && <p className="text-sm text-red-600">{error}</p>}
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => dialogRef.current?.close()}
              className="flex-1 rounded-lg border border-line py-2.5 text-sm font-medium"
            >
              취소
            </button>
            <button
              type="button"
              onClick={withdraw}
              disabled={!confirmed || submitting}
              className="flex-1 rounded-lg bg-red-600 py-2.5 text-sm font-medium text-white disabled:opacity-40"
            >
              {submitting ? "탈퇴하는 중…" : "탈퇴하기"}
            </button>
          </div>
        </div>
      </dialog>
    </section>
  );
}
