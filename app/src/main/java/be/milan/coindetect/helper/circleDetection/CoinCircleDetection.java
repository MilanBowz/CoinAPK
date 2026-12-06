package be.milan.coindetect.helper.circleDetection;

import be.milan.coindetect.helper.RasterCalibration;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

public class CoinCircleDetection implements ICoinDetectionStrategy{
    private static final double MIN_DIAMETER_MM = 16.3;
    private static final double MAX_DIAMETER_MM = 25.8;
    @Override
    public ICoinDetectionStrategy.Detection getDetection(
            Mat image,
            RasterCalibration.Result calibration) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException("Geen geldige afbeelding.");
        }

        if (calibration == null) {
            throw new IllegalArgumentException("Geen rasterkalibratie.");
        }

        Mat gray = new Mat();
        Mat blurred = new Mat();
        Mat edges = new Mat();
        Mat circles = new Mat();

        try {
            // 1. Grijswaarden
            Imgproc.cvtColor(image, gray, Imgproc.COLOR_BGR2GRAY);

            // 2. Ruis verminderen
            Imgproc.GaussianBlur(
                    gray, blurred, new Size(7, 7), 2
            );

            // 3. Muntgrenzen versterken
            Imgproc.Canny(blurred, edges, 40, 120);

            double initialPpm =
                    calibration.getLocalPixelsPerMm(image.rows() / 2.0);

            int minRadius = (int) Math.floor(
                    MIN_DIAMETER_MM * initialPpm / 2.0
            );

            int maxRadius = (int) Math.ceil(
                    MAX_DIAMETER_MM * initialPpm / 2.0
            );

            Imgproc.HoughCircles(
                    blurred,
                    circles,
                    Imgproc.HOUGH_GRADIENT,
                    1.2,
                    Math.max(1, MAX_DIAMETER_MM * initialPpm / 3.0),
                    100,
                    25,
                    minRadius,
                    maxRadius
            );

            if (circles.empty()) {
                throw new IllegalArgumentException(
                        "Geen volledige muntcirkel gevonden."
                );
            }

            ICoinDetectionStrategy.Detection best = null;
            double largestRadius = 0;

            for (int i = 0; i < circles.cols(); i++) {
                double[] c = circles.get(0, i);

                if (c == null || c.length < 3) {
                    continue;
                }

                Point center = new Point(c[0], c[1]);
                double radius = c[2];

                if (radius > largestRadius) {
                    largestRadius = radius;
                    best = new ICoinDetectionStrategy.Detection(
                            center, radius
                    );
                }
            }

            if (best == null) {
                throw new IllegalArgumentException(
                        "Geen geldige muntcirkel gevonden."
                );
            }

            return best;

        } finally {
            gray.release();
            blurred.release();
            edges.release();
            circles.release();
        }
    }
}
