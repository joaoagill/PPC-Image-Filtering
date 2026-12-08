package image_filters;
import java.awt.image.BufferedImage;

public class gaussian_blur_filter {


private static final int[][] KERNEL = {
    {1, 2, 1},
    {2, 4, 2},
    {1, 2, 1}
};

public static void gaussianblur_rows(BufferedImage image, BufferedImage result, int startRow, int endRow, int step) {

    int width = image.getWidth();
    int height = image.getHeight();

    for (int y = startRow; y < endRow; y += step) {
        for (int x = 0; x < width; x++) { 
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            int totalWeight = 0;
            for (int a = -1; a < 2 ; a++) { 
                for (int b = -1; b < 2; b++) {
                    int nx = x + a;
                    int ny = y + b;
                    if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                        int pixel = image.getRGB(nx, ny);
                        int weight = KERNEL[b + 1][a + 1];
                        int R = (pixel >> 16) & 0xFF;
                        int G = (pixel >> 8) & 0xFF;
                        int B = pixel & 0xFF;
                        sumR += R * weight;
                        sumG += G * weight;
                        sumB += B * weight;
                        totalWeight += weight;

                    }

                }
            }

            int blurredR = sumR / totalWeight;
            int blurredG = sumG / totalWeight;
            int blurredB = sumB / totalWeight;

            int blurred = (blurredR << 16) | (blurredG << 8) | blurredB;

            result.setRGB(x, y, blurred);
        }

    }

}
   
public static BufferedImage gaussianblur_sequential(BufferedImage image, BufferedImage result){

    int height = image.getHeight();

    gaussianblur_rows(image, result, 0, height, 1);

    return result;

}

public static BufferedImage gaussianblur_parallel(BufferedImage image, BufferedImage result, int nThreads, String strategy)throws InterruptedException{

    if (nThreads <= 0) {
        throw new IllegalArgumentException("nThreads must be positive");
    }

    int height = image.getHeight();


    Thread[] threads = new Thread[nThreads];

    for(int t = 0; t < nThreads; t++){
        int startRow;
        int endRow;
        int step;

        switch (strategy) {

            case "BLOCK":
                startRow = t * height / nThreads;
                endRow = (t + 1) * height / nThreads;
                step = 1;
                break;

            case "CYCLIC":
                startRow = t;
                endRow = height;
                step = nThreads;
                break;

            default:
                throw new IllegalArgumentException(
                    "Unknown partition strategy"
                );
        }

        threads[t] = new Thread(() -> {
            gaussianblur_rows(image, result, startRow, endRow, step);
        });

        threads[t].start();

    }
    
    
    for (Thread thread : threads) {
        thread.join();
    }
    return result;



}


}
