package cm.uy1.campusconnect.student.photo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

/** Images de test fabriquées en mémoire : aucun fichier binaire dans le dépôt. */
public final class PhotoFixtures {

    private PhotoFixtures() {
    }

    public static byte[] jpeg(int width, int height) {
        return write(solid(width, height, BufferedImage.TYPE_INT_RGB, new Color(60, 90, 140)), "jpeg");
    }

    public static byte[] png(int width, int height) {
        return write(solid(width, height, BufferedImage.TYPE_INT_RGB, new Color(60, 90, 140)), "png");
    }

    /** PNG entièrement transparent : le fond doit ressortir blanc, pas noir. */
    public static byte[] transparentPng(int width, int height) {
        return write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png");
    }

    public static byte[] gif(int width, int height) {
        return write(solid(width, height, BufferedImage.TYPE_INT_RGB, Color.GRAY), "gif");
    }

    /** JPEG valide auquel on ajoute un segment APP1 « Exif », comme le fait un téléphone. */
    public static byte[] jpegWithExif(int width, int height) {
        byte[] plain = jpeg(width, height);
        byte[] marker = "Exif\0\0GPS-3.8570N-11.5013E".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        int length = marker.length + 2;
        ByteArrayOutputStream out = new ByteArrayOutputStream(plain.length + length + 2);
        out.write(plain, 0, 2);                       // SOI
        out.write(0xFF);
        out.write(0xE1);                              // APP1
        out.write((length >> 8) & 0xFF);
        out.write(length & 0xFF);
        out.write(marker, 0, marker.length);
        out.write(plain, 2, plain.length - 2);
        return out.toByteArray();
    }

    /** PNG minuscule dont l'en-tête annonce des dimensions démesurées. */
    public static byte[] pngClaiming(int width, int height) {
        byte[] bytes = png(4, 4);
        writeInt(bytes, 16, width);
        writeInt(bytes, 20, height);
        return bytes;
    }

    private static void writeInt(byte[] target, int offset, int value) {
        target[offset] = (byte) (value >>> 24);
        target[offset + 1] = (byte) (value >>> 16);
        target[offset + 2] = (byte) (value >>> 8);
        target[offset + 3] = (byte) value;
    }

    private static BufferedImage solid(int width, int height, int type, Color color) {
        BufferedImage image = new BufferedImage(width, height, type);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }

    private static byte[] write(BufferedImage image, String format) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, format, out)) {
                throw new IllegalStateException("Format indisponible : " + format);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
