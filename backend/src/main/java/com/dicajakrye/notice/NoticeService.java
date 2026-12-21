package com.dicajakrye.notice;

import com.dicajakrye.report.ReportReason;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 알림 (이슈 #18, 이용약관 제9조 "알림", 정보통신망법 제44조의2 제2항)
 * 신고를 처리하면 게시자와 신고한 회원에게 결과를 남긴다. 화면은 헤더의 개수 표시와 설정의 알림 목록.
 * 90일이 지나면 지우고, 탈퇴하면 바로 지운다 (개인정보처리방침 2번).
 */
@Service
public class NoticeService {

    private static final Logger log = LoggerFactory.getLogger(NoticeService.class);
    static final int KEEP_DAYS = 90;
    static final int LIST_LIMIT = 50;

    /** 관리자의 신고 처리 결과 */
    public enum Outcome { DELETED, REJECTED, CAMERA_CHANGED }

    private final JdbcClient jdbc;

    public NoticeService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record PhotoRow(Long uploaderId, Long cameraId, String reason) {
    }

    /**
     * 신고 처리 결과를 알린다. 처리 중인(PENDING) 신고를 닫기 전에, 같은 트랜잭션에서 부른다.
     * @param wasHidden 처리 전에 신고로 가려져 있었는지. 기각인데 가려진 적이 없으면 게시자에게는 알릴 게 없다
     */
    public void reportClosed(long photoId, Outcome outcome, boolean wasHidden) {
        // 가장 먼저 들어온 신고의 사유를 대표 사유로 쓴다
        PhotoRow p = jdbc.sql("""
                        SELECT p.uploader_id, p.camera_id,
                               (SELECT r.reason FROM report r WHERE r.photo_id = p.id AND r.status = 'PENDING'
                                 ORDER BY r.created_at, r.id LIMIT 1) AS reason
                          FROM photo p WHERE p.id = :id
                        """)
                .param("id", photoId)
                .query(PhotoRow.class)
                .single();

        String ownerType = switch (outcome) {
            case DELETED -> "PHOTO_DELETED";
            case CAMERA_CHANGED -> "PHOTO_CAMERA_CHANGED";
            case REJECTED -> wasHidden ? "PHOTO_RESTORED" : null;
        };
        if (ownerType != null && p.uploaderId() != null) {
            insert(p.uploaderId(), ownerType, photoId, cameraIdFor(outcome, p), p.reason());
        }

        String reporterType = switch (outcome) {
            case DELETED -> "REPORT_DELETED";
            case CAMERA_CHANGED -> "REPORT_CAMERA_CHANGED";
            case REJECTED -> "REPORT_REJECTED";
        };
        // 탈퇴한 신고자에게는 남기지 않는다
        jdbc.sql("""
                        INSERT INTO notice (user_id, type, photo_id, camera_id, reason)
                        SELECT DISTINCT r.reporter_id, :type, :photo, CAST(:camera AS bigint), NULL
                          FROM report r JOIN users u ON u.id = r.reporter_id
                         WHERE r.photo_id = :photo AND r.status = 'PENDING' AND u.deleted_at IS NULL
                        """)
                .param("type", reporterType)
                .param("photo", photoId)
                .param("camera", cameraIdFor(outcome, p))
                .update();
    }

    /** 신고 없이 운영자가 지운 경우 (Commons 저작권자 요청 등). 처리 중인 신고가 있으면 신고자에게도 알린다 */
    public void deletedByOperator(long photoId) {
        reportClosed(photoId, Outcome.DELETED, false);
    }

    private static Long cameraIdFor(Outcome outcome, PhotoRow p) {
        return outcome == Outcome.CAMERA_CHANGED ? p.cameraId() : null;
    }

    private void insert(long userId, String type, long photoId, Long cameraId, String reason) {
        jdbc.sql("""
                        INSERT INTO notice (user_id, type, photo_id, camera_id, reason)
                        VALUES (:u, :type, :photo, CAST(:camera AS bigint), :reason)
                        """)
                .param("u", userId)
                .param("type", type)
                .param("photo", photoId)
                .param("camera", cameraId)
                .param("reason", reason)
                .update();
    }

    // ---------- 조회 ----------

    /** photoId는 지금도 볼 수 있는 작례일 때만 채운다 (삭제된 작례로 가는 링크를 만들지 않게) */
    public record Notice(long id, String type, String message, Long photoId, OffsetDateTime createdAt, boolean read) {
    }

    public record Notices(List<Notice> items, int unreadCount) {
    }

    private record Row(long id, String type, Long photoId, boolean photoVisible, String cameraName,
                       String reason, OffsetDateTime createdAt, OffsetDateTime readAt) {
    }

    @Transactional(readOnly = true)
    public Notices list(long userId) {
        List<Notice> items = jdbc.sql("""
                        SELECT n.id, n.type, n.photo_id,
                               (p.id IS NOT NULL AND p.deleted_at IS NULL) AS photo_visible,
                               coalesce(c.name_ko, c.name) AS camera_name,
                               n.reason, n.created_at, n.read_at
                          FROM notice n
                          LEFT JOIN photo p ON p.id = n.photo_id
                          LEFT JOIN camera c ON c.id = n.camera_id
                         WHERE n.user_id = :u
                         ORDER BY n.created_at DESC, n.id DESC
                         LIMIT :limit
                        """)
                .param("u", userId)
                .param("limit", LIST_LIMIT)
                .query(Row.class)
                .list()
                .stream()
                .map(r -> new Notice(r.id(), r.type(), message(r), r.photoVisible() ? r.photoId() : null,
                        r.createdAt(), r.readAt() != null))
                .toList();
        return new Notices(items, unreadCount(userId));
    }

    /** 화면에 보일 문구. 신고자가 누구인지는 게시자에게 알리지 않는다 (이용약관 제9조) */
    static String message(Row r) {
        String reason = r.reason() == null ? null : ReportReason.valueOf(r.reason()).label();
        return switch (r.type()) {
            case "PHOTO_DELETED" -> reason == null
                    ? "운영자가 확인한 뒤 내 작례를 삭제했어요."
                    : "\"" + reason + "\" 신고를 확인한 뒤 내 작례를 삭제했어요.";
            case "PHOTO_RESTORED" -> "신고로 가려졌던 내 작례를 확인해 보니 문제가 없어 다시 공개했어요.";
            case "PHOTO_CAMERA_CHANGED" -> "신고를 확인한 뒤 내 작례의 기종을 "
                    + (r.cameraName() == null ? "다른 기종" : r.cameraName()) + "(으)로 고쳤어요.";
            case "REPORT_DELETED" -> "신고한 작례를 확인한 뒤 삭제했어요. 알려 주셔서 고마워요.";
            case "REPORT_REJECTED" -> "신고한 작례를 확인해 보니 문제가 없어 그대로 두었어요.";
            case "REPORT_CAMERA_CHANGED" -> "신고한 작례의 기종을 "
                    + (r.cameraName() == null ? "다른 기종" : r.cameraName()) + "(으)로 고쳤어요.";
            default -> "알림이 있어요.";
        };
    }

    public int unreadCount(long userId) {
        return jdbc.sql("SELECT count(*) FROM notice WHERE user_id = :u AND read_at IS NULL")
                .param("u", userId)
                .query(Integer.class)
                .single();
    }

    @Transactional
    public void markAllRead(long userId) {
        jdbc.sql("UPDATE notice SET read_at = now() WHERE user_id = :u AND read_at IS NULL")
                .param("u", userId)
                .update();
    }

    /** 탈퇴할 때 (WithdrawService) */
    public void deleteAll(long userId) {
        jdbc.sql("DELETE FROM notice WHERE user_id = :u").param("u", userId).update();
    }

    /** 매일 새벽, 90일 지난 알림을 지운다. 여러 서버에서 같이 돌아도 결과가 같다 */
    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    public void purgeOld() {
        int n = jdbc.sql("DELETE FROM notice WHERE created_at < now() - make_interval(days => :d)")
                .param("d", KEEP_DAYS)
                .update();
        if (n > 0) {
            log.info("오래된 알림 {}건 삭제", n);
        }
    }
}
