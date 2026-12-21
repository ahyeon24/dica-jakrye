import type { Metadata } from "next";
import { Settings } from "@/components/Settings";

export const metadata: Metadata = { title: "설정", robots: { index: false } };

export default function SettingsPage() {
  return (
    <div className="mx-auto max-w-md space-y-4">
      <h1 className="text-xl font-bold">설정</h1>
      <Settings />
    </div>
  );
}
