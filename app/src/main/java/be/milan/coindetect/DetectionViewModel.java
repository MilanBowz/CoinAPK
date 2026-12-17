package be.milan.coindetect;

import android.app.Application;
import android.graphics.Bitmap;

import java.util.List;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import org.opencv.android.Utils;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.imgproc.Imgproc;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import be.milan.coindetect.helper.CoinColorAnalyzer;
import be.milan.coindetect.helper.CoinDetector;
import be.milan.coindetect.helper.RasterCalibration;
import android.os.SystemClock;
import be.milan.coindetect.helper.ImagePreprocessor;

import be.milan.coindetect.helper.circleDetection.DetectionStrategyFactory;
import be.milan.coindetect.helper.circleDetection.HoughCircleDetection;

import be.milan.coindetect.helper.coinSegmentation.HSVCoinSegmentation;
import be.milan.coindetect.helper.coinSegmentation.SegmentationStrategyFactory;


public class DetectionViewModel extends AndroidViewModel {

    private static final int MAX_DISPLAY_SIZE = 1200;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final AtomicInteger requestId = new AtomicInteger(0);

    private Future<?> currentTask;

    private String lastRequestKey = null;

    private final MutableLiveData<DetectionState> state =
            new MutableLiveData<>(new DetectionState());

    private final int maxDimension = 1500;
    private volatile CoinDetector coinDetector ;
    public volatile SegmentationStrategyFactory.Mode segmentationMode =
            SegmentationStrategyFactory.Mode.GRAY_COIN;
    public volatile DetectionStrategyFactory.Mode detectionMode =
            DetectionStrategyFactory.Mode.GRAY_COIN;


    public DetectionViewModel(@NonNull Application application) {
        super(application);
        coinDetector = new CoinDetector(
                SegmentationStrategyFactory.create(segmentationMode),
                DetectionStrategyFactory.create(detectionMode)
        );
    }

    public LiveData<DetectionState> getState() {
        return state;
    }

    public void processImage(Uri uri, double gridSpacing) {

        if (uri == null) {
            return;
        }

        // Ook de instellingen opnemen in de sleutel.
        // Zo wordt dezelfde foto opnieuw verwerkt als de instellingen wijzigen.
        String requestKey = uri
                + "|" + gridSpacing;

        if (requestKey.equals(lastRequestKey)) {
            return;
        }

        lastRequestKey = requestKey;

        int request = requestId.incrementAndGet();

        if (currentTask != null) {
            currentTask.cancel(true);
        }

        DetectionState loadingState = new DetectionState();
        loadingState.loading = true;
        loadingState.message = "Afbeelding wordt verwerkt...";
        state.postValue(loadingState);

        currentTask = executor.submit(() ->
                processImageInBackground(
                        uri,
                        request,
                        gridSpacing
                )
        );
    }
    private void processImageInBackground(
            Uri uri,
            int request,
            double gridSpacing) {

        processImageInBackground(uri, request, gridSpacing, 0, 0);
    }


    private void processImageInBackground(
            Uri uri,
            int request,
            double gridSpacing,
            int batchIndex,
            int batchTotal) {

        long totalStart = SystemClock.elapsedRealtimeNanos();

        long preparationTime = 0;
        long rasterTime = 0;
        long coinTime = 0;
        long bitmapTime = 0;

        Mat rgba = new Mat();
        Mat bgr = new Mat();

        ImagePreprocessor.PreparedImage prepared = null;

        Bitmap originalDisplayBitmap = null;
        Bitmap resultBitmap = null;
        Bitmap maskBitmap = null;
        Bitmap rasterBitmap = null;

        RasterCalibration.Result rasterResult = null;
        CoinDetector.DetectionResult result = null;

        boolean published = false;

        try {

            if (Thread.currentThread().isInterrupted()
                    || request != requestId.get()) {
                return;
            }

            // 1. Afbeelding voorbereiden.
            long preparationStart =
                    SystemClock.elapsedRealtimeNanos();

            prepared = ImagePreprocessor.prepare(
                    getApplication(),
                    uri,
                    maxDimension,
                    true
            );

            preparationTime =
                    (SystemClock.elapsedRealtimeNanos()
                            - preparationStart) / 1_000_000;

            if (Thread.currentThread().isInterrupted()
                    || request != requestId.get()) {
                return;
            }

            Bitmap originalBitmap = prepared.originalBitmap;
            Bitmap workingBitmap = prepared.workingBitmap;

            // 2. Alleen de werkkopie naar OpenCV converteren.
            Utils.bitmapToMat(workingBitmap, rgba);

            Imgproc.cvtColor(
                    rgba,
                    bgr,
                    Imgproc.COLOR_RGBA2BGR
            );

            if (Thread.currentThread().isInterrupted()
                    || request != requestId.get()) {
                return;
            }

            // 3. Rasterdetectie.
            long rasterStart =
                    SystemClock.elapsedRealtimeNanos();

            rasterResult = RasterCalibration.detectRaster(
                    bgr,
                    gridSpacing,
                    0.5,
                    0.1,
                    60,
                    1
            );

            rasterTime =
                    (SystemClock.elapsedRealtimeNanos()
                            - rasterStart) / 1_000_000;

            if (rasterResult.rectifiedImage == null) {
                throw new Exception("Rasterkalibratie mislukt.");
            }

            if (Thread.currentThread().isInterrupted()
                    || request != requestId.get()) {
                return;
            }

            // 4. Muntdetectie.
            long coinStart =
                    SystemClock.elapsedRealtimeNanos();

            result = coinDetector.detect(
                    rasterResult.rectifiedImage,
                    rasterResult
            );

            if (result.annotatedImage == null || result.coinMask == null) {
                throw new Exception("Muntdetectie mislukt.");
            }

            // 5. Diameter berekenen.
            double pixelsPerMm =
                    rasterResult.getLocalPixelsPerMm(
                            result.centerY
                    );

            if (pixelsPerMm <= 0) {
                throw new Exception("Ongeldige rasterkalibratie.");
            }

            double diameterMm =
                    result.diameterPixels / pixelsPerMm;

            coinTime =
                    (SystemClock.elapsedRealtimeNanos()
                            - coinStart) / 1_000_000;

            if (Thread.currentThread().isInterrupted()
                    || request != requestId.get()) {
                return;
            }

            // 6. Bitmaps voor de gebruikersinterface.
            long bitmapStart =
                    SystemClock.elapsedRealtimeNanos();

            originalDisplayBitmap =
                    createDisplayBitmap(originalBitmap);

            resultBitmap =
                    matToBitmap(result.annotatedImage);

            maskBitmap =
                    maskToBitmap(result.coinMask);

            rasterBitmap =
                    drawRasterLines(rasterResult);

            bitmapTime =
                    (SystemClock.elapsedRealtimeNanos()
                            - bitmapStart) / 1_000_000;

            // 7. Totale verwerkingstijd.
            long totalTime =
                    (SystemClock.elapsedRealtimeNanos()
                            - totalStart) / 1_000_000;

            // 8. Resultaattekst.
            String text = String.format(
                    Locale.getDefault(),
                    "HERKENDE MUNT\n\n" +
                            "Munt: %s\n" +
                            "Waarde: €%.2f\n" +
                            "Diameter: %.2f mm\n" +
                            "Diameter in pixels: %.1f px\n" +
                            "Lokale pixels per mm: %.2f\n" +
                            "Middelpunt: (%.1f, %.1f)\n\n" +
                            "Kleur (midden → rand): %s\n\n" +
                            "RASTERKALIBRATIE\n\n" +
                            "Rotatie: %.2f graden\n" +
                            "Rasterafstand: %.2f px\n\n" +
                            "PRESTATIES\n\n" +
                            "Totale verwerking: %d ms\n" +
                            "Afbeelding voorbereiden: %d ms\n" +
                            "Rasterdetectie: %d ms\n" +
                            "Muntdetectie: %d ms\n" +
                            "Bitmapverwerking: %d ms",
                    result.coinName,
                    result.coinValue,
                    diameterMm,
                    result.diameterPixels,
                    pixelsPerMm,
                    result.centerX,
                    result.centerY,
                    result.colorDescription != null ? result.colorDescription : "onbekend",
                    rasterResult.rotationAngle,
                    rasterResult.medianSpacing,
                    totalTime,
                    preparationTime,
                    rasterTime,
                    coinTime,
                    bitmapTime
            );

            if (Thread.currentThread().isInterrupted()
                    || request != requestId.get()) {
                return;
            }

            // 9. Resultaat publiceren.
            DetectionState newState = new DetectionState();

            newState.originalBitmap = originalDisplayBitmap;
            newState.resultBitmap = resultBitmap;
            newState.maskBitmap = maskBitmap;
            newState.rasterBitmap = rasterBitmap;

            newState.message = text;
            newState.loading = false;

            newState.totalTimeMs = totalTime;
            newState.preparationTimeMs = preparationTime;
            newState.rasterTimeMs = rasterTime;
            newState.coinTimeMs = coinTime;
            newState.bitmapTimeMs = bitmapTime;

            newState.batchIndex = batchIndex;
            newState.batchTotal = batchTotal;

            state.postValue(newState);

            published = true;

        } catch (Exception e) {

            e.printStackTrace();

            if (request != requestId.get()) {
                return;
            }

            DetectionState errorState = new DetectionState();

            errorState.loading = false;
            errorState.error = true;
            errorState.message =
                    "Muntdetectie mislukt:\n" + e.getMessage();

            errorState.batchIndex = batchIndex;
            errorState.batchTotal = batchTotal;

            state.postValue(errorState);

            lastRequestKey = null;

        } finally {

            // OpenCV-geheugen vrijgeven.
            rgba.release();
            bgr.release();

            if (rasterResult != null) {

                if (rasterResult.rectifiedImage != null) {
                    rasterResult.rectifiedImage.release();
                }

                if (rasterResult.rasterMask != null) {
                    rasterResult.rasterMask.release();
                }
            }

            if (result != null) {

                if (result.originalImage != null) {
                    result.originalImage.release();
                }

                if (result.annotatedImage != null) {
                    result.annotatedImage.release();
                }

                if (result.coinMask != null) {
                    result.coinMask.release();
                }
            }

            // Originele en werkbitmap vrijgeven.
            if (prepared != null) {

                recycleBitmap(prepared.originalBitmap);
                recycleBitmap(prepared.workingBitmap);
            }

            // Niet-gepubliceerde resultaatbitmaps opruimen.
            if (!published) {

                recycleBitmap(originalDisplayBitmap);
                recycleBitmap(resultBitmap);
                recycleBitmap(maskBitmap);
                recycleBitmap(rasterBitmap);
            }
        }
    }
    private void recycleBitmap(Bitmap bitmap) {

        if (bitmap != null && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
    }


    private Bitmap createDisplayBitmap(Bitmap source) {

        double scale = Math.min(
                1.0,
                (double) MAX_DISPLAY_SIZE /
                        Math.max(
                                source.getWidth(),
                                source.getHeight()
                        )
        );

        int width = Math.max(
                1,
                (int) Math.round(source.getWidth() * scale)
        );

        int height = Math.max(
                1,
                (int) Math.round(source.getHeight() * scale)
        );

        return Bitmap.createScaledBitmap(
                source,
                width,
                height,
                true
        );
    }

    private Bitmap matToBitmap(Mat mat) {

        Mat resized = new Mat();
        Mat rgba = new Mat();

        try {

            double scale = Math.min(
                    1.0,
                    (double) MAX_DISPLAY_SIZE /
                            Math.max(mat.cols(), mat.rows())
            );

            Imgproc.resize(
                    mat,
                    resized,
                    new org.opencv.core.Size(
                            Math.max(1, Math.round(mat.cols() * scale)),
                            Math.max(1, Math.round(mat.rows() * scale))
                    ),
                    0,
                    0,
                    Imgproc.INTER_AREA
            );

            Imgproc.cvtColor(
                    resized,
                    rgba,
                    Imgproc.COLOR_BGR2RGBA
            );

            Bitmap bitmap = Bitmap.createBitmap(
                    rgba.cols(),
                    rgba.rows(),
                    Bitmap.Config.ARGB_8888
            );

            Utils.matToBitmap(rgba, bitmap);

            return bitmap;

        } finally {
            resized.release();
            rgba.release();
        }
    }

    private Bitmap maskToBitmap(Mat mask) {

        Mat resized = new Mat();
        Mat rgba = new Mat();

        try {

            double scale = Math.min(
                    1.0,
                    (double) MAX_DISPLAY_SIZE /
                            Math.max(mask.cols(), mask.rows())
            );

            Imgproc.resize(
                    mask,
                    resized,
                    new org.opencv.core.Size(
                            Math.max(1, Math.round(mask.cols() * scale)),
                            Math.max(1, Math.round(mask.rows() * scale))
                    ),
                    0,
                    0,
                    Imgproc.INTER_NEAREST
            );

            Imgproc.cvtColor(
                    resized,
                    rgba,
                    Imgproc.COLOR_GRAY2RGBA
            );

            Bitmap bitmap = Bitmap.createBitmap(
                    rgba.cols(),
                    rgba.rows(),
                    Bitmap.Config.ARGB_8888
            );

            Utils.matToBitmap(rgba, bitmap);

            return bitmap;

        } finally {
            resized.release();
            rgba.release();
        }
    }

    private Bitmap drawRasterLines(
            RasterCalibration.Result result) {

        Mat overlay = result.rectifiedImage.clone();

        try {

            if (result.allDetectedLines != null) {

                for (double y : result.allDetectedLines) {

                    Imgproc.line(
                            overlay,
                            new Point(0, y),
                            new Point(overlay.cols() - 1, y),
                            new Scalar(0, 255, 0),
                            2
                    );
                }
            }

            for (double y : result.horizontalLines) {

                Imgproc.line(
                        overlay,
                        new Point(0, y),
                        new Point(overlay.cols() - 1, y),
                        new Scalar(0, 0, 255),
                        3
                );
            }

            return matToBitmap(overlay);

        } finally {
            overlay.release();
        }
    }

    @Override
    protected void onCleared() {
        super.onCleared();

        requestId.incrementAndGet();

        if (currentTask != null) {
            currentTask.cancel(true);
        }

        executor.shutdownNow();
    }

    public void processImages(List<Uri> uris, double gridSpacing) {

        if (uris == null || uris.isEmpty()) {
            return;
        }

        int request = requestId.incrementAndGet();

        if (currentTask != null) {
            currentTask.cancel(true);
        }

        // Kopie zodat de lijst tijdens verwerking niet verandert.
        List<Uri> images = new java.util.ArrayList<>(uris);

        currentTask = executor.submit(() -> {

            int total = images.size();

            for (int i = 0; i < total; i++) {

                if (Thread.currentThread().isInterrupted()
                        || request != requestId.get()) {
                    return;
                }

                Uri uri = images.get(i);

                // Voortgang tonen.
                DetectionState progressState = new DetectionState();
                progressState.loading = true;
                progressState.batchIndex = i + 1;
                progressState.batchTotal = total;
                progressState.message =
                        "Foto " + (i + 1) + " van " + total
                                + " wordt verwerkt...";

                state.postValue(progressState);

                // De bestaande verwerkingsmethode hergebruiken.
                processImageInBackground(
                        uri,
                        request,
                        gridSpacing,
                        i + 1,
                        total
                );
            }

            if (request == requestId.get()) {

                DetectionState finishedState = new DetectionState();
                finishedState.loading = false;
                finishedState.batchIndex = total;
                finishedState.batchTotal = total;
                finishedState.message =
                        "Alle " + total + " foto's zijn verwerkt.";

                state.postValue(finishedState);
            }
        });
    }

    public static class DetectionState {

        public Bitmap originalBitmap;
        public Bitmap resultBitmap;
        public Bitmap maskBitmap;
        public Bitmap rasterBitmap;

        public String message = "";

        public boolean loading = false;
        public boolean error = false;

        public long totalTimeMs;
        public long preparationTimeMs;
        public long rasterTimeMs;
        public long coinTimeMs;
        public long bitmapTimeMs;

        public int batchIndex;
        public int batchTotal;
    }
    public synchronized void setStrategies(
            SegmentationStrategyFactory.Mode segmentation,
            DetectionStrategyFactory.Mode detection) {
        this.segmentationMode = segmentation;
        this.detectionMode = detection;
        this.coinDetector = new CoinDetector(
                SegmentationStrategyFactory.create(segmentation),
                DetectionStrategyFactory.create(detection)
        );
        lastRequestKey = null;
    }
    public String getActiveSegmentationStrategy() {
        return coinDetector.getSegmentationStrategyName();
    }
    public String getActiveDetectionStrategy() {
        return coinDetector.getDetectionStrategyName();
    }
}
