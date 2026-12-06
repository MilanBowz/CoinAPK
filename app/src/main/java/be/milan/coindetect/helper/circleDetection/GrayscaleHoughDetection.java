
package be.milan.coindetect.helper.circleDetection;

import be.milan.coindetect.helper.RasterCalibration;

import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.imgproc.Imgproc;

public class GrayscaleHoughDetection implements ICoinDetectionStrategy {
    // Smallest euro coin: €0.01
    private static final double MIN_DIAMETER_MM = 15;

    // Largest euro coin: €2.00
    private static final double MAX_DIAMETER_MM = 27;
    private final double dp;
    private final double minDist;
    private final double param1;
    private final double param2;

    public GrayscaleHoughDetection() {
        this(
                1.2,
                100,
                100,
                35,
                0,
                0
        );
    }

    public GrayscaleHoughDetection(
            double dp,
            double minDist,
            double param1,
            double param2,
            int minRadius,
            int maxRadius) {

        if (dp <= 0 || minDist <= 0 ||
                param1 <= 0 || param2 <= 0 ||
                minRadius < 0 ||
                maxRadius < 0 ||
                (maxRadius > 0 && maxRadius < minRadius)) {

            throw new IllegalArgumentException(
                    "Ongeldige HoughCircles-parameters."
            );
        }

        this.dp = dp;
        this.minDist = minDist;
        this.param1 = param1;
        this.param2 = param2;
    }

    @Override
    public Detection getDetection(
            Mat image,
            RasterCalibration.Result calibration) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException(
                    "Geen geldige afbeelding."
            );
        }

        Mat gray = new Mat();
        Mat circles = new Mat();

        try {
            // Zorg ervoor dat de afbeelding grayscale is.
            if (image.channels() == 1) {
                image.copyTo(gray);
            } else if (image.channels() == 3) {
                Imgproc.cvtColor(
                        image,
                        gray,
                        Imgproc.COLOR_BGR2GRAY
                );
            } else if (image.channels() == 4) {
                Imgproc.cvtColor(
                        image,
                        gray,
                        Imgproc.COLOR_BGRA2GRAY
                );
            } else {
                throw new IllegalArgumentException(
                        "Ongeldig aantal afbeeldingskanalen."
                );
            }
            // 1. Eerste lokale kalibratie.
            double initialY = image.rows() / 2.0;
            double pixelsPerMm = getValidPixelsPerMm(calibration, initialY);
            // 2. Automatische minimale en maximale diameter.
            double minDiameterPixels =
                    MIN_DIAMETER_MM * pixelsPerMm;
            double maxDiameterPixels =
                    MAX_DIAMETER_MM * pixelsPerMm;
            // HoughCircles werkt met radius, niet diameter.
            int minRadius =
                    (int) Math.floor(minDiameterPixels / 2.0);

            int maxRadius =
                    (int) Math.ceil(maxDiameterPixels / 2.0);

            // Cirkel detecteren.
            Imgproc.HoughCircles(
                    gray,
                    circles,
                    Imgproc.HOUGH_GRADIENT,
                    dp,
                    minDist,
                    param1,
                    param2,
                    minRadius,
                    maxRadius
            );

            if (circles.empty()) {
                throw new IllegalStateException(
                        "Geen munt gevonden."
                );
            }

            // Grootste gedetecteerde cirkel selecteren.
            Point bestCenter = null;
            double bestRadius = 0;

            for (int i = 0; i < circles.cols(); i++) {

                double[] circle = circles.get(0, i);

                double radius = circle[2];

                if (radius > bestRadius) {

                    bestRadius = radius;

                    bestCenter = new Point(
                            circle[0],
                            circle[1]
                    );
                }
            }

            return new Detection(
                    bestCenter,
                    bestRadius
            );

        } finally {
            gray.release();
            circles.release();
        }
    }
    private double getValidPixelsPerMm(
            RasterCalibration.Result calibration,
            double y) {

        double pixelsPerMm =
                calibration.getLocalPixelsPerMm(y);

        if (pixelsPerMm <= 0 ||
                Double.isNaN(pixelsPerMm) ||
                Double.isInfinite(pixelsPerMm)) {

            throw new IllegalArgumentException(
                    "Ongeldige lokale rasterkalibratie."
            );
        }

        return pixelsPerMm;
    }
}
