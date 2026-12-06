
package be.milan.coindetect.helper.coinSegmentation;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

public class AdaptiveThresholdCoinSegmentation
        implements ICoinSegmentationStrategy {

    @Override
    public Mat segmentCoin(Mat image) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException(
                    "Geen geldige afbeelding voor segmentatie."
            );
        }

        Mat gray = new Mat();
        Mat blurred = new Mat();
        Mat coinMask = new Mat();
        Mat kernel = null;

        try {

            // 1. Omzetten naar grijswaarden
            Imgproc.cvtColor(
                    image,
                    gray,
                    Imgproc.COLOR_BGR2GRAY
            );

            // 2. Ruis verminderen
            Imgproc.GaussianBlur(
                    gray,
                    blurred,
                    new Size(5, 5),
                    0
            );

            // 3. Adaptive thresholding
            Imgproc.adaptiveThreshold(
                    blurred,
                    coinMask,
                    255,
                    Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                    Imgproc.THRESH_BINARY_INV,
                    31,
                    7
            );

            // 4. Morfologische kernel
            kernel = Imgproc.getStructuringElement(
                    Imgproc.MORPH_ELLIPSE,
                    new Size(5, 5)
            );

            // 5. Kleine ruis verwijderen
            Imgproc.morphologyEx(
                    coinMask,
                    coinMask,
                    Imgproc.MORPH_OPEN,
                    kernel,
                    new Point(-1, -1),
                    1
            );

            // 6. Gaten en onderbrekingen sluiten
            Imgproc.morphologyEx(
                    coinMask,
                    coinMask,
                    Imgproc.MORPH_CLOSE,
                    kernel,
                    new Point(-1, -1),
                    2
            );

            return coinMask;

        } catch (Exception e) {
            coinMask.release();
            throw e;

        } finally {
            gray.release();
            blurred.release();

            if (kernel != null) {
                kernel.release();
            }
        }
    }
}
