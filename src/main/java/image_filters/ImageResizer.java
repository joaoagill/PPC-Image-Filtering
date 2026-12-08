
package image_filters;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

public class ImageResizer {

    public static void main(String[] args)
            throws IOException {

        // Original 4096x4096 image
        BufferedImage original = ImageIO.read(
            new File("src/main/resources/images/square_ollie_4096.png")
        );

        if (original == null) {
            throw new IOException("Cannot read image");
        }

        if (original.getWidth() != 4096 ||
            original.getHeight() != 4096) {
            throw new IOException(
                "Expected a 4096x4096 image"
            );
        }

        File outputDir = new File(
            "src/main/resources/images"
        );
        outputDir.mkdirs();

        int[] sizes = {1024, 2048, 4096};

        for (int size : sizes) {

            BufferedImage resized = new BufferedImage(
                size,
                size,
                BufferedImage.TYPE_INT_RGB
            );

            Graphics2D g = resized.createGraphics();

            try {
                g.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
                );

                g.drawImage(
                    original,
                    0, 0,
                    size, size,
                    null
                );
            } finally {
                g.dispose();
            }

            File output = new File(
                outputDir,
                "alternative_" + size + ".png"
            );

            ImageIO.write(resized, "png", output);

            System.out.println(
                "Created: " + output.getPath()
            );
        }
    }
}
