package be.milan.coindetect.helper.coinSegmentation;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

public class HSVCoinSegmentation implements ICoinSegmentationStrategy {

    @Override
    public Mat segmentCoin(Mat image) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException(
                    "Geen geldige afbeelding voor segmentatie."
            );
        }

        Mat hsv = new Mat();
        Mat coinMask = new Mat();

        Mat kernel = null;

        try {

            // 1. Omzetten naar HSV
            Imgproc.cvtColor(
                    image,
                    hsv,
                    Imgproc.COLOR_BGR2HSV
            );

            // 2. HSV-segmentatie
            Core.inRange(
                    hsv,
                    new Scalar(0, 87, 40),
                    new Scalar(38, 255, 255),
                    coinMask
            );

            // 3. Morfologische kernel
            kernel = Imgproc.getStructuringElement(
                    Imgproc.MORPH_ELLIPSE,
                    new Size(3, 3)
            );

            // 4. Opening
            Imgproc.morphologyEx(
                    coinMask,
                    coinMask,
                    Imgproc.MORPH_OPEN,
                    kernel,
                    new Point(-1, -1),
                    4
            );

            // 5. Closing
            Imgproc.morphologyEx(
                    coinMask,
                    coinMask,
                    Imgproc.MORPH_CLOSE,
                    kernel,
                    new Point(-1, -1),
                    5
            );

            return coinMask;

        } catch (Exception e) {

            coinMask.release();
            throw e;

        } finally {

            hsv.release();

            if (kernel != null) {
                kernel.release();
            }
        }
    }
}