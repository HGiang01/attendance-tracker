package me.giangnguyen.attendancetracker.common.util;

import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import me.giangnguyen.attendancetracker.common.config.BackblazeConfig;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import software.amazon.awssdk.services.s3.paginators.ListObjectVersionsIterable;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsRequest;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ImageStorageUtilTest {
    private final S3Client client = mock(S3Client.class);
    private final ImageStorageUtil storage = new ImageStorageUtil(client, mock(S3Presigner.class));
    private final ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
    private final ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);

    ImageStorageUtilTest() {
        ReflectionTestUtils.setField(storage, "bucket", "photos");
        when(client.listObjectVersions(any(ListObjectVersionsRequest.class))).thenAnswer(call -> {
            String key = call.<ListObjectVersionsRequest>getArgument(0).prefix();
            return ListObjectVersionsResponse.builder()
                    .versions(version -> version.key(key).versionId("v1"), version -> version.key(key + "x").versionId("other"))
                    .build();
        });
    }

    @Test
    void storesRequestImagesAndPdfUnderGeneratedKeys() throws IOException {
        assertTrue(storage.uploadRequestAttachment(png(8, 8), "Leave_A").endsWith(".png"));
        var pdf = new MockMultipartFile("file", "proof.pdf", "application/pdf",
                "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        String key = storage.uploadRequestAttachment(pdf, "Leave_A");
        assertTrue(key.matches("requests/[0-9a-f-]{36}_Leave_A\\.pdf"));
        assertTrue(key.endsWith(".pdf"));
        verify(client, times(2)).putObject(request.capture(), body.capture());
        assertEquals("application/pdf", request.getValue().contentType());
        assertEquals("attachment", request.getValue().contentDisposition());
        var invalid = new MockMultipartFile("file", "fake.pdf", "application/pdf", new byte[]{1, 2});
        assertThrows(InvalidImageException.class, () -> storage.uploadRequestAttachment(invalid, "Leave_A"));
    }

    @Test
    void buildsAsciiFileNames() {
        assertEquals("LateEarly_NguyenVanA_20261130",
                ImageStorageUtil.buildFileName("late_early", "Nguyễn Văn A", "20261130"));
        assertEquals("DangThiUt_NN_BenCat2", ImageStorageUtil.buildFileName("Đặng thị Út", "NN", "../Bến Cát (2)"));
        assertEquals(60, ImageStorageUtil.buildFileName("a".repeat(500)).length());
    }

    @Test
    void signsTemporaryUrlForConfiguredBucket() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                    "b2.endpoint=https://storage.example.com", "b2.region=us-west-004",
                    "b2.key-id=test", "b2.application-key=secret", "b2.bucket=photos");
            context.register(BackblazeConfig.class, ImageStorageUtil.class);
            context.refresh();

            String url = context.getBean(ImageStorageUtil.class).getUrl("check in.jpg");
            assertTrue(url.startsWith("https://storage.example.com/photos/check%20in.jpg?"));
            assertTrue(url.contains("X-Amz-Expires=900"));
            assertTrue(url.contains("X-Amz-Signature="));
        }
    }

    @Test
    void preservesSmallImageAndDeletesByReturnedKey() throws IOException {
        var file = png(10, 20);
        String key = storage.uploadImage(file, "arrival");

        verify(client).putObject(request.capture(), body.capture());
        assertEquals("photos", request.getValue().bucket());
        assertEquals(key, request.getValue().key());
        assertTrue(key.matches("attendance/[0-9a-f-]{36}_arrival\\.png"));
        assertEquals("image/png", request.getValue().contentType());
        assertArrayEquals(file.getBytes(), body.getValue().contentStreamProvider().newStream().readAllBytes());
        assertNotEquals(key, storage.uploadImage(file, "arrival"));

        storage.deleteImage(key);
        verify(client).deleteObject(DeleteObjectRequest.builder().bucket("photos").key(key).versionId("v1").build());
    }

    @Test
    void deletesEveryStoredVersionAndHiddenMarker() {
        doReturn(ListObjectVersionsResponse.builder()
                .versions(version -> version.key("a.jpg").versionId("v1"))
                .deleteMarkers(marker -> marker.key("a.jpg").versionId("hidden")).build())
                .when(client).listObjectVersions(any(ListObjectVersionsRequest.class));
        storage.deleteImage("a.jpg");
        for (String version : new String[]{"v1", "hidden"}) {
            verify(client).deleteObject(
                    DeleteObjectRequest.builder().bucket("photos").key("a.jpg").versionId(version).build());
        }
        verifyNoMoreDeletes(2);
    }

    @Test
    void addsUpEveryVersionAcrossPages() {
        doAnswer(call -> new ListObjectVersionsIterable(client, call.getArgument(0)))
                .when(client).listObjectVersionsPaginator(any(ListObjectVersionsRequest.class));
        doReturn(ListObjectVersionsResponse.builder().isTruncated(true).nextKeyMarker("a.jpg")
                        .versions(version -> version.key("a.jpg").size(10L)).build(),
                ListObjectVersionsResponse.builder().isTruncated(false)
                        .versions(version -> version.key("a.jpg").size(5L), version -> version.key("b.jpg").size(1L))
                        .deleteMarkers(marker -> marker.key("hidden.jpg")).build())
                .when(client).listObjectVersions(any(ListObjectVersionsRequest.class));

        assertEquals(java.util.Map.of("a.jpg", 15L, "b.jpg", 1L), storage.getStoredFileSizes());
    }

    @Test
    void compressesLargeImageWithoutResizing() throws IOException {
        var file = png(2400, 2000);
        assertTrue(file.getSize() > 5 * 1024 * 1024);
        String key = storage.uploadImage(file, "arrival");

        verify(client).putObject(request.capture(), body.capture());
        assertTrue(key.matches("attendance/[0-9a-f-]{36}_arrival\\.jpg"));
        assertEquals("image/jpeg", request.getValue().contentType());
        var bytes = body.getValue().contentStreamProvider().newStream().readAllBytes();
        assertTrue(bytes.length <= 5 * 1024 * 1024);
        var result = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
        assertEquals(2400, result.getWidth());
        assertEquals(2000, result.getHeight());
    }

    @Test
    void closesBothStreamsAfterSuccessfulUploadAndS3Failure() throws IOException {
        MockMultipartFile file = spy(png(20, 20));
        InputStream validation = spy(file.getInputStream());
        InputStream upload = spy(file.getInputStream());
        InputStream retryValidation = spy(file.getInputStream());
        InputStream retryUpload = spy(file.getInputStream());
        doReturn(validation, upload, retryValidation, retryUpload).when(file).getInputStream();

        storage.uploadImage(file, "photo.png");
        verify(validation).close();
        verify(upload).close();

        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(new IllegalStateException("S3 unavailable"));
        assertThrows(IllegalStateException.class, () -> storage.uploadImage(file, "photo.png"));
        verify(retryValidation).close();
        verify(retryUpload).close();
    }

    @Test
    void rejectsFakeImagesAndPathsBeforeUpload() throws IOException {
        MockMultipartFile fake = spy(new MockMultipartFile("file", "fake.png", "image/png", new byte[]{1, 2}));
        InputStream invalid = spy(fake.getInputStream());
        doReturn(invalid).when(fake).getInputStream();
        assertThrows(InvalidImageException.class, () -> storage.uploadImage(fake, "fake.png"));
        verify(invalid).close();
        var valid = png(2, 2);
        assertThrows(InvalidImageException.class, () -> storage.uploadImage(valid, "../file.png"));
        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void rejectsOversizeRequestAttachmentBeforeUpload() {
        var file = new MockMultipartFile("file", "proof.png", "image/png", new byte[5 * 1024 * 1024 + 1]);
        assertThrows(InvalidImageException.class, () -> storage.uploadRequestAttachment(file, "Leave_A"));
        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void removesUploadsOnRollbackAndDeletedKeysOnlyAfterCommit() throws IOException {
        TransactionSynchronizationManager.initSynchronization();
        try {
            String attachment = storage.uploadRequestAttachment(png(8, 8), "Leave_A");
            String photo = storage.uploadImage(png(8, 8), "attendance");
            storage.deleteImageAfterCommit("requests/old.pdf");
            verify(client, never()).deleteObject(any(DeleteObjectRequest.class));
            var callbacks = TransactionSynchronizationManager.getSynchronizations();

            callbacks.forEach(callback -> callback.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
            verifyDeleted("requests/old.pdf");
            verifyNoMoreDeletes(1);

            callbacks.forEach(callback -> callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            verifyDeleted(attachment);
            verifyDeleted(photo);
            verifyNoMoreDeletes(3);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void verifyDeleted(String key) {
        verify(client).deleteObject(DeleteObjectRequest.builder().bucket("photos").key(key).versionId("v1").build());
    }

    private void verifyNoMoreDeletes(int total) {
        verify(client, times(total)).deleteObject(any(DeleteObjectRequest.class));
    }

    private MockMultipartFile png(int width, int height) throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
        new Random(42).nextBytes(((DataBufferByte) image.getRaster().getDataBuffer()).getData());
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return new MockMultipartFile("file", bytes.toByteArray());
    }
}
