
package image_filters;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
@Threads(1)
public class GaussianBenchmark {

    private BufferedImage image;
    private BufferedImage outputImage;

    @Param({"original", "alternative"})
    public String imageContent;

    @Param({"BLOCK", "CYCLIC"})
    public String strategy;

    @Param({"1024", "2048", "4096"})
    public int imageSize;

    @Param({"2", "4", "6", "8", "12"})
    public int nThreads;


    @Setup(Level.Trial)
    public void setup() throws IOException {


        String path;

        if (imageContent.equals("original")) {
            path = "/images/image_" + imageSize + ".png";
        } else {
            path = "/images/alternative_" + imageSize + ".png";
        }

        try (InputStream stream =
                getClass().getResourceAsStream(path)) {

            if (stream == null) {
                throw new IOException("Image not found: " + path);
            }

            image = ImageIO.read(stream);

            if (image == null) {
                throw new IOException("Invalid image: " + path);
            }
        }

        if (image.getWidth() != imageSize ||
            image.getHeight() != imageSize) {

            throw new IllegalArgumentException(
                "Incorrect image dimensions: " + path
            );
        }

        System.out.println("Image: " + path);
        System.out.println("Image type: " + image.getType()); 

        outputImage = new BufferedImage(
            image.getWidth(),
            image.getHeight(),
            BufferedImage.TYPE_INT_RGB
        );


    }


    @Benchmark
    public void sequential(Blackhole bh) {
        bh.consume(
            gaussian_blur_filter.gaussianblur_sequential(image, outputImage)
        );
    }

    @Benchmark
    public void parallel(Blackhole bh)
            throws InterruptedException {
        bh.consume(
            gaussian_blur_filter.gaussianblur_parallel(
                image, outputImage, nThreads, strategy
            )
        );
    }
}
