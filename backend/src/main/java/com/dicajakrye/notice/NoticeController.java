package com.dicajakrye.notice;

import com.dicajakrye.auth.CurrentUser;
import com.dicajakrye.common.ApiException;
import com.dicajakrye.common.ErrorCode;
import com.dicajakrye.user.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 내 알림 (API.md 2장). 안 읽은 개수는 GET /api/me의 unreadNoticeCount로도 준다 */
@RestController
public class NoticeController {

    private final NoticeService notices;
    private final UserService userService;

    public NoticeController(NoticeService notices, UserService userService) {
        this.notices = notices;
        this.userService = userService;
    }

    @GetMapping("/api/me/notices")
    public NoticeService.Notices list() {
        return notices.list(activeUserId());
    }

    /** 알림 목록을 열면 모두 읽음으로 */
    @PostMapping("/api/me/notices/read")
    public ResponseEntity<Void> markAllRead() {
        notices.markAllRead(activeUserId());
        return ResponseEntity.noContent().build();
    }

    private long activeUserId() {
        long userId = CurrentUser.id().orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
        if (userService.me(userId).isEmpty()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }
}
