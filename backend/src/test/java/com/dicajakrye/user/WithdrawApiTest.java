package com.dicajakrye.user;

import static com.dicajakrye.TestCsrf.csrf;
import static org.assertj.core.api.Assertions.assertThat;

import com.dicajakrye.TestSessions;
import com.dicajakrye.TestcontainersConfiguration;
import com.dicajakrye.storage.ImageStorage;
import com.dicajakrye.storage.ImageStorage.Visibility;
import jakarta.servlet.http.Cookie;
import java.util.Map;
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

/** 회원 탈퇴 (PRD F10, API.md DELETE /api/me, ERD 3.5·5장, SECURITY.md 1장) */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WithdrawApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ImageStorage storage;

    @SuppressWarnings("rawtypes")
    @Autowired
    SessionRepository sessions;

    @Test
    void 로그인하고_확인에_체크해야_탈퇴된다() {
        long me = insertUser("디카러버");
        Cookie session = TestSessions.loggedIn(sessions, me);

        assertThat(mvc.delete().uri("/api/me").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirm\":true}").exchange()).hasStatus(401);
        assertThat(withdraw(session, "{\"confirm\":false}"))
                .hasStatus(400).bodyJson().extractingPath("$.code").isEqualTo("CONFIRM_REQUIRED");
        assertThat(withdraw(session, "{}")).hasStatus(400);
        assertThat(mvc.delete().uri("/api/me").with(csrf()).cookie(session).exchange()).hasStatus(400);

        assertThat(jdbc.sql("SELECT deleted_at IS NULL FROM users WHERE id = :id").param("id", me)
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void 탈퇴하면_개인정보와_작례를_지우고_다른_사람_것은_그대로_둔다() throws Exception {
        long me = insertUser("디카러버");
        long other = insertUser("똑딱이");
        long mine = insertUpload(me, "a");
        long hidden = insertUpload(me, "b");
        jdbc.sql("UPDATE photo SET hidden_at = now() WHERE id = :id").param("id", hidden).update();
        long others = insertUpload(other, "c");
        Cookie session = TestSessions.loggedIn(sessions, me);

        // 탈퇴 안내의 "올린 작례 N장"에는 신고로 가려진 작례도 센다
        assertThat(mvc.get().uri("/api/me").cookie(session).exchange())
                .bodyJson().extractingPath("$.photoCount").isEqualTo(2);

        assertThat(withdraw(session, "{\"confirm\":true}")).hasStatus(204);

        Map<String, Object> row = jdbc.sql("SELECT provider_user_id, nickname, deleted_at FROM users WHERE id = :id")
                .param("id", me).query().singleRow();
        assertThat(row.get("provider_user_id")).isNull();
        assertThat(row.get("nickname")).isEqualTo("탈퇴한 사용자#" + me);
        assertThat(row.get("deleted_at")).isNotNull();

        assertThat(deleted(mine)).isTrue();
        assertThat(deleted(hidden)).isTrue();
        assertThat(deleted(others)).isFalse();
        assertThat(mvc.get().uri("/api/users/{n}", "디카러버").exchange()).hasStatus(404);
        assertThat(mvc.get().uri("/api/photos/{id}", mine).exchange()).hasStatus(404);

        // 파일은 응답 뒤에 지운다
        for (String k : new String[] {"a", "b"}) {
            awaitGone(Visibility.PUBLIC, "uploads/display/" + k + ".jpg");
            awaitGone(Visibility.PUBLIC, "uploads/thumb/" + k + ".jpg");
            awaitGone(Visibility.PRIVATE, "originals/" + k + ".jpg");
        }
        assertThat(storage.exists(Visibility.PUBLIC, "uploads/thumb/c.jpg")).isTrue();
        storage.delete(Visibility.PUBLIC, "uploads/display/c.jpg");
        storage.delete(Visibility.PUBLIC, "uploads/thumb/c.jpg");
        storage.delete(Visibility.PRIVATE, "originals/c.jpg");
    }

    @Test
    void 탈퇴하면_다른_기기의_로그인도_끊긴다() {
        long me = insertUser("디카러버");
        Cookie phone = TestSessions.loggedIn(sessions, me);
        Cookie laptop = TestSessions.loggedIn(sessions, me);
        Cookie someoneElse = TestSessions.loggedIn(sessions, insertUser("똑딱이"));
        assertThat(sessionCount(me)).isEqualTo(2);

        assertThat(withdraw(phone, "{\"confirm\":true}")).hasStatus(204);

        // /api/me는 탈퇴한 회원이면 어차피 401이므로, 세션 자체가 지워졌는지 DB로 본다
        assertThat(sessionCount(me)).isZero();
        assertThat(mvc.get().uri("/api/me").cookie(phone).exchange()).hasStatus(401);
        assertThat(mvc.get().uri("/api/me").cookie(laptop).exchange()).hasStatus(401);
        assertThat(mvc.get().uri("/api/me").cookie(someoneElse).exchange()).hasStatusOk();
    }

    @Test
    void 탈퇴한_사람의_신고는_남고_신고자는_탈퇴한_사용자로_보인다() {
        long owner = insertUser("디카러버");
        long reporter = insertUser("신고자");
        long admin = insertUser("관리하는사람");
        jdbc.sql("UPDATE users SET role = 'ADMIN' WHERE id = :id").param("id", admin).update();
        long photo = insertUpload(owner, "d");
        jdbc.sql("INSERT INTO report (photo_id, reporter_id, reason) VALUES (:p, :r, 'WRONG_CAMERA')")
                .param("p", photo).param("r", reporter).update();

        assertThat(withdraw(TestSessions.loggedIn(sessions, reporter), "{\"confirm\":true}")).hasStatus(204);

        MvcTestResult list = mvc.get().uri("/api/admin/reports").cookie(TestSessions.loggedIn(sessions, admin)).exchange();
        assertThat(list).hasStatusOk();
        assertThat(list).bodyJson().extractingPath("$[0].reports[0].reporterNickname").isEqualTo("탈퇴한 사용자");
        storage.delete(Visibility.PUBLIC, "uploads/display/d.jpg");
        storage.delete(Visibility.PUBLIC, "uploads/thumb/d.jpg");
        storage.delete(Visibility.PRIVATE, "originals/d.jpg");
    }

    // ---------- 도우미 ----------

    private MvcTestResult withdraw(Cookie session, String body) {
        return mvc.delete().uri("/api/me").with(csrf()).cookie(session)
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private long insertUser(String nickname) {
        return jdbc.sql("INSERT INTO users (provider, provider_user_id, nickname) VALUES ('KAKAO', :n, :n) RETURNING id")
                .param("n", nickname).query(Long.class).single();
    }

    /** 파일도 실제로 만든다 (로컬 저장소) */
    private long insertUpload(long uploaderId, String key) {
        String display = "uploads/display/" + key + ".jpg";
        String thumb = "uploads/thumb/" + key + ".jpg";
        String original = "originals/" + key + ".jpg";
        storage.put(Visibility.PUBLIC, display, new byte[] {1}, "image/jpeg");
        storage.put(Visibility.PUBLIC, thumb, new byte[] {1}, "image/jpeg");
        storage.put(Visibility.PRIVATE, original, new byte[] {1}, "image/jpeg");
        return jdbc.sql("""
                        INSERT INTO photo (source, uploader_id, camera_id, original_key, display_key, thumbnail_key)
                        VALUES ('UPLOAD', :u, (SELECT id FROM camera WHERE slug = 'canon-ixus-30'), :o, :d, :t)
                        RETURNING id
                        """)
                .param("u", uploaderId).param("o", original).param("d", display).param("t", thumb)
                .query(Long.class).single();
    }

    /** spring_session.PRINCIPAL_NAME은 회원 id (LoginUser.getName) */
    private int sessionCount(long userId) {
        return jdbc.sql("SELECT count(*) FROM spring_session WHERE principal_name = :p")
                .param("p", String.valueOf(userId)).query(Integer.class).single();
    }

    private boolean deleted(long photoId) {
        return jdbc.sql("SELECT deleted_at IS NOT NULL FROM photo WHERE id = :id").param("id", photoId)
                .query(Boolean.class).single();
    }

    private void awaitGone(Visibility v, String key) throws InterruptedException {
        for (int i = 0; i < 50 && storage.exists(v, key); i++) {
            Thread.sleep(100);
        }
        assertThat(storage.exists(v, key)).as(key).isFalse();
    }
}
