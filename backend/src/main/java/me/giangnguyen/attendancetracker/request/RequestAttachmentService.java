package me.giangnguyen.attendancetracker.request;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import me.giangnguyen.attendancetracker.common.util.ImageStorageUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RequestAttachmentService {
    private final ImageStorageUtil imageStorageUtil;

    public List<String> store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return List.of();
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new InvalidImageException("Request attachment exceeds 5 MB.");
        }

        String key;
        try {
            key = imageStorageUtil.uploadRequestAttachment(file);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    imageStorageUtil.deleteImage(key);
                }
            }
        });
        return List.of(key);
    }

    public List<String> getAttachmentUrls(List<String> keys) {
        return keys.stream()
                .filter(key -> key.startsWith("requests/"))
                .map(imageStorageUtil::getUrl)
                .toList();
    }
}
