package me.giangnguyen.attendancetracker.common.util;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteMarkerEntry;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsRequest;
import software.amazon.awssdk.services.s3.model.ObjectVersion;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class ImageStorageUtil {
    private static final int MAX_BYTES = 5 * 1024 * 1024;

    private final S3Client s3Client;

    private final S3Presigner presigner;

    @Value("${b2.bucket}")
    private String bucket;

    /** Generate a temporary download link only after checking the caller's access to the image. */
    public String getUrl(String key) {
        return presigner.presignGetObject(request -> request
                        .signatureDuration(Duration.ofMinutes(15))
                        .getObjectRequest(object -> object.bucket(bucket).key(key)))
                .url().toExternalForm();
    }

    /** Skips legacy values that are not object keys created by uploadRequestAttachment. */
    public List<String> getRequestAttachmentUrls(List<String> keys) {
        return keys.stream()
                .filter(key -> key.startsWith("requests/"))
                .map(this::getUrl)
                .toList();
    }

    /** Joins parts such as "Nguyễn Văn A" into an ASCII file name: NguyenVanA_20261130. */
    public static String buildFileName(String... parts) {
        return Arrays.stream(parts).map(ImageStorageUtil::toPascalCase).collect(Collectors.joining("_"));
    }

    private static String toPascalCase(String text) {
        String ascii = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D');
        String name = Arrays.stream(ascii.split("[^A-Za-z0-9]+"))
                .filter(word -> !word.isEmpty())
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining());
        // Object keys have a length limit, while names in the database do not.
        return name.substring(0, Math.min(name.length(), 60));
    }

    /** Returns the S3 object key to persist. The object is removed if the current transaction rolls back. */
    public String uploadImage(MultipartFile file, String fileName) {
        // Reject path separators and control characters in the supplied name.
        if (fileName == null || fileName.isBlank() || fileName.matches("(?s).*[\\\\/\\p{Cntrl}].*")) {
            throw new InvalidImageException("Invalid image file name.");
        }

        try {
            if (file.getSize() > MAX_BYTES) {
                byte[] jpeg = compressJpeg(file);
                return upload(fileName, "jpeg", RequestBody.fromBytes(jpeg));
            }

            String format = validateImage(file);
            try (InputStream stream = file.getInputStream()) {
                return upload(fileName, format, RequestBody.fromInputStream(stream, file.getSize()));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the S3 object key to persist. The object is removed if the current transaction rolls back. */
    public String uploadRequestAttachment(MultipartFile file, String fileName) {
        if (file.getSize() > MAX_BYTES) {
            throw new InvalidImageException("Request attachment exceeds 5 MB.");
        }

        String key = "requests/" + UUID.randomUUID() + "_" + fileName;
        String contentType;
        if ("application/pdf".equals(file.getContentType())) {
            try (InputStream stream = file.getInputStream()) {
                if (!java.util.Arrays.equals(stream.readNBytes(5), "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
                    throw new InvalidImageException("Invalid PDF attachment.");
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            key += ".pdf";
            contentType = "application/pdf";
        } else {
            String format = validateImage(file);
            if (!"jpeg".equals(format) && !"png".equals(format)) {
                throw new InvalidImageException("Expected JPEG, PNG or PDF.");
            }
            key += "jpeg".equals(format) ? ".jpg" : ".png";
            contentType = "image/" + format;
        }

        PutObjectRequest upload = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .contentDisposition("attachment")
                .build();
        try (InputStream stream = file.getInputStream()) {
            putObject(upload, RequestBody.fromInputStream(stream, file.getSize()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return key;
    }

    /** Backblaze keeps old versions, so deleting without a version ID would only hide the file. */
    public void deleteImage(String key) {
        var stored = s3Client.listObjectVersions(
                ListObjectVersionsRequest.builder().bucket(bucket).prefix(key).build());
        Stream.concat(
                stored.versions().stream().filter(version -> version.key().equals(key)).map(ObjectVersion::versionId),
                stored.deleteMarkers().stream().filter(marker -> marker.key().equals(key)).map(DeleteMarkerEntry::versionId)
        ).forEach(versionId -> s3Client.deleteObject(
                DeleteObjectRequest.builder().bucket(bucket).key(key).versionId(versionId).build()));
    }

    /** Returns the bytes used by each object key, adding up every stored version. */
    public Map<String, Long> getStoredFileSizes() {
        return s3Client.listObjectVersionsPaginator(ListObjectVersionsRequest.builder().bucket(bucket).build())
                .versions().stream()
                .collect(Collectors.toMap(ObjectVersion::key, ObjectVersion::size, Long::sum));
    }

    /** Keeps the object when the transaction that removes its key rolls back. */
    public void deleteImageAfterCommit(String key) {
        deleteWhenTransactionEnds(key, TransactionSynchronization.STATUS_COMMITTED);
    }

    // Object storage does not participate in the database transaction.
    private void deleteWhenTransactionEnds(String key, int expectedStatus) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == expectedStatus) {
                    deleteImage(key);
                }
            }
        });
    }

    private void putObject(PutObjectRequest request, RequestBody body) {
        s3Client.putObject(request, body);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteWhenTransactionEnds(request.key(), TransactionSynchronization.STATUS_ROLLED_BACK);
        }
    }

    private String upload(String fileName, String format, RequestBody body) {
        String key = "attendance/" + UUID.randomUUID() + "_" + fileName + ("jpeg".equals(format) ? ".jpg" : "." + format);
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType("image/" + format)
                .build();
        putObject(request, body);
        return key;
    }

    private String validateImage(MultipartFile file) {
        try (InputStream stream = file.getInputStream();
             ImageInputStream input = ImageIO.createImageInputStream(stream)) {
            ImageReader reader = openReader(input);
            try {
                // Only sample pixels for validation. The original bytes go to S3.
                ImageReadParam params = reader.getDefaultReadParam();
                params.setSourceSubsampling(8, 8, 0, 0);
                reader.read(0, params).flush();
                return reader.getFormatName().toLowerCase(Locale.ROOT);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new InvalidImageException("Cannot decode image.");
        }
    }

    private ImageReader openReader(ImageInputStream input) throws IOException {
        Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
        if (!readers.hasNext()) {
            throw new InvalidImageException("Unsupported image format.");
        }

        ImageReader reader = readers.next();
        try {
            reader.setInput(input, true, true);
            // Check dimensions before allocating memory for the decoded pixels.
            if ((long) reader.getWidth(0) * reader.getHeight(0) > 50_000_000L) {
                throw new InvalidImageException("Image exceeds 50 megapixels.");
            }
            return reader;
        } catch (IOException | RuntimeException e) {
            reader.dispose();
            throw e;
        }
    }

    private byte[] compressJpeg(MultipartFile file) throws IOException {
        BufferedImage image;
        try (InputStream stream = file.getInputStream();
             ImageInputStream input = ImageIO.createImageInputStream(stream)) {
            ImageReader reader = openReader(input);
            try {
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new InvalidImageException("Cannot decode image.");
        }

        try {
            return encodeJpeg(image);
        } finally {
            image.flush();
        }
    }

    // Flatten transparency on white only when the source needs conversion.
    private byte[] encodeJpeg(BufferedImage image) throws IOException {
        if (!image.getColorModel().hasAlpha() && image.getColorModel().getComponentSize(0) <= 8
                && !(image.getColorModel() instanceof IndexColorModel)) {
            return writeJpeg(image);
        }

        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        try {
            Graphics2D graphics = rgb.createGraphics();
            try {
                graphics.drawImage(image, 0, 0, Color.WHITE, null);
            } finally {
                graphics.dispose();
            }
            return writeJpeg(rgb);
        } finally {
            rgb.flush();
        }
    }

    private byte[] writeJpeg(BufferedImage rgb) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            // Encode from the same pixels each time to avoid accumulating JPEG artifacts.
            for (int quality = 95; quality >= 0; quality -= 5) {
                buffer.reset();
                try (MemoryCacheImageOutputStream output = new MemoryCacheImageOutputStream(buffer)) {
                    writer.setOutput(output);
                    params.setCompressionQuality(quality / 100f);
                    writer.write(null, new IIOImage(rgb, null, null), params);
                }
                if (buffer.size() <= MAX_BYTES) {
                    return buffer.toByteArray();
                }
            }
        } finally {
            writer.dispose();
        }

        throw new InvalidImageException("Cannot compress image to 5 MB without resizing.");
    }
}
