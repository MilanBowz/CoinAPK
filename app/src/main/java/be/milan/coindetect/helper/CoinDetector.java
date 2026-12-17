package be.milan.coindetect.helper;

import be.milan.coindetect.helper.circleDetection.GrayscaleCoinDetection;
import be.milan.coindetect.helper.circleDetection.ICoinDetectionStrategy;
import be.milan.coindetect.helper.coinSegmentation.GrayscaleCoinSegmentation;
import be.milan.coindetect.helper.coinSegmentation.ICoinSegmentationStrategy;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

import java.util.LinkedHashMap;
import java.util.Map;

public class CoinDetector {
    private static final double TOLERANCE_MM = 0.49;
    private static final Map<String, Double> COIN_DIAMETERS = new LinkedHashMap<>();
    private static final Map<String, Double> COIN_VALUES = new LinkedHashMap<>();

    static {
        COIN_DIAMETERS.put("€0.01", 16.3);
        COIN_DIAMETERS.put("€0.02", 18.8);
        COIN_DIAMETERS.put("€0.05", 21.3);
        COIN_DIAMETERS.put("€0.1", 19.8);
        COIN_DIAMETERS.put("€0.2", 22.3);
        COIN_DIAMETERS.put("€0.5", 24.3);
        COIN_DIAMETERS.put("€1", 23.3);
        COIN_DIAMETERS.put("€2", 25.8);

        COIN_VALUES.put("€0.01", 0.01);
        COIN_VALUES.put("€0.02", 0.02);
        COIN_VALUES.put("€0.05", 0.05);
        COIN_VALUES.put("€0.1", 0.10);
        COIN_VALUES.put("€0.2", 0.20);
        COIN_VALUES.put("€0.5", 0.50);
        COIN_VALUES.put("€1", 1.00);
        COIN_VALUES.put("€2", 2.00);
    }

    private ICoinDetectionStrategy detectionStrategy;
    private ICoinSegmentationStrategy segmentationStrategy;

    public CoinDetector() {
        this(
                new GrayscaleCoinSegmentation(),
                new GrayscaleCoinDetection()
        );
    }

    public CoinDetector(
            ICoinSegmentationStrategy segmentationStrategy,
            ICoinDetectionStrategy detectionStrategy) {

        if (segmentationStrategy == null) {
            throw new IllegalArgumentException("Geen segmentatiemethode opgegeven.");
        }
        if (detectionStrategy == null) {
            throw new IllegalArgumentException("Geen detectiemethode opgegeven.");
        }
        this.segmentationStrategy = segmentationStrategy;
        this.detectionStrategy = detectionStrategy;
    }

    public static class DetectionResult {
        public Mat originalImage;
        public Mat annotatedImage;
        public Mat coinMask;
        public String coinName;
        public double coinValue;
        public double diameterMm;
        public double diameterPixels;
        public double pixelsPerMm;
        public double radius;
        public double centerX;
        public double centerY;

        // Nieuw: kleuranalyse
        public CoinColorAnalyzer.CoinColorProfile colorProfile;
        public String colorDescription;   // bv. "geel/grijs"
    }

    private static String determineCoin(double diameterMm) {
        String bestCoin = null;
        double smallestDifference = Double.MAX_VALUE;

        for (Map.Entry<String, Double> entry : COIN_DIAMETERS.entrySet()) {
            double difference = Math.abs(entry.getValue() - diameterMm);
            if (difference < smallestDifference) {
                smallestDifference = difference;
                bestCoin = entry.getKey();
            }
        }

        return smallestDifference <= TOLERANCE_MM ? bestCoin : null;
    }

    public DetectionResult detect(
            Mat rectifiedImage,
            RasterCalibration.Result calibration) {

        if (rectifiedImage == null || rectifiedImage.empty()) {
            throw new IllegalArgumentException("Geen geldige afbeelding.");
        }
        if (calibration == null) {
            throw new IllegalArgumentException("Geen rasterkalibratie beschikbaar.");
        }

        Mat coinMask = null;
        Mat resultImage = null;

        try {
            // 1. Muntsegmentatie
            coinMask = segmentationStrategy.segmentCoin(rectifiedImage);

            // 2. Detectie
            ICoinDetectionStrategy.Detection detection =
                    detectionStrategy.getDetection(coinMask, calibration);

            Point center = detection.center;
            double radius = detection.radius;

            // 3. Lokale kalibratie
            double pixelsPerMm = calibration.getLocalPixelsPerMm(center.y);
            if (pixelsPerMm <= 0 ||
                    Double.isNaN(pixelsPerMm) ||
                    Double.isInfinite(pixelsPerMm)) {
                throw new IllegalArgumentException("Ongeldige lokale rasterkalibratie.");
            }

            // 4. Diameter berekenen
            double diameterPixels = 2.0 * radius;
            double diameterMm = diameterPixels / pixelsPerMm;

            // 5. Munt herkennen op diameter
            String coinName = determineCoin(diameterMm);
            if (coinName == null) {
                coinName = "Onbekend";
            }
            double coinValue = COIN_VALUES.getOrDefault(coinName, 0.0);

            // 6. Resultaat tekenen
            resultImage = rectifiedImage.clone();
            Imgproc.circle(
                    resultImage,
                    center,
                    (int) Math.round(radius),
                    new Scalar(0, 255, 0),
                    4
            );
            Imgproc.circle(
                    resultImage,
                    center,
                    5,
                    new Scalar(0, 0, 255),
                    -1
            );

            // 7. Kleuranalyse op de originele (gerectificeerde) afbeelding
            CoinColorAnalyzer.CoinColorProfile colorProfile = null;
            String colorDescription = null;
            try {
                colorProfile = CoinColorAnalyzer.analyze(
                        rectifiedImage,   // gebruik de originele, niet de annotated
                        center.x,
                        center.y,
                        radius
                );
                colorDescription = colorProfile.profileLine;
            } catch (IllegalArgumentException e) {
                // Bv. grayscale afbeelding: kleuranalyse overslaan
                colorDescription = "onbekend";
            }

            // 8. Resultaat teruggeven
            DetectionResult result = new DetectionResult();

            result.originalImage = rectifiedImage.clone();
            result.annotatedImage = resultImage;
            result.coinMask = coinMask;

            result.coinName = coinName;
            result.coinValue = coinValue;
            result.diameterMm = diameterMm;
            result.diameterPixels = diameterPixels;
            result.pixelsPerMm = pixelsPerMm;
            result.radius = radius;
            result.centerX = center.x;
            result.centerY = center.y;

            result.colorProfile = colorProfile;
            result.colorDescription = colorDescription;

            // Eigenaarschap overdragen
            resultImage = null;
            coinMask = null;

            return result;

        } finally {
            if (resultImage != null) {
                resultImage.release();
            }
            if (coinMask != null) {
                coinMask.release();
            }
        }
    }

    public String getSegmentationStrategyName() {
        return segmentationStrategy.getClass().getSimpleName();
    }

    public String getDetectionStrategyName() {
        return detectionStrategy.getClass().getSimpleName();
    }
}