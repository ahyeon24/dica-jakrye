package com.dicajakrye.notice;

import static com.dicajakrye.TestCsrf.csrf;
import static org.assertj.core.api.Assertions.assertThat;

import com.dicajakrye.TestSessions;
import com.dicajakrye.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.session.SessionRepository;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

/** 신고 처리 결과 알림 (이슈 #18, 이용약관 제9조, 정보통신망법 제44조의2 제2항) */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NoticeApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    NoticeService noticeService;

    @SuppressWarnings("rawtypes")
    @Autowired
    SessionRepository sessions;

    @Test
    void 로그인해야_볼_수_있다() {
        assertThat(mvc.get().uri("/api/me/notices").exchange()).hasStatus(401);
        assertThat(mvc.post().uri("/api/me/notices/read").with(csrf()).exchange()).hasStatus(401);
    }

    @Test
    void 기각하면_게시자에게는_다시_공개를_신고자에게는_그대로_둔다고_알린다() {
        long owner = insertUser("디카러버", "USER");
        long r1 = insertUser("신고자1", "USER");
        long r2 = insertUser("신고자2", "USER");
        long admin = insertUser("관리하는사람", "ADMIN");
        long photo = insertUpload(owner, "canon-ixus-30");
        report(r1, photo, "PORTRAIT_RIGHTS");   // 바로 가려짐
        jdbc.sql("INSERT INTO report (photo_id, reporter_id, reason) VALUES (:p, :r, 'OTHER')")
                .param("p", photo).param("r", r2).update();

        assertThat(adminPost(admin, "/api/admin/reports/photos/" + photo + "/reject", null)).hasStatus(204);

        assertThat(types(owner)).containsExactly("PHOTO_RESTORED");
        assertThat(types(r1)).containsExactly("REPORT_REJECTED");
        assertThat(types(r2)).containsExactly("REPORT_REJECTED");

        // 안 읽은 개수는 내 정보에도 나온다
        Cookie ownerSession = session(owner);
        assertThat(mvc.get().uri("/api/me").cookie(ownerSession).exchange())
                .bodyJson().extractingPath("$.unreadNoticeCount").isEqualTo(1);
        MvcTestResult list = mvc.get().uri("/api/me/notices").cookie(ownerSession).exchange();
        assertThat(list).hasStatusOk();
        assertThat(list).bodyJson().extractingPath("$.unreadCount").isEqualTo(1);
        assertThat(list).bodyJson().extractingPath("$.items[0].message").asString().contains("다시 공개");
        assertThat(list).bodyJson().extractingPath("$.items[0].photoId").isEqualTo((int) photo);
        assertThat(list).bodyJson().extractingPath("$.items[0].read").isEqualTo(false);

        // 목록을 열면 모두 읽음
        assertThat(mvc.post().uri("/api/me/notices/read").cookie(ownerSession).with(csrf()).exchange()).hasStatus(204);
        assertThat(mvc.get().uri("/api/me/notices").cookie(ownerSession).exchange())
                .bodyJson().extractingPath("$.unreadCount").isEqualTo(0);
        // 다른 사람의 알림은 그대로
        assertThat(noticeService.unreadCount(r1)).isEqualTo(1);
    }

    @Test
    void 가려진_적이_없는_작례를_기각하면_게시자에게는_알리지_않는다() {
        long owner = insertUser("디카러버", "USER");
        long reporter = insertUser("신고자", "USER");
        long admin = insertUser("관리하는사람", "ADMIN");
        long photo = insertUpload(owner, "canon-ixus-30");
        report(reporter, photo, "WRONG_CAMERA");   // 가리지 않는 사유

        assertThat(adminPost(admin, "/api/admin/reports/photos/" + photo + "/reject", null)).hasStatus(204);

        assertThat(types(owner)).isEmpty();
        assertThat(types(reporter)).containsExactly("REPORT_REJECTED");
    }

    @Test
    void 삭제하면_사유를_알리고_지워진_작례로는_링크하지_않는다() {
        long owner = insertUser("디카러버", "USER");
        long reporter = insertUser("신고자", "USER");
        long admin = insertUser("관리하는사람", "ADMIN");
        long photo = insertUpload(owner, "canon-ixus-30");
        report(reporter, photo, "STOLEN");

        assertThat(adminPost(admin, "/api/admin/reports/photos/" + photo + "/delete", null)).hasStatus(204);

        MvcTestResult owners = mvc.get().uri("/api/me/notices").cookie(session(owner)).exchange();
        assertThat(owners).bodyJson().extractingPath("$.items[0].type").isEqualTo("PHOTO_DELETED");
        assertThat(owners).bodyJson().extractingPath("$.items[0].message").asString()
                .contains("내가 찍은 사진 도용").doesNotContain("신고자");
        assertThat(owners).bodyJson().extractingPath("$.items[0].photoId").isNull();
        assertThat(types(reporter)).containsExactly("REPORT_DELETED");
    }

    @Test
    void 기종을_바꾸면_새_기종_이름을_알린다() {
        long owner = insertUser("디카러버", "USER");
        long reporter = insertUser("신고자", "USER");
        long admin = insertUser("관리하는사람", "ADMIN");
        long photo = insertUpload(owner, "canon-ixus-30");
        report(reporter, photo, "WRONG_CAMERA");

        assertThat(adminPost(admin, "/api/admin/reports/photos/" + photo + "/change-camera",
                "{\"cameraSlug\":\"sony-dsc-t1\"}")).hasStatus(204);

        String cameraName = jdbc.sql("SELECT coalesce(name_ko, name) FROM camera WHERE slug = 'sony-dsc-t1'")
                .query(String.class).single();
        assertThat(mvc.get().uri("/api/me/notices").cookie(session(owner)).exchange())
                .bodyJson().extractingPath("$.items[0].message").asString().contains(cameraName);
        assertThat(types(owner)).containsExactly("PHOTO_CAMERA_CHANGED");
        assertThat(types(reporter)).containsExactly("REPORT_CAMERA_CHANGED");
    }

    @Test
    void 운영자가_바로_지운_작례도_게시자에게_알린다() {
        long owner = insertUser("디카러버", "USER");
        long admin = insertUser("관리하는사람", "ADMIN");
        long photo = insertUpload(owner, "canon-ixus-30");

        assertThat(mvc.delete().uri("/api/admin/photos/{id}", photo).cookie(session(admin)).with(csrf()).exchange())
                .hasStatus(204);

        assertThat(mvc.get().uri("/api/me/notices").cookie(session(owner)).exchange())
                .bodyJson().extractingPath("$.items[0].message").asString().contains("운영자가 확인한 뒤");
    }

    @Test
    void 탈퇴한_신고자에게는_남기지_않고_탈퇴하면_알림도_지운다() {
        long owner = insertUser("디카러버", "USER");
        long gone = insertUser("떠난신고자", "USER");
        long admin = insertUser("관리하는사람", "ADMIN");
        long photo = insertUpload(owner, "canon-ixus-30");
        report(gone, photo, "INAPPROPRIATE");
        jdbc.sql("UPDATE users SET deleted_at = now() WHERE id = :id").param("id", gone).update();

        assertThat(adminPost(admin, "/api/admin/reports/photos/" + photo + "/reject", null)).hasStatus(204);
        assertThat(types(gone)).isEmpty();

        // 게시자가 탈퇴하면 알림도 지운다
        long other = insertUpload(owner, "canon-ixus-30");
        report(insertUser("신고자", "USER"), other, "WRONG_CAMERA");
        assertThat(adminPost(admin, "/api/admin/reports/photos/" + other + "/change-camera",
                "{\"cameraSlug\":\"sony-dsc-t1\"}")).hasStatus(204);
        assertThat(types(owner)).isNotEmpty();
        assertThat(mvc.delete().uri("/api/me").cookie(session(owner)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"confirm\":true}").exchange()).hasStatus(204);
        assertThat(types(owner)).isEmpty();
    }

    @Test
    void 구십일이_지난_알림은_지운다() {
        long user = insertUser("디카러버", "USER");
        jdbc.sql("""
                INSERT INTO notice (user_id, type, created_at) VALUES
                  (:u, 'REPORT_REJECTED', now() - interval '91 days'),
                  (:u, 'REPORT_REJECTED', now() - interval '89 days')
                """).param("u", user).update();

        noticeService.purgeOld();

        assertThat(types(user)).hasSize(1);
    }

    // ---------- 도우미 ----------

    private List<String> types(long userId) {
        return jdbc.sql("SELECT type FROM notice WHERE user_id = :u ORDER BY id").param("u", userId)
                .query(String.class).list();
    }

    private void report(long reporterId, long photoId, String reason) {
        assertThat(mvc.post().uri("/api/photos/{id}/reports", photoId).cookie(session(reporterId))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"" + reason + "\"}")
                .with(csrf()).exchange()).hasStatus(201);
    }

    private MvcTestResult adminPost(long adminId, String path, String json) {
        var req = mvc.post().uri(path).cookie(session(adminId)).with(csrf());
        if (json != null) {
            req = req.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return req.exchange();
    }

    private Cookie session(long userId) {
        return TestSessions.loggedIn(sessions, userId);
    }

    private long insertUser(String nickname, String role) {
        return jdbc.sql("INSERT INTO users (provider, provider_user_id, nickname, role) VALUES ('GOOGLE', :n, :n, :r) RETURNING id")
                .param("n", nickname).param("r", role).query(Long.class).single();
    }

    private long insertUpload(long uploaderId, String cameraSlug) {
        return jdbc.sql("""
                        INSERT INTO photo (source, uploader_id, camera_id, width, height, original_key, display_key, thumbnail_key)
                        VALUES ('UPLOAD', :u, (SELECT id FROM camera WHERE slug = :slug), 400, 300,
                                'originals/notice-test.jpg', 'uploads/display/notice-test.jpg', 'uploads/thumb/notice-test.jpg')
                        RETURNING id
                        """).param("u", uploaderId).param("slug", cameraSlug).query(Long.class).single();
    }
}
