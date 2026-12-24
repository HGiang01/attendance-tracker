package me.giangnguyen.attendancetracker.common.util;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.common.exception.InvalidImageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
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
import java.time.Duration;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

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

    /** Returns the S3 object key to persist in the database and pass to deleteImage. */
    public String uploadImage(MultipartFile file, String fileName) throws IOException {
        // Reject path separators and control characters in the supplied name.
        if (fileName == null || fileName.isBlank() || fileName.matches("(?s).*[\\\\/\\p{Cntrl}].*")) {
            throw new InvalidImageException("Invalid image file name.");
        }

        if (file.getSize() > MAX_BYTES) {
            byte[] jpeg = compressJpeg(file);
            return upload(fileName, "jpeg", RequestBody.fromBytes(jpeg));
        }

        String format = validateImage(file);
        try (InputStream stream = file.getInputStream()) {
            return upload(fileName, format, RequestBody.fromInputStream(stream, file.getSize()));
        }
    }

    public String uploadRequestAttachment(MultipartFile file) throws IOException {
        String key = "requests/" + UUID.randomUUID();
        String contentType;
        if ("application/pdf".equals(file.getContentType())) {
            try (InputStream stream = file.getInputStream()) {
                if (!java.util.Arrays.equals(stream.readNBytes(5), "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
                    throw new InvalidImageException("Invalid PDF attachment.");
                }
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
            s3Client.putObject(upload, RequestBody.fromInputStream(stream, file.getSize()));
        }
        return key;
    }

    public void deleteImage(String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }

    private String upload(String fileName, String format, RequestBody body) {
        String key = UUID.randomUUID() + "-" + withImageExtension(fileName, format);
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType("image/" + format)
                .build();
        s3Client.putObject(request, body);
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

    // Match the suffix to the stored format, including images converted to JPEG.
    private String withImageExtension(String name, String format) {
        int dot = name.lastIndexOf('.');
        String extension = name.substring(dot + 1);
        if (dot > 0 && (format.equalsIgnoreCase(extension)
                || ("jpeg".equals(format) && "jpg".equalsIgnoreCase(extension)))) {
            return name;
        }

        String base = dot > 0 ? name.substring(0, dot) : name;
        return base + ("jpeg".equals(format) ? ".jpg" : "." + format);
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
