
package be.milan.coindetect.helper.circleDetection;

import be.milan.coindetect.helper.RasterCalibration;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;

public class GrayscaleContourDetection
        implements ICoinDetectionStrategy {
    private static final double MIN_DIAMETER_MM = 15.0;
    private static final double MAX_DIAMETER_MM = 27.0;
    private final double cannyThreshold1;
    private final double cannyThreshold2;
    private final double minCircularity;
    private final double minContourArea;

    public GrayscaleContourDetection() {
        this(50, 150, 0.75, 100);
    }

    public GrayscaleContourDetection(
            double cannyThreshold1,
            double cannyThreshold2,
            double minCircularity,
            double minContourArea) {

        this.cannyThreshold1 = cannyThreshold1;
        this.cannyThreshold2 = cannyThreshold2;
        this.minCircularity = minCircularity;
        this.minContourArea = minContourArea;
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

        Mat gray = new Mat();
        Mat blurred = new Mat();
        Mat edges = new Mat();

        List<MatOfPoint> contours = new ArrayList<>();

        try {
            // 1. Grayscale voorbereiden.
            if (image.channels() == 1) {
                image.copyTo(gray);
            } else if (image.channels() == 3) {
                Imgproc.cvtColor(
                        image, gray, Imgproc.COLOR_BGR2GRAY
                );
            } else if (image.channels() == 4) {
                Imgproc.cvtColor(
                        image, gray, Imgproc.COLOR_BGRA2GRAY
                );
            } else {
                throw new IllegalArgumentException(
                        "Ongeldig aantal kanalen."
                );
            }

            // 2. Ruis verminderen.
            Imgproc.GaussianBlur(
                    gray,
                    blurred,
                    new Size(5, 5),
                    1.5
            );

            // 3. Randen detecteren.
            Imgproc.Canny(
                    blurred,
                    edges,
                    cannyThreshold1,
                    cannyThreshold2
            );

            // 4. Contouren zoeken.
            Mat hierarchy = new Mat();

            try {
                Imgproc.findContours(
                        edges,
                        contours,
                        hierarchy,
                        Imgproc.RETR_LIST,
                        Imgproc.CHAIN_APPROX_SIMPLE
                );
            } finally {
                hierarchy.release();
            }

            // 5. Lokale rasterkalibratie.
            double pixelsPerMm =
                    calibration.getLocalPixelsPerMm(
                            image.rows() / 2.0
                    );

            if (pixelsPerMm <= 0 ||
                    Double.isNaN(pixelsPerMm) ||
                    Double.isInfinite(pixelsPerMm)) {
                throw new IllegalArgumentException(
                        "Ongeldige rasterkalibratie."
                );
            }

            double minRadius =
                    MIN_DIAMETER_MM * pixelsPerMm / 2.0;

            double maxRadius =
                    MAX_DIAMETER_MM * pixelsPerMm / 2.0;

            // 6. Beste cirkel zoeken.
            Point bestCenter = null;
            double bestRadius = 0;
            double bestScore = -1;

            for (MatOfPoint contour : contours) {

                double area = Imgproc.contourArea(contour);

                if (area < minContourArea) {
                    continue;
                }

                MatOfPoint2f contour2f =
                        new MatOfPoint2f(contour.toArray());

                try {
                    // Cirkel rond de contour bepalen.
                    Point center = new Point();
                    float[] radiusArray = new float[1];

                    Imgproc.minEnclosingCircle(
                            contour2f,
                            center,
                            radiusArray
                    );

                    double radius = radiusArray[0];

                    if (radius < minRadius ||
                            radius > maxRadius) {
                        continue;
                    }

                    // 7. Circulariteit berekenen.
                    double perimeter =
                            Imgproc.arcLength(contour2f, true);

                    if (perimeter <= 0) {
                        continue;
                    }

                    double circularity =
                            4.0 * Math.PI * area /
                                    (perimeter * perimeter);

                    if (circularity < minCircularity) {
                        continue;
                    }

                    // 8. Beste kandidaat selecteren.
                    if (circularity > bestScore) {
                        bestScore = circularity;
                        bestCenter = center;
                        bestRadius = radius;
                    }

                } finally {
                    contour2f.release();
                }
            }

            if (bestCenter == null) {
                throw new IllegalStateException(
                        "Geen geschikte munt gevonden."
                );
            }

            return new Detection(
                    bestCenter,
                    bestRadius
            );

        } finally {
            gray.release();
            blurred.release();
            edges.release();

            for (MatOfPoint contour : contours) {
                contour.release();
            }
        }
    }
}
