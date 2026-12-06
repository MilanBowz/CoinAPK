
package be.milan.coindetect.helper;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class RasterCalibration {

    public static class Result {
        public Mat rectifiedImage;
        public Mat rasterMask;

        public double[] horizontalLines;
        public double[] distances;

        public double rotationAngle;
        public double medianSpacing;

        private double slope;
        private double intercept;
        private double gridSpacingMm;
        public double[] allDetectedLines;

        /**
         * Bereken de lokale pixels per mm op een bepaalde y-positie.
         * Equivalent aan Python:
         *
         * spacing = np.polyval(coefficients, y)
         * return spacing / grid_spacing_mm
         */
        public double getLocalPixelsPerMm(double y) {

            double spacing = slope * y + intercept;

            if (spacing <= 0 ||
                    Double.isNaN(spacing) ||
                    Double.isInfinite(spacing)) {

                throw new IllegalArgumentException(
                        "Invalid raster spacing."
                );
            }

            return spacing / gridSpacingMm;
        }
    }

    /**
     * Rasterdetectie die dezelfde stappen uitvoert als de Python-versie.
     */
    public static Result detectRaster(
            Mat image,
            double gridSpacingMm,
            double topRegion,
            double minLineCoverage,
            double minLineSeparation,
            double scale
    ) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException(
                    "Geen geldige afbeelding."
            );
        }

        if (gridSpacingMm <= 0) {
            throw new IllegalArgumentException(
                    "Grid spacing moet groter zijn dan nul."
            );
        }

        if (topRegion <= 0 || topRegion > 1) {
            throw new IllegalArgumentException(
                    "Top region moet tussen 0 en 1 liggen."
            );
        }

        if (scale <= 0 || scale > 1) {
            throw new IllegalArgumentException(
                    "Scale moet groter zijn dan 0 en maximaal 1."
            );
        }

        final int height = image.rows();
        final int width = image.cols();

        Mat gray = new Mat();
        Mat initialMask = new Mat();
        Mat smallMask = new Mat();
        Mat lines = new Mat();

        Mat rotationMatrix = new Mat();
        Mat rectified = new Mat();

        Mat roi = new Mat();
        Mat hsv = new Mat();
        Mat blackMask = new Mat();

        Mat kernel = Imgproc.getStructuringElement(
                Imgproc.MORPH_RECT,
                new Size(2, 2)
        );

        Mat houghMask = null;
        Mat tempRotation = null;

        try {

            // ==========================================
            // 1. INITIAL GRAYSCALE AND THRESHOLD
            // ==========================================

            Imgproc.cvtColor(
                    image,
                    gray,
                    Imgproc.COLOR_BGR2GRAY
            );

            Imgproc.threshold(
                    gray,
                    initialMask,
                    0,
                    255,
                    Imgproc.THRESH_BINARY_INV
                            + Imgproc.THRESH_OTSU
            );

            // ==========================================
            // 2. DETECT ROTATION USING HOUGH TRANSFORM
            // ==========================================

            int topHeight = (int) (height * topRegion);

            if (topHeight <= 0) {
                throw new IllegalArgumentException(
                        "Ongeldige bovenste regio."
                );
            }

            houghMask = initialMask.submat(
                    0,
                    topHeight,
                    0,
                    width
            );

            Imgproc.resize(
                    houghMask,
                    smallMask,
                    new Size(),
                    scale,
                    scale,
                    Imgproc.INTER_AREA
            );

            int smallWidth = smallMask.cols();

            Imgproc.HoughLinesP(
                    smallMask,
                    lines,
                    1,
                    Math.PI / 180.0,
                    50,
                    Math.max(
                            15,
                            (int) (smallWidth * 0.15)
                    ),
                    Math.max(
                            5,
                            (int) (smallWidth * 0.03)
                    )
            );

            if (lines.empty()) {
                throw new IllegalArgumentException(
                        "Could not detect raster line angles."
                );
            }

            // ==========================================
            // 3. WEIGHTED MEDIAN ANGLE
            // ==========================================

            List<double[]> angleWeights = new ArrayList<>();

            for (int i = 0; i < lines.rows(); i++) {

                double[] line = lines.get(i, 0);

                double x1 = line[0];
                double y1 = line[1];
                double x2 = line[2];
                double y2 = line[3];

                double dx = x2 - x1;
                double dy = y2 - y1;

                if (dx == 0) {
                    continue;
                }

                double angle = Math.toDegrees(
                        Math.atan2(dy, dx)
                );

                double length = Math.hypot(dx, dy);

                if (Math.abs(angle) <= 20) {

                    angleWeights.add(
                            new double[]{
                                    angle,
                                    length
                            }
                    );
                }
            }

            if (angleWeights.isEmpty()) {
                throw new IllegalArgumentException(
                        "No approximately horizontal raster lines found."
                );
            }

            // Sort angles ascending.
            angleWeights.sort(
                    Comparator.comparingDouble(
                            a -> a[0]
                    )
            );

            // Calculate total weight.
            double totalWeight = 0;

            for (double[] item : angleWeights) {
                totalWeight += item[1];
            }

            // Weighted median.
            double cumulativeWeight = 0;
            double rotationAngle = 0;

            for (double[] item : angleWeights) {

                cumulativeWeight += item[1];

                if (cumulativeWeight >= totalWeight / 2.0) {

                    rotationAngle = item[0];
                    break;
                }
            }

            // ==========================================
            // 4. ROTATE IMAGE
            // ==========================================

            // Python:
            // center = (width // 2, height // 2)

            tempRotation = Imgproc.getRotationMatrix2D(
                    new Point(width / 2, height / 2),
                    rotationAngle,
                    1.0
            );

            tempRotation.copyTo(rotationMatrix);

            tempRotation.release();
            tempRotation = null;

            Imgproc.warpAffine(
                    image,
                    rectified,
                    rotationMatrix,
                    new Size(width, height),
                    Imgproc.INTER_LINEAR,
                    Core.BORDER_CONSTANT,
                    new Scalar(255, 255, 255)
            );

            // ==========================================
            // 5. HSV BLACK MASK
            // ==========================================

            topHeight = (int) (height * topRegion);

            roi = rectified.submat(
                    0,
                    topHeight,
                    0,
                    width
            );

            Imgproc.cvtColor(
                    roi,
                    hsv,
                    Imgproc.COLOR_BGR2HSV
            );

            Core.inRange(
                    hsv,
                    new Scalar(0, 0, 0),
                    new Scalar(179, 255, 75),
                    blackMask
            );

            // ==========================================
            // 6. MORPHOLOGICAL OPENING
            // ==========================================
            Imgproc.morphologyEx(
                    blackMask,
                    blackMask,
                    Imgproc.MORPH_OPEN,
                    kernel
            );

            // ==========================================
            // 7. HORIZONTAL PROJECTION
            // ==========================================

            int[] projection = new int[topHeight];

            int maxProjection = 0;

            for (int y = 0; y < topHeight; y++) {

                Mat row = blackMask.row(y);

                try {
                    projection[y] = Core.countNonZero(row);
                } finally {
                    row.release();
                }

                maxProjection = Math.max(
                        maxProjection,
                        projection[y]
                );
            }

            // Same threshold as Python.
            double projectionThreshold = Math.max(
                    Math.max(
                            width * minLineCoverage,
                            maxProjection * 0.20
                    ),
                    1
            );

            List<Integer> activeRows = new ArrayList<>();

            for (int y = 0; y < topHeight; y++) {

                if (projection[y] >= projectionThreshold) {
                    activeRows.add(y);
                }
            }

            if (activeRows.isEmpty()) {
                throw new IllegalArgumentException(
                        "No raster pixels detected."
                );
            }

            // ==========================================
            // 8. GROUP ADJACENT ROWS
            // ==========================================

            List<Double> candidates = new ArrayList<>();

            double sum = activeRows.get(0);
            int count = 1;

            for (int i = 1; i < activeRows.size(); i++) {

                int current = activeRows.get(i);
                int previous = activeRows.get(i - 1);

                if (current - previous <= 3) {

                    sum += current;
                    count++;

                } else {

                    candidates.add(
                            sum / count
                    );

                    sum = current;
                    count = 1;
                }
            }

            candidates.add(sum / count);

            double[] allDetectedLines = new double[candidates.size()];

            for (int i = 0; i < candidates.size(); i++) {
                allDetectedLines[i] = candidates.get(i);
            }

            // ==========================================
            // 9. MERGE DETECTIONS
            // ==========================================

            List<Double> mergedLines = new ArrayList<>();

            for (double y : candidates) {

                if (
                        mergedLines.isEmpty()
                                || y - mergedLines.get(
                                mergedLines.size() - 1
                        ) >= minLineSeparation
                ) {

                    mergedLines.add(y);
                }
            }

            if (mergedLines.size() < 3) {

                throw new IllegalArgumentException(
                        "Only " + mergedLines.size()
                                + " raster lines detected."
                );
            }

            double[] horizontalLines = new double[
                    mergedLines.size()
                    ];

            for (int i = 0; i < mergedLines.size(); i++) {
                horizontalLines[i] = mergedLines.get(i);
            }

            // ==========================================
            // 10. CALCULATE RASTER DISTANCES
            // ==========================================

            double[] distances = new double[
                    horizontalLines.length - 1
                    ];

            double[] midpoints = new double[
                    distances.length
                    ];

            for (int i = 0; i < distances.length; i++) {

                distances[i] =
                        horizontalLines[i + 1]
                                - horizontalLines[i];

                midpoints[i] =
                        (
                                horizontalLines[i + 1]
                                        + horizontalLines[i]
                        ) / 2.0;
            }

            // Median distance.
            double[] sortedDistances = distances.clone();

            Arrays.sort(sortedDistances);

            int n = sortedDistances.length;

            double median;

            if (n % 2 == 0) {

                median = (
                        sortedDistances[n / 2 - 1]
                                + sortedDistances[n / 2]
                ) / 2.0;

            } else {

                median = sortedDistances[n / 2];
            }

            // ==========================================
            // 11. LINEAR REGRESSION
            // ==========================================

            double sumX = 0;
            double sumY = 0;
            double sumXY = 0;
            double sumXX = 0;

            int validCount = 0;

            for (int i = 0; i < distances.length; i++) {

                boolean valid =
                        distances[i] > median * 0.7
                                && distances[i] < median * 1.3;

                if (!valid) {
                    continue;
                }

                sumX += midpoints[i];
                sumY += distances[i];

                sumXY += midpoints[i] * distances[i];
                sumXX += midpoints[i] * midpoints[i];

                validCount++;
            }

            if (validCount < 2) {

                throw new IllegalArgumentException(
                        "Insufficient regular raster distances."
                );
            }

            double denominator =
                    validCount * sumXX - sumX * sumX;

            if (Math.abs(denominator) < 1e-10) {

                throw new IllegalArgumentException(
                        "Raster calibration failed."
                );
            }

            double slope =
                    (
                            validCount * sumXY
                                    - sumX * sumY
                    ) / denominator;

            double intercept =
                    (
                            sumY - slope * sumX
                    ) / validCount;

            // ==========================================
            // 12. RESULT
            // ==========================================

            Result result = new Result();

            result.rectifiedImage = rectified;
            result.rasterMask = blackMask;

            result.horizontalLines = horizontalLines;
            result.distances = distances;

            result.rotationAngle = rotationAngle;
            result.medianSpacing = median;

            result.slope = slope;
            result.intercept = intercept;
            result.gridSpacingMm = gridSpacingMm;
            result.allDetectedLines = allDetectedLines;

            // Transfer ownership to Result.
            rectified = null;
            blackMask = null;

            return result;

        } finally {

            gray.release();
            initialMask.release();
            smallMask.release();
            lines.release();

            rotationMatrix.release();

            if (tempRotation != null) {
                tempRotation.release();
            }

            if (houghMask != null) {
                houghMask.release();
            }

            if (rectified != null) {
                rectified.release();
            }

            if (blackMask != null) {
                blackMask.release();
            }

            roi.release();
            hsv.release();
            kernel.release();
        }
    }

}
