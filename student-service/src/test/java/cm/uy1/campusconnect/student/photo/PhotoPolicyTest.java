package cm.uy1.campusconnect.student.photo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import cm.uy1.campusconnect.student.exception.ApiException;

class PhotoPolicyTest {

    private final PhotoPolicy policy = new PhotoPolicy();

    @Test
    void uneyPhotoPortraitEstRameneeAuFormatDIdentite() throws Exception {
        PhotoPolicy.NormalizedPhoto photo = policy.normalize(PhotoFixtures.jpeg(700, 900));

        assertThat(photo.contentType()).isEqualTo("image/jpeg");
        assertThat(photo.width()).isEqualTo(413);
        assertThat(photo.height()).isEqualTo(531);

        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(photo.content()));
        assertThat(decoded.getWidth()).isEqualTo(413);
        assertThat(decoded.getHeight()).isEqualTo(531);
    }

    @Test
    void lePngEstAccepteEtConvertiEnJpeg() {
        PhotoPolicy.NormalizedPhoto photo = policy.normalize(PhotoFixtures.png(350, 450));

        assertThat(photo.content()).startsWith(new byte[] {(byte) 0xFF, (byte) 0xD8});
    }

    @Test
    void unFondTransparentDevientBlanc() throws Exception {
        PhotoPolicy.NormalizedPhoto photo = policy.normalize(PhotoFixtures.transparentPng(350, 450));

        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(photo.content()));
        int rgb = decoded.getRGB(200, 260);
        assertThat((rgb >> 16) & 0xFF).isGreaterThan(245);
        assertThat((rgb >> 8) & 0xFF).isGreaterThan(245);
        assertThat(rgb & 0xFF).isGreaterThan(245);
    }

    @Test
    void lesMetadonneesDuFichierDOrigineSontSupprimees() {
        byte[] upload = PhotoFixtures.jpegWithExif(700, 900);
        assertThat(new String(upload, StandardCharsets.ISO_8859_1)).contains("GPS-3.8570N");

        PhotoPolicy.NormalizedPhoto photo = policy.normalize(upload);

        String stored = new String(photo.content(), StandardCharsets.ISO_8859_1);
        assertThat(stored).doesNotContain("Exif").doesNotContain("GPS-3.8570N");
    }

    @Test
    void unFichierAbsentOuVideEstRefuse() {
        assertRejected(null, "PHOTO_EMPTY", HttpStatus.UNPROCESSABLE_ENTITY);
        assertRejected(new byte[0], "PHOTO_EMPTY", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void unFichierTropLourdEstRefuseSansEtreDecode() {
        byte[] heavy = new byte[(int) PhotoPolicy.MAX_BYTES + 1];

        assertRejected(heavy, "PHOTO_TOO_LARGE", HttpStatus.PAYLOAD_TOO_LARGE);
    }

    @Test
    void unFichierQuiNEstPasUneImageEstRefuse() {
        assertRejected("%PDF-1.7 ceci n'est pas une photo".getBytes(StandardCharsets.UTF_8),
                "PHOTO_UNSUPPORTED", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void unFormatDImageNonPrevuEstRefuse() {
        assertRejected(PhotoFixtures.gif(350, 450), "PHOTO_UNSUPPORTED", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void uneImageTronqueeEstSignaleeIllisible() {
        byte[] whole = PhotoFixtures.jpeg(700, 900);
        byte[] truncated = Arrays.copyOf(whole, whole.length / 8);

        assertRejected(truncated, "PHOTO_UNREADABLE", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void unePhotoTropPetiteEstRefusee() {
        assertRejected(PhotoFixtures.jpeg(200, 257), "PHOTO_TOO_SMALL", HttpStatus.UNPROCESSABLE_ENTITY);
        assertRejected(PhotoFixtures.jpeg(320, 300), "PHOTO_TOO_SMALL", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void unePhotoAuMauvaisFormatEstRefusee() {
        assertRejected(PhotoFixtures.jpeg(900, 700), "PHOTO_BAD_RATIO", HttpStatus.UNPROCESSABLE_ENTITY);
        assertRejected(PhotoFixtures.jpeg(600, 600), "PHOTO_BAD_RATIO", HttpStatus.UNPROCESSABLE_ENTITY);
        assertRejected(PhotoFixtures.jpeg(400, 900), "PHOTO_BAD_RATIO", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void lesDimensionsAnnonceesSontVerifieesAvantLeDecodage() {
        assertRejected(PhotoFixtures.pngClaiming(20000, 25000),
                "PHOTO_TOO_LARGE_DIMENSIONS", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    private void assertRejected(byte[] upload, String code, HttpStatus status) {
        assertThatThrownBy(() -> policy.normalize(upload))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(code);
                    assertThat(e.getStatus()).isEqualTo(status);
                });
    }
}
