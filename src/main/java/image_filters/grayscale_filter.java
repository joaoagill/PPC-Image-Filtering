package image_filters;
import java.awt.image.BufferedImage;


public class grayscale_filter {


public static BufferedImage grayscale(BufferedImage image){

    int width = image.getWidth();
    int height = image.getHeight();

    BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < height; y++) {
        for (int x = 0; x < width; x++) {

            int pixel = image.getRGB(x, y); // corre cada pixel da imagem 

            int R = (pixel >> 16) & 0xFF;
            int G = (pixel >> 8) & 0xFF;
            int B = pixel & 0xFF;

            int gray = (int) (0.299*R + 0.587*G + 0.114*B);

            // INT_RGB doesnt support transparency so the value will always be 255
            int gray_pixel = (gray << 16) | (gray << 8) | gray;

            result.setRGB(x, y, gray_pixel);


        }
    }

    return result;

}


public static void grayscale_rows(BufferedImage image, BufferedImage result, int startRow, int endRow, int step) {

    int width = image.getWidth();

    for (int y = startRow; y < endRow; y += step) {
        for (int x = 0; x < width; x++) {

            int pixel = image.getRGB(x, y);

            int R = (pixel >> 16) & 0xFF;
            int G = (pixel >> 8) & 0xFF;
            int B = pixel & 0xFF;

            int gray = (int) (0.299 * R + 0.587 * G + 0.114 * B);

            int grayPixel = (gray << 16) | (gray << 8) | gray;

            result.setRGB(x, y, grayPixel);
        }
    }
}


public static BufferedImage grayscale_sequential(BufferedImage image, BufferedImage result) {

    int height = image.getHeight();


    grayscale_rows(image, result, 0, height, 1);

    return result;
}




public static BufferedImage grayscale_parallel(BufferedImage image, BufferedImage result, int nThreads, String strategy)throws InterruptedException{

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
            grayscale_rows(image, result, startRow, endRow, step);
        });

        threads[t].start();

    }
    
    
    for (Thread thread : threads) {
        thread.join();
    }
    return result;

}




}
