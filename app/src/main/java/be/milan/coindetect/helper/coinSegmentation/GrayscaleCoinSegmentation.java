
package be.milan.coindetect.helper.coinSegmentation;

import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

public class GrayscaleCoinSegmentation
        implements ICoinSegmentationStrategy {

    public enum Polarity {
        NORMAL,
        INVERTED
    }

    private final int blurKernelSize;
    private final double sigma;
    private final Polarity polarity;

    public GrayscaleCoinSegmentation() {
        this(9, 2.0, Polarity.NORMAL);
    }

    public GrayscaleCoinSegmentation(
            int blurKernelSize,
            double sigma,
            Polarity polarity) {

        if (blurKernelSize < 1 ||
                blurKernelSize % 2 == 0 ||
                sigma < 0 ||
                polarity == null) {

            throw new IllegalArgumentException(
                    "Ongeldige grayscale parameters."
            );
        }

        this.blurKernelSize = blurKernelSize;
        this.sigma = sigma;
        this.polarity = polarity;
    }

    @Override
    public Mat segmentCoin(Mat image) {

        if (image == null || image.empty()) {
            throw new IllegalArgumentException(
                    "Geen geldige afbeelding."
            );
        }

        Mat gray = new Mat();
        Mat processed = new Mat();
        Mat blurred = new Mat();

        try {

            // 1. Omzetten naar grayscale.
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
                        "Ongeldig aantal kanalen."
                );
            }

            // 2. Polariteit aanpassen indien nodig.
            if (polarity == Polarity.INVERTED) {
                Core.bitwise_not(gray, processed);
            } else {
                gray.copyTo(processed);
            }

            // 3. Gaussian Blur.
            Imgproc.GaussianBlur(
                    processed,
                    blurred,
                    new Size(
                            blurKernelSize,
                            blurKernelSize
                    ),
                    sigma,
                    sigma
            );

            return blurred;

        } finally {
            gray.release();
            processed.release();
        }
    }
}
