package com.dicajakrye.user;

import com.dicajakrye.common.ApiException;
import com.dicajakrye.common.ErrorCode;
import com.dicajakrye.notice.NoticeService;
import com.dicajakrye.photo.PhotoFiles;
import com.dicajakrye.storage.ImageStorage;
import com.dicajakrye.storage.ImageStorage.Visibility;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 회원 탈퇴 (PRD F10, ERD 3.5·5장, API.md DELETE /api/me)
 * 1. DB (한 트랜잭션): 회원 개인정보를 지우고 deleted_at을 채운다. 그 회원의 작례도 모두 deleted_at을 채운다.
 *    신고 기록은 남기고, 신고자는 "탈퇴한 사용자"로 보인다.
 * 2. 그 회원의 세션을 모두 지운다. 다른 기기에서 로그인해 둔 것도 바로 끊긴다. (SECURITY.md 1장)
 * 3. 파일(작례·프로필 이미지)은 응답 뒤에 따로 지운다.
 */
@Service
public class WithdrawService {

    private static final Logger log = LoggerFactory.getLogger(WithdrawService.class);
    /** 탈퇴한 회원의 닉네임 앞부분. 닉네임 규칙(공백·# 불가)에 맞지 않아 가입자가 쓸 수 없다 */
    public static final String WITHDRAWN_NICKNAME = "탈퇴한 사용자";

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final PhotoFiles photoFiles;
    private final ImageStorage storage;
    private final FindByIndexNameSessionRepository<? extends Session> sessions;
    private final NoticeService notices;

    public WithdrawService(JdbcClient jdbc, TransactionTemplate tx, PhotoFiles photoFiles, ImageStorage storage,
                           FindByIndexNameSessionRepository<? extends Session> sessions, NoticeService notices) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.photoFiles = photoFiles;
        this.storage = storage;
        this.sessions = sessions;
        this.notices = notices;
    }

    private record Removed(String profileImageKey, List<PhotoFiles.Keys> photos) {
    }

    /** 이미 탈퇴했거나 없는 회원이면 UNAUTHORIZED */
    public void withdraw(long userId) {
        Removed removed = tx.execute(status -> {
            String profileImageKey = jdbc.sql("""
                            SELECT profile_image_key FROM users
                             WHERE id = :id AND deleted_at IS NULL
                               FOR UPDATE
                            """)
                    .param("id", userId)
                    .query((rs, n) -> new String[] {rs.getString(1)})
                    .optional()
                    .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED))[0];
            List<PhotoFiles.Keys> photos = jdbc.sql("""
                            UPDATE photo SET deleted_at = now(), updated_at = now()
                             WHERE uploader_id = :id AND deleted_at IS NULL
                            RETURNING id AS photo_id, display_key, thumbnail_key, original_key
                            """)
                    .param("id", userId)
                    .query(PhotoFiles.Keys.class)
                    .list();
            jdbc.sql("""
                            UPDATE users
                               SET provider_user_id = NULL, profile_image_key = NULL,
                                   nickname = :prefix || '#' || id, deleted_at = now(), updated_at = now()
                             WHERE id = :id
                            """)
                    .param("prefix", WITHDRAWN_NICKNAME)
                    .param("id", userId)
                    .update();
            notices.deleteAll(userId);
            return new Removed(profileImageKey, photos);
        });

        sessions.findByPrincipalName(String.valueOf(userId)).keySet().forEach(sessions::deleteById);

        log.info("회원 {} 탈퇴: 작례 {}장 삭제", userId, removed.photos().size());
        if (removed.profileImageKey() != null) { // MVP에서는 프로필 사진을 받지 않지만, 생기면 같이 지운다
            try {
                storage.delete(Visibility.PUBLIC, removed.profileImageKey());
            } catch (RuntimeException e) {
                log.warn("회원 {} 프로필 이미지 삭제 실패: {}", userId, e.toString());
            }
        }
        if (!removed.photos().isEmpty()) {
            photoFiles.deleteAllAsync(removed.photos());
        }
    }
}
