package be.milan.coindetect.helper.circleDetection;

import be.milan.coindetect.helper.RasterCalibration;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

public class HoughCircleDetection implements ICoinDetectionStrategy {

    // Smallest euro coin: €0.01
    private static final double MIN_DIAMETER_MM = 16.3;

    // Largest euro coin: €2.00
    private static final double MAX_DIAMETER_MM = 25.8;

    // Hough parameters
    private static final double DP = 1.2;
    private static final double PARAM1 = 100;
    private static final double PARAM2 = 20;

    @Override
    public Detection getDetection(
            Mat coinMask,
            RasterCalibration.Result calibration) {

        if (coinMask == null || coinMask.empty()) {
            throw new IllegalArgumentException(
                    "Geen geldig muntmasker."
            );
        }

        if (calibration == null) {
            throw new IllegalArgumentException(
                    "Geen rasterkalibratie beschikbaar."
            );
        }

        Mat blurred = new Mat();
        Mat circles = new Mat();

        try {

            // 1. Eerste lokale kalibratie.
            double initialY = coinMask.rows() / 2.0;

            double pixelsPerMm =
                    getValidPixelsPerMm(calibration, initialY);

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

            // 3. Afbeelding vervagen.
            Imgproc.GaussianBlur(
                    coinMask,
                    blurred,
                    new Size(9, 9),
                    2,
                    2
            );

            // 4. Eerste Hough-detectie.
            Detection detection = detectCircles(
                    blurred,
                    circles,
                    minRadius,
                    maxRadius,
                    maxDiameterPixels
            );

            if (detection == null) {
                throw new IllegalArgumentException(
                        "Geen muntcirkel gevonden met Hough."
                );
            }

            // 5. Lokale kalibratie op gevonden muntpositie.
            double localPixelsPerMm =
                    getValidPixelsPerMm(
                            calibration,
                            detection.center.y
                    );

            // 6. Parameters opnieuw berekenen op basis van
            //    de lokale kalibratie.
            double localMinDiameter =
                    MIN_DIAMETER_MM * localPixelsPerMm;

            double localMaxDiameter =
                    MAX_DIAMETER_MM * localPixelsPerMm;

            int localMinRadius =
                    (int) Math.floor(localMinDiameter / 2.0);

            int localMaxRadius =
                    (int) Math.ceil(localMaxDiameter / 2.0);

            // 7. Opnieuw detecteren met de lokale parameters.
            circles.release();

            detection = detectCircles(
                    blurred,
                    circles,
                    localMinRadius,
                    localMaxRadius,
                    localMaxDiameter
            );

            if (detection == null) {
                throw new IllegalArgumentException(
                        "Geen muntcirkel gevonden met lokale kalibratie."
                );
            }

            return detection;

        } finally {
            blurred.release();
            circles.release();
        }
    }

    private Detection detectCircles(
            Mat image,
            Mat circles,
            int minRadius,
            int maxRadius,
            double maxDiameterPixels) {

        if (minRadius <= 0 || maxRadius < minRadius) {
            return null;
        }

        // MinDist = maximale diameter / 3.
        double minDist = Math.max(
                1.0,
                maxDiameterPixels / 3.0
        );

        Imgproc.HoughCircles(
                image,
                circles,
                Imgproc.HOUGH_GRADIENT,
                DP,
                minDist,
                PARAM1,
                PARAM2,
                minRadius,
                maxRadius
        );

        if (circles.empty() || circles.cols() == 0) {
            return null;
        }

        // 8. Beste cirkel selecteren.
        Detection bestDetection = null;
        double largestRadius = 0;

        for (int i = 0; i < circles.cols(); i++) {

            double[] circle = circles.get(0, i);

            if (circle == null || circle.length < 3) {
                continue;
            }

            Point center = new Point(
                    circle[0],
                    circle[1]
            );

            double radius = circle[2];

            if (radius > largestRadius) {

                largestRadius = radius;

                bestDetection = new Detection(
                        center,
                        radius
                );
            }
        }

        return bestDetection;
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