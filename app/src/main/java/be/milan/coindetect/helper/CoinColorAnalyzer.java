package be.milan.coindetect.helper;

import org.opencv.core.Mat;

import java.util.ArrayList;
import java.util.List;

/**
 * Analyseert muntkleuren van MIDDEN naar RAND met pure RGB.
 * Geeft een compacte profielstring, bv. "geel → grijs" of "brons".
 */
public class CoinColorAnalyzer {

    private static final int SAMPLES_MIDDEN_TO_RAND = 20;

    // Sample van 0.15 (midden) tot 0.80 (bijna rand) — blijf binnen de munt
    private static final float R_MIN = 0.15f;
    private static final float R_MAX = 0.80f;

    // --- Drempels (ruimer, realistisch voor metaal onder verschillende licht) ---
    private static final int GREY_SPREAD_MAX      = 28;

    // Geel/goud: R en G dicht bij elkaar, beide duidelijk boven B
    private static final int YELLOW_RG_DIFF_MAX   = 50;
    private static final int YELLOW_RB_DIFF_MIN   = 20;
    private static final int YELLOW_GB_DIFF_MIN   = 15;

    // Brons/koper: R duidelijk boven G (roodachtig)
    private static final int BRONZE_RG_DIFF_MIN   = 30;//20;
    private static final int BRONZE_RB_DIFF_MIN   = 35;//30;

    private CoinColorAnalyzer() { }

    public enum CoinMaterial {
        GREY, YELLOW, BRONZE, UNKNOWN
    }

    public static class RingColor {
        public final float radiusFraction;
        public final int averageRgb;
        public final int r, g, b;
        public final int spread;
        public final int brightness;
        public final int rMinusG;
        public final CoinMaterial material;

        public RingColor(float radiusFraction, int r, int g, int b,
                         CoinMaterial material) {
            this.radiusFraction = radiusFraction;
            this.r = r; this.g = g; this.b = b;
            this.averageRgb = (r << 16) | (g << 8) | b;
            this.spread = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
            this.brightness = r + g + b;
            this.rMinusG = r - g;
            this.material = material;
        }
    }

    public static class CoinColorProfile {
        public final List<RingColor> rings;
        public final CoinMaterial dominantMaterial;
        public final CoinMaterial centerMaterial;
        public final CoinMaterial edgeMaterial;
        public final String profileLine;

        public CoinColorProfile(List<RingColor> rings,
                                CoinMaterial dominant,
                                CoinMaterial center,
                                CoinMaterial edge,
                                String profileLine) {
            this.rings = rings;
            this.dominantMaterial = dominant;
            this.centerMaterial = center;
            this.edgeMaterial = edge;
            this.profileLine = profileLine;
        }
    }

    public static CoinColorProfile analyze(Mat originalImage,
                                           double centerX,
                                           double centerY,
                                           double radius) {
        if (originalImage == null || originalImage.empty()) {
            throw new IllegalArgumentException("Geen geldige afbeelding.");
        }
        if (originalImage.channels() < 3) {
            throw new IllegalArgumentException(
                    "Kleuranalyse vereist een BGR/BGRA afbeelding, geen grayscale.");
        }

        List<RingColor> rings = new ArrayList<>();

        for (int i = 0; i < SAMPLES_MIDDEN_TO_RAND; i++) {
            float fraction = R_MIN + (i * ((R_MAX - R_MIN) / (SAMPLES_MIDDEN_TO_RAND - 1)));
            double ringRadius = radius * fraction;

            RingColor rc = sampleRingRgb(originalImage,
                    centerX, centerY, ringRadius, fraction);
            rings.add(rc);
        }

        CoinMaterial center = rings.get(0).material;
        CoinMaterial edge = rings.get(rings.size() - 1).material;
        CoinMaterial dominant = determineDominant(rings);

        String profileLine = buildProfileLine(rings);

        return new CoinColorProfile(rings, dominant, center, edge, profileLine);
    }

    private static RingColor sampleRingRgb(Mat image,
                                           double centerX, double centerY,
                                           double ringRadius, float fraction) {
        long sumR = 0, sumG = 0, sumB = 0;
        int count = 0;

        int width = image.cols();
        int height = image.rows();
        int channels = image.channels();
        byte[] pixel = new byte[channels];

        int samples = 36;
        for (int i = 0; i < samples; i++) {
            double angle = (2.0 * Math.PI * i) / samples;
            int x = (int) Math.round(centerX + ringRadius * Math.cos(angle));
            int y = (int) Math.round(centerY + ringRadius * Math.sin(angle));

            if (x < 0 || y < 0 || x >= width || y >= height) {
                continue;
            }

            image.get(y, x, pixel);
            int b = pixel[0] & 0xFF;
            int g = pixel[1] & 0xFF;
            int r = pixel[2] & 0xFF;

            sumR += r; sumG += g; sumB += b;
            count++;
        }

        if (count == 0) {
            return new RingColor(fraction, 0, 0, 0, CoinMaterial.UNKNOWN);
        }

        int avgR = (int) (sumR / count);
        int avgG = (int) (sumG / count);
        int avgB = (int) (sumB / count);

        CoinMaterial material = classifyRgb(avgR, avgG, avgB);
        return new RingColor(fraction, avgR, avgG, avgB, material);
    }

    /*public static CoinMaterial classifyRgb(int r, int g, int b) {
        int spread = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        int rgDiff = r - g;
        int rbDiff = r - b;
        int gbDiff = g - b;

        // 1. Grijs: weinig kleurspanning
        if (spread <= GREY_SPREAD_MAX) {
            return CoinMaterial.GREY;
        }

        // 2. Brons/koper: R duidelijk boven G (roodachtig) + warm
        if (rgDiff >= BRONZE_RG_DIFF_MIN && rbDiff >= BRONZE_RB_DIFF_MIN) {
            return CoinMaterial.BRONZE;
        }

        // 3. Geel/goud: R≈G, beide boven B
        if (Math.abs(rgDiff) <= YELLOW_RG_DIFF_MAX
                && rbDiff >= YELLOW_RB_DIFF_MIN
                && gbDiff >= YELLOW_GB_DIFF_MIN) {
            return CoinMaterial.YELLOW;
        }

        // 4. Fallback: warm maar niet roodachtig → geelachtig
        if (rgDiff > -25 && rgDiff < 25 && rbDiff >= 15) {
            return CoinMaterial.YELLOW;
        }

        return CoinMaterial.UNKNOWN;
    }*/

    public static CoinMaterial classifyRgb(int r, int g, int b) {
        int spread = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        int rgDiff = r - g;   // positief = roodachtig (brons)
        int rbDiff = r - b;   // positief = warm
        int gbDiff = g - b;   // positief = geelachtig

        // 1. Grijs: weinig kleurspanning (ongeacht helderheid)
        if (spread <= GREY_SPREAD_MAX) {
            return CoinMaterial.GREY;
        }

        // 2. Koud / niet-warm (blauwachtig): geen muntkleur
        if (rbDiff < 10 && gbDiff < 10) {
            return CoinMaterial.UNKNOWN;
        }

        // 3. Brons/koper: R duidelijk boven G (roodachtig)
        //    Drempel hoger dan vroeger zodat goud niet als brons eindigt.
        if (rgDiff >= BRONZE_RG_DIFF_MIN && rbDiff >= BRONZE_RB_DIFF_MIN) {
            return CoinMaterial.BRONZE;
        }

        // 4. Alles wat warm is en niet duidelijk roodachtig → geel/goud
        //    (goud is de meest voorkomende muntkleur; we zijn liever te
        //     ruim dan te streng)
        if (rbDiff >= YELLOW_RB_DIFF_MIN) {
            return CoinMaterial.YELLOW;
        }

        return CoinMaterial.UNKNOWN;
    }

    private static String buildProfileLine(List<RingColor> rings) {
        if (rings.isEmpty()) return "onbekend";

        // Ruisonderdrukking: één afwijkende ring tussen twee gelijke wordt genegeerd
        CoinMaterial[] mats = new CoinMaterial[rings.size()];
        for (int i = 0; i < rings.size(); i++) {
            mats[i] = rings.get(i).material;
        }
        for (int i = 1; i < mats.length - 1; i++) {
            if (mats[i] != mats[i - 1] && mats[i - 1] == mats[i + 1]) {
                mats[i] = mats[i - 1];
            }
        }

        StringBuilder sb = new StringBuilder();
        CoinMaterial prev = null;
        for (CoinMaterial m : mats) {
            if (m == CoinMaterial.UNKNOWN) continue;
            if (prev == null) {
                sb.append(materialToDutch(m));
                prev = m;
            } else if (m != prev) {
                sb.append(" → ").append(materialToDutch(m));
                prev = m;
            }
        }

        return sb.length() == 0 ? "onbekend" : sb.toString();
    }

    private static CoinMaterial determineDominant(List<RingColor> rings) {
        int grey = 0, yellow = 0, bronze = 0, unknown = 0;
        for (RingColor ring : rings) {
            switch (ring.material) {
                case GREY:    grey++;    break;
                case YELLOW:  yellow++;  break;
                case BRONZE:  bronze++;  break;
                default:      unknown++; break;
            }
        }
        int max = Math.max(Math.max(grey, yellow), Math.max(bronze, unknown));
        if (max == grey)   return CoinMaterial.GREY;
        if (max == yellow) return CoinMaterial.YELLOW;
        if (max == bronze) return CoinMaterial.BRONZE;
        return CoinMaterial.UNKNOWN;
    }

    private static String materialToDutch(CoinMaterial material) {
        switch (material) {
            case GREY:   return "grijs";
            case YELLOW: return "geel";
            case BRONZE: return "brons";
            default:     return "onbekend";
        }
    }
}