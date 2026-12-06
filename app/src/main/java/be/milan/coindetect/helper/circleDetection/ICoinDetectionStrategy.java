package be.milan.coindetect.helper.circleDetection;

import org.opencv.core.Mat;
import org.opencv.core.Point;

import be.milan.coindetect.helper.RasterCalibration;

public interface ICoinDetectionStrategy {

    Detection getDetection(Mat image, RasterCalibration.Result calibration);

    class Detection {

        public final Point center;
        public final double radius;

        public Detection(Point center, double radius) {
            this.center = center;
            this.radius = radius;
        }
    }
}