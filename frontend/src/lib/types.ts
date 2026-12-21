// 백엔드 응답 타입. docs/API.md 와 맞춘다.

export type BrandItem = {
  slug: string;
  name: string;
  nameKo: string | null;
  cameraCount: number;
};

export type CameraItem = {
  slug: string;
  name: string;
  nameKo: string | null;
  releaseYear: number | null;
  photoCount: number;
  coverThumbnailUrl: string | null;
};

export type BrandDetail = {
  slug: string;
  name: string;
  nameKo: string | null;
  cameras: CameraItem[];
};

export type SearchItem = {
  slug: string;
  name: string;
  nameKo: string | null;
  brandName: string;
  matchedAlias: string | null;
  photoCount: number;
  coverThumbnailUrl: string | null;
};

export type CameraDetail = {
  slug: string;
  name: string;
  nameKo: string | null;
  brand: { slug: string; name: string; nameKo: string | null };
  releaseYear: number | null;
  sensorType: string | null;
  aliases: string[];
  photoCount: number;
  flashPhotoCount: number;
  originalSizePhotoCount: number;
  nativeResolution: string | null;
};

export type PhotoSummary = {
  id: number;
  source: "UPLOAD" | "COMMONS";
  thumbnailUrl: string;
  width: number | null;
  height: number | null;
  flashFired: boolean | null;
  isOriginalSize: boolean | null;
  camera: { slug: string; name: string; nameKo: string | null } | null; // 미분류면 null (프로필)
  credit: string | null;
};

export type Page<T> = {
  items: T[];
  nextCursor: string | null;
};

export type PhotoDetail = {
  id: number;
  source: "UPLOAD" | "COMMONS";
  displayUrl: string;
  thumbnailUrl: string;
  width: number | null;
  height: number | null;
  isOriginalSize: boolean | null;
  camera: { slug: string; name: string; nameKo: string | null; brandName: string } | null;
  exif: {
    takenAt: string | null;
    flashFired: boolean | null;
    fNumber: number | null;
    exposureTime: string | null;
    iso: number | null;
    focalLength: number | null;
  };
  uploader: { nickname: string; profileImageUrl: string | null } | null;
  commons: {
    author: string;
    licenseName: string;
    licenseUrl: string | null;
    pageUrl: string;
    modified: boolean;
  } | null;
  createdAt: string;
  isMine: boolean;
  hiddenByReport: boolean; // 신고로 가려짐. 올린 사람·관리자에게만 이 상태로 보인다
};

export type Adjacent = {
  prev: PhotoDetail | null; // 격자에서 바로 앞 (더 최신)
  next: PhotoDetail | null; // 바로 뒤 (더 오래됨)
};

export type Me = {
  id: number;
  nickname: string;
  profileImageUrl: string | null;
  role: "USER" | "ADMIN";
  provider: "GOOGLE" | "KAKAO";
  photoCount: number;
  /** 안 읽은 알림 수 (헤더 표시) */
  unreadNoticeCount: number;
};

/** 신고 처리 결과 등 내 알림 (API.md 2장 GET /api/me/notices) */
export type Notice = {
  id: number;
  type: string;
  message: string;
  /** 지금도 볼 수 있는 작례일 때만 */
  photoId: number | null;
  createdAt: string;
  read: boolean;
};

export type Notices = { items: Notice[]; unreadCount: number };

export type SignupInfo = {
  provider: "GOOGLE" | "KAKAO";
  terms: { type: "TERMS_OF_SERVICE" | "PRIVACY_COLLECTION"; version: string; url: string }[];
  redirect: string;
};

export type Profile = {
  nickname: string;
  profileImageUrl: string | null;
  photoCount: number;
  joinedAt: string;
  isMe: boolean; // 서버 렌더링에서는 쿠키 없이 받아 항상 false. 화면에서는 /api/me로 다시 확인
};
