package image_filters;
import java.awt.image.BufferedImage;

public class sobel_filter {
    
private static final int[][] KERNELX = {
    {-1, 0, 1},
    {-2, 0, 2},
    {-1, 0, 1}
};

private static final int[][] KERNELY = {
    {-1, -2, -1},
    {0, 0, 0},
    {1, 2, 1}
};


public static void sobel_rows(BufferedImage image, BufferedImage result, int startRow, int endRow, int step){

    int width = image.getWidth();
    int height = image.getHeight();

    for (int y = startRow; y < endRow; y += step) {
        for (int x = 0; x < width; x++) { 
            int gx = 0;
            int gy = 0;
            for (int a = -1; a < 2 ; a++) { 
                for (int b = -1; b < 2; b++) {
                    int nx = x + a;
                    int ny = y + b;
                    if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                        int pixel = image.getRGB(nx, ny);
                        int gray = (pixel >> 16) & 0xFF;
                        gx += gray * KERNELX[b + 1][a + 1];
                        gy += gray * KERNELY[b + 1][a + 1];


                    }

                }
            }


            int G = Math.min(255, (int)Math.sqrt(gx*gx + gy*gy));
            int edgePixel = (G << 16) | (G << 8) | G;
            result.setRGB(x, y, edgePixel);

        }

    }



}

public static BufferedImage sobel_sequential(BufferedImage image, BufferedImage grayImage, BufferedImage result) {


    BufferedImage gray_image = grayscale_filter.grayscale_sequential(image, grayImage);

    int height = image.getHeight();

    sobel_rows(gray_image, result, 0, height, 1);

    return result;
}


public static BufferedImage sobel_parallel(BufferedImage image, BufferedImage grayImage, BufferedImage result, int nThreads, String strategy) throws InterruptedException {

    if (nThreads <= 0) {
        throw new IllegalArgumentException("nThreads must be positive");
    }


    BufferedImage gray_image = grayscale_filter.grayscale_parallel(image, grayImage, nThreads, strategy);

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
            sobel_rows(gray_image, result, startRow, endRow, step);
        });

        threads[t].start();

    }
    
    
    for (Thread thread : threads) {
        thread.join();
    }
    return result;

}




}
