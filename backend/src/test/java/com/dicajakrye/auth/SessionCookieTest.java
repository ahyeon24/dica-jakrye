package com.dicajakrye.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.dicajakrye.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * 세션 쿠키 속성 (API.md 1.2, SECURITY.md 1장, 개인정보처리방침 7번).
 * 쿠키 설정(server.servlet.session.cookie)은 내장 서버가 있을 때만 적용돼서 MockMvc 테스트로는 확인할 수 없다.
 * 그래서 실제 서버를 띄워 확인한다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SessionCookieTest {

    @LocalServerPort
    int port;

    @Test
    void 세션_쿠키는_HttpOnly_SameSite_Lax이고_30일_유지된다() throws Exception {
        // 로그인 시작 주소는 돌아갈 곳을 세션에 저장하므로 세션 쿠키가 생긴다
        HttpResponse<Void> res = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/oauth2/authorization/google?redirect=/"))
                        .build(),
                HttpResponse.BodyHandlers.discarding());

        String session = res.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith("SESSION=")).findFirst().orElseThrow();
        assertThat(session).contains("HttpOnly").contains("SameSite=Lax").contains("Max-Age=2592000");
    }
}
