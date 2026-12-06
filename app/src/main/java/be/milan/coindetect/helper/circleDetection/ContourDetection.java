package be.milan.coindetect.helper.circleDetection;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;

import be.milan.coindetect.helper.RasterCalibration;

public class ContourDetection implements ICoinDetectionStrategy {

    private static final double MIN_CONTOUR_AREA = 100.0;

    @Override
    public Detection getDetection(Mat coinMask, RasterCalibration.Result calibration) {

        if (coinMask == null || coinMask.empty()) {
            throw new IllegalArgumentException(
                    "Geen geldige afbeelding."
            );
        }

        Mat hierarchy = new Mat();
        List<MatOfPoint> contours = new ArrayList<>();
        MatOfPoint2f contour2f = null;

        try {

            // 1. Contouren zoeken
            Imgproc.findContours(
                    coinMask,
                    contours,
                    hierarchy,
                    Imgproc.RETR_EXTERNAL,
                    Imgproc.CHAIN_APPROX_SIMPLE
            );

            if (contours.isEmpty()) {
                throw new IllegalArgumentException(
                        "Geen muntcontour gevonden."
                );
            }

            // 2. Grootste contour selecteren
            MatOfPoint bestContour = null;
            double largestArea = MIN_CONTOUR_AREA;

            for (MatOfPoint contour : contours) {

                double area = Imgproc.contourArea(contour);

                if (area > largestArea) {
                    largestArea = area;
                    bestContour = contour;
                }
            }

            if (bestContour == null) {
                throw new IllegalArgumentException(
                        "Geen geschikte muntcontour gevonden."
                );
            }

            // 3. Contour omzetten naar MatOfPoint2f
            contour2f = new MatOfPoint2f(
                    bestContour.toArray()
            );

            // 4. Minimale omhullende cirkel bepalen
            Point center = new Point();
            float[] radiusArray = new float[1];

            Imgproc.minEnclosingCircle(
                    contour2f,
                    center,
                    radiusArray
            );

            double radius = radiusArray[0];

            // 5. Resultaat teruggeven
            return new Detection(center, radius);

        } finally {

            hierarchy.release();

            if (contour2f != null) {
                contour2f.release();
            }

            for (MatOfPoint contour : contours) {
                contour.release();
            }
        }
    }
}