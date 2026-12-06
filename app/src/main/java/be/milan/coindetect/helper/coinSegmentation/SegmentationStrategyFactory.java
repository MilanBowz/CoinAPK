package be.milan.coindetect.helper.coinSegmentation;

public class SegmentationStrategyFactory {
    public enum Mode {
        HSV("HSV"),
        ADAPTIVE_THRESHOLD("Adaptive Threshold"),
        GRAY("GRAY Image"),
        GRAY_COIN("GRAY Coin");
        private final String label;
        Mode(String label) {
            this.label = label;
        }
        public String getLabel() {
            return label;
        }
    }

    public static ICoinSegmentationStrategy create(Mode mode) {

        if (mode == null) {
            throw new IllegalArgumentException(
                    "Segmentatiemodus mag niet null zijn."
            );
        }

        switch (mode) {
            case ADAPTIVE_THRESHOLD:
                return new AdaptiveThresholdCoinSegmentation();
            case GRAY:
                return new GrayscaleCoinSegmentation();
            case GRAY_COIN:
                return new GrayscaleCoinSegmentation(
                        9,
                        2.0,
                        GrayscaleCoinSegmentation.Polarity.NORMAL
                );
            case HSV:
            default:
                return new HSVCoinSegmentation();
        }
    }
    public static Mode[] getAvailableModes() {
        return Mode.values();
    }
}
