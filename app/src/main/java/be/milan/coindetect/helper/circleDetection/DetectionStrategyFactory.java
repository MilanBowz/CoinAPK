package be.milan.coindetect.helper.circleDetection;

import be.milan.coindetect.helper.coinSegmentation.GrayscaleCoinSegmentation;

public class DetectionStrategyFactory {

    public enum Mode {
        CONTOUR("Contour"),
        HOUGH("Hough Circle"),
        GRAY_HOUGH("Gray Hough"),
        GRAY_CONTOUR("Gray Contour"),
        GRAY_COIN("Gray Coin");
        private final String label;

        Mode(String label) {
            this.label = label;
        }
        public String getLabel() {
            return label;
        }
    }

    public static ICoinDetectionStrategy create(Mode mode) {
        if (mode == null) {
            throw new IllegalArgumentException(
                    "Detectiemodus mag niet null zijn."
            );
        }
        switch (mode) {
            case CONTOUR:
                return new ContourDetection();
            case GRAY_HOUGH:
                return new GrayscaleHoughDetection();
            case GRAY_CONTOUR:
                return new GrayscaleContourDetection();
            case GRAY_COIN:
                return new GrayscaleCoinDetection();
            case HOUGH:
            default:
                return new HoughCircleDetection();
        }
    }
    public static Mode[] getAvailableModes() {
        return Mode.values();
    }
}
