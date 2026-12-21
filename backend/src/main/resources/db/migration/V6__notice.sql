-- 회원 알림: 신고 처리 결과를 게시자와 신고자에게 알린다 (정보통신망법 제44조의2 제2항, 이용약관 제9조, 이슈 #18)
-- 문구는 저장하지 않고 type으로 화면에서 만든다. 90일이 지나면 지우고, 탈퇴하면 바로 지운다 (개인정보처리방침 2번)
CREATE TABLE notice (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     bigint       NOT NULL REFERENCES users (id),
    type        varchar(30)  NOT NULL CHECK (type IN (
                    'PHOTO_DELETED',          -- 게시자: 신고 처리나 운영자 판단으로 작례가 삭제됨
                    'PHOTO_RESTORED',         -- 게시자: 가려졌던 작례가 다시 공개됨
                    'PHOTO_CAMERA_CHANGED',   -- 게시자: 기종이 바뀜
                    'REPORT_DELETED',         -- 신고자: 신고한 작례를 삭제함
                    'REPORT_REJECTED',        -- 신고자: 문제가 없어 그대로 둠
                    'REPORT_CAMERA_CHANGED')),-- 신고자: 기종을 고침
    photo_id    bigint       REFERENCES photo (id),
    camera_id   bigint       REFERENCES camera (id),   -- 기종이 바뀐 경우 새 기종
    reason      varchar(20)  CHECK (reason IN ('INAPPROPRIATE', 'STOLEN', 'PORTRAIT_RIGHTS', 'WRONG_CAMERA', 'OTHER')),
    created_at  timestamptz  NOT NULL DEFAULT now(),
    read_at     timestamptz
);
CREATE INDEX idx_notice_user ON notice (user_id, created_at DESC);
CREATE INDEX idx_notice_unread ON notice (user_id) WHERE read_at IS NULL;
CREATE INDEX idx_notice_created ON notice (created_at);
