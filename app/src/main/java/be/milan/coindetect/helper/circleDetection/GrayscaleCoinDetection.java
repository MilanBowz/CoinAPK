package be.milan.coindetect.helper.circleDetection;

import be.milan.coindetect.helper.RasterCalibration;

import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.imgproc.Imgproc;

public class GrayscaleCoinDetection implements ICoinDetectionStrategy {

    private static final double MIN_DIAMETER_MM = 15.0;
    private static final double MAX_DIAMETER_MM = 27.0;

    private final double dp;
    private final double minDistMm;
    private final double param1;
    private final double param2;

    public GrayscaleCoinDetection() {
        this(
                1.0,
                15.0,
                100, // Param1: Lager = gevoeliger voor minder duidelijke randen
                55 // Param2: Lager = zwakkere/onvolledige cirkelranden kunnen ook gedetecteerd worden
        );
    }

    public GrayscaleCoinDetection(
            double dp,
            double minDistMm,
            double param1,
            double param2) {

        if (dp <= 0 ||
                minDistMm <= 0 ||
                param1 <= 0 ||
                param2 <= 0) {

            throw new IllegalArgumentException(
                    "Ongeldige HoughCircles parameters."
            );
        }

        this.dp = dp;
        this.minDistMm = minDistMm;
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

        if (calibration == null) {
            throw new IllegalArgumentException(
                    "Geen rasterkalibratie beschikbaar."
            );
        }

        Mat circles = new Mat();

        try {

            // 1. Lokale rasterkalibratie.
            double initialY = image.rows() / 2.0;

            double pixelsPerMm =
                    getValidPixelsPerMm(
                            calibration,
                            initialY
                    );

            // 2. Minimale en maximale straal berekenen.
            int minRadius = (int) Math.floor(
                    MIN_DIAMETER_MM * pixelsPerMm / 2.0
            );

            int maxRadius = (int) Math.ceil(
                    MAX_DIAMETER_MM * pixelsPerMm / 2.0
            );

            // 3. Minimale afstand tussen cirkels.
            double minDist = minDistMm * pixelsPerMm;

            // 4. Hough Circle Detection.
            Imgproc.HoughCircles(
                    image,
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

            // 5. Eerste gevonden cirkel selecteren.
            double[] circle = circles.get(0, 0);

            Point center = new Point(
                    circle[0],
                    circle[1]
            );

            double radius = circle[2];

            return new Detection(
                    center,
                    radius
            );

        } finally {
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
