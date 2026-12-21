package com.dicajakrye.photo;

import com.dicajakrye.storage.ImageStorage;
import com.dicajakrye.storage.ImageStorage.Visibility;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 작례 파일(보기용·썸네일·원본) 삭제. DB에서 작례를 지운(deleted_at) 뒤에 부른다.
 * 실패해도 작례는 이미 안 보이므로 오류를 내지 않고 기록만 남긴다. 남은 파일은 정리 배치가 지운다. (이슈 #5)
 */
@Component
public class PhotoFiles {

    private static final Logger log = LoggerFactory.getLogger(PhotoFiles.class);

    private final ImageStorage storage;

    public PhotoFiles(ImageStorage storage) {
        this.storage = storage;
    }

    public record Keys(long photoId, String displayKey, String thumbnailKey, String originalKey) {
    }

    public void delete(Keys k) {
        try {
            storage.delete(Visibility.PUBLIC, k.displayKey());
            storage.delete(Visibility.PUBLIC, k.thumbnailKey());
            if (k.originalKey() != null) {
                storage.delete(Visibility.PRIVATE, k.originalKey());
            }
        } catch (RuntimeException e) {
            log.warn("작례 {} 파일 삭제 실패 (정리 배치가 지움): {}", k.photoId(), e.toString());
        }
    }

    /** 회원 탈퇴처럼 한 번에 많을 때. 응답을 기다리게 하지 않는다 (API.md DELETE /api/me) */
    @Async
    public void deleteAllAsync(List<Keys> keys) {
        keys.forEach(this::delete);
    }
}
