import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;

final class ImageUtils {
    private ImageUtils() {
    }

    static ImageIcon loadIcon(Class<?> resourceOwner, String resourcePath,
                              int maxWidth, int maxHeight, String errorMessage) {
        try {
            BufferedImage image = ImageIO.read(resourceOwner.getResource(resourcePath));
            int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if ((image.getRGB(x, y) >>> 24) > 32) {
                        left = Math.min(left, x);
                        top = Math.min(top, y);
                        right = Math.max(right, x);
                        bottom = Math.max(bottom, y);
                    }
                }
            }
            if (right >= left && bottom >= top) {
                image = image.getSubimage(left, top, right - left + 1, bottom - top + 1);
            }
            double scale = Math.min((double) maxWidth / image.getWidth(),
                    (double) maxHeight / image.getHeight());
            return new ImageIcon(image.getScaledInstance(
                    Math.max(1, (int) Math.round(image.getWidth() * scale)),
                    Math.max(1, (int) Math.round(image.getHeight() * scale)), Image.SCALE_SMOOTH));
        } catch (IOException e) {
            throw new IllegalStateException(errorMessage, e);
        }
    }
}
