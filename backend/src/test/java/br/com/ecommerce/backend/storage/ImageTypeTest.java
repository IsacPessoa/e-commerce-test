package br.com.ecommerce.backend.storage;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ImageTypeTest {

    @Test
    void detectsJpegPngAndWebpByContent() {
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};
        byte[] webp = "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);

        assertThat(ImageType.detect(jpeg)).contains(ImageType.JPEG);
        assertThat(ImageType.detect(png)).contains(ImageType.PNG);
        assertThat(ImageType.detect(webp)).contains(ImageType.WEBP);
    }

    @Test
    void rejectsTextSvgEmptyAndTruncatedContent() {
        assertThat(ImageType.detect("not an image".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(ImageType.detect("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(ImageType.detect(new byte[0])).isEmpty();
        assertThat(ImageType.detect(null)).isEmpty();
        assertThat(ImageType.detect(new byte[]{(byte) 0xFF, (byte) 0xD8})).isEmpty();
        // RIFF container that is not WebP (e.g. WAV)
        assertThat(ImageType.detect("RIFF\0\0\0\0WAVEfmt ".getBytes(StandardCharsets.ISO_8859_1))).isEmpty();
    }

    @Test
    void detectsTruncatedFiles() {
        byte[] pngHead = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
        byte[] pngFull = new byte[pngHead.length + 12];
        System.arraycopy(pngHead, 0, pngFull, 0, pngHead.length);
        byte[] iend = {0, 0, 0, 0, 'I', 'E', 'N', 'D', (byte) 0xAE, 0x42, 0x60, (byte) 0x82};
        System.arraycopy(iend, 0, pngFull, pngHead.length, iend.length);
        assertThat(ImageType.PNG.isComplete(pngHead)).isFalse();
        assertThat(ImageType.PNG.isComplete(pngFull)).isTrue();

        assertThat(ImageType.JPEG.isComplete(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2})).isFalse();
        assertThat(ImageType.JPEG.isComplete(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, (byte) 0xFF, (byte) 0xD9})).isTrue();
        assertThat(ImageType.JPEG.isComplete(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xFF, (byte) 0xD9, 0, 0})).isTrue();

        byte[] webpLies = "RIFF\u00FF\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1); // promises 255+8 bytes
        byte[] webpOk = "RIFF\u0008\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);  // promises 8+8 = 16 bytes, has 16
        assertThat(ImageType.WEBP.isComplete(webpLies)).isFalse();
        assertThat(ImageType.WEBP.isComplete(webpOk)).isTrue();
    }
}
