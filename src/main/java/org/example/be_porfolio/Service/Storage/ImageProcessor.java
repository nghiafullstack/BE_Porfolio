package org.example.be_porfolio.Service.Storage;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.luciad.imageio.webp.WebPWriteParam;

/**
 * Chuyển từ fitcoach-be. Đọc ảnh tải lên, kiểm đúng là ảnh (không tin đuôi tệp hay content-type client gửi),
 * chặn ảnh quá lớn về số điểm ảnh trước khi giải mã (ảnh bom), thu về cạnh dài tối đa 1920, ghi lại WebP.
 * Ghi lại cũng bỏ hết siêu dữ liệu (tọa độ GPS trong EXIF) của ảnh gốc.
 */
public final class ImageProcessor {

    private static final Logger log = LoggerFactory.getLogger(ImageProcessor.class);

    static final int MAX_EDGE = 1920;
    static final long MAX_PIXELS = 50_000_000L;
    static final Set<String> FORMATS = Set.of("jpeg", "png", "webp", "gif", "bmp");

    public record Result(byte[] bytes, int width, int height) {
    }

    private ImageProcessor() {
    }

    public static Result toWebp(byte[] input) {
        BufferedImage source = read(input);
        int w = source.getWidth();
        int h = source.getHeight();
        double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(w, h));
        int tw = Math.max(1, (int) Math.round(w * scale));
        int th = Math.max(1, (int) Math.round(h * scale));
        // Giữ nền trong suốt (logo công nghệ), fitcoach thì tô nền trắng
        BufferedImage target = new BufferedImage(tw, th,
                source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, tw, th, null);
        g.dispose();
        return new Result(encode(target), tw, th);
    }

    private static BufferedImage read(byte[] input) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
            Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
            if (readers == null || !readers.hasNext()) {
                throw notImage();
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!FORMATS.contains(format)) {
                    throw notImage();
                }
                reader.setInput(in, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > MAX_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ảnh vượt quá 50 triệu điểm ảnh");
                }
                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw notImage();
                }
                return image;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ResponseStatusException be) {
                throw be;
            }
            throw notImage();
        }
    }

    private static byte[] encode(BufferedImage image) {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByMIMEType("image/webp");
        if (!writers.hasNext()) {
            throw new IllegalStateException("Thiếu bộ ghi WebP");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
            WebPWriteParam param = new WebPWriteParam(writer.getLocale());
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionType(param.getCompressionTypes()[WebPWriteParam.LOSSY_COMPRESSION]);
            param.setCompressionQuality(0.8f);
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            log.error("Không ghi được WebP", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Không chuyển được ảnh");
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static ResponseStatusException notImage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ nhận ảnh JPEG/PNG/WebP/GIF/BMP, video MP4/MOV/WebM hoặc PDF");
    }
}
