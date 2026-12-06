package be.milan.coindetect.helper;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;

public class ImagePreprocessor {

    private ImagePreprocessor() {
        // Utility class
    }

    /**
     * Verwerkt een afbeelding en maakt een kleinere werkkopie.
     *
     * @param context       Android context
     * @param uri           URI van de geselecteerde afbeelding
     * @param maxDimension  Maximale breedte of hoogte van de werkkopie
     * @param keepOriginal  Of de originele afbeelding bewaard moet worden
     */
    public static PreparedImage prepare(
            Context context,
            Uri uri,
            int maxDimension,
            boolean keepOriginal
    ) throws IOException {

        if (context == null || uri == null) {
            throw new IllegalArgumentException(
                    "Context en URI mogen niet null zijn."
            );
        }

        if (maxDimension <= 0) {
            throw new IllegalArgumentException(
                    "maxDimension moet groter zijn dan 0."
            );
        }

        ContentResolver resolver =
                context.getContentResolver();

        Bitmap originalBitmap = null;
        Bitmap workingBitmap = null;

        try {
            // 1. Originele afbeelding eventueel volledig decoderen.
            if (keepOriginal) {
                originalBitmap = decodeBitmap(resolver, uri, 1);

                if (originalBitmap == null) {
                    throw new IOException(
                            "Originele afbeelding kon niet worden geladen."
                    );
                }
            }

            // 2. Afmetingen van de afbeelding ophalen.
            BitmapFactory.Options boundsOptions =
                    new BitmapFactory.Options();

            boundsOptions.inJustDecodeBounds = true;

            try (InputStream input =
                         resolver.openInputStream(uri)) {

                if (input == null) {
                    throw new IOException(
                            "Afbeelding kon niet worden geopend."
                    );
                }

                BitmapFactory.decodeStream(
                        input,
                        null,
                        boundsOptions
                );
            }

            int originalWidth = boundsOptions.outWidth;
            int originalHeight = boundsOptions.outHeight;

            if (originalWidth <= 0 || originalHeight <= 0) {
                throw new IOException(
                        "Ongeldige afbeeldingsafmetingen."
                );
            }

            // 3. Bepalen hoeveel we de afbeelding verkleinen.
            BitmapFactory.Options options =
                    new BitmapFactory.Options();

            options.inSampleSize = calculateInSampleSize(
                    originalWidth,
                    originalHeight,
                    maxDimension
            );

            options.inPreferredConfig =
                    Bitmap.Config.ARGB_8888;

            // 4. Werkkopie decoderen.
            workingBitmap = decodeBitmap(
                    resolver,
                    uri,
                    options.inSampleSize
            );

            if (workingBitmap == null) {
                throw new IOException(
                        "Werkkopie kon niet worden geladen."
                );
            }

            // 5. Indien nodig exact verkleinen.
            int width = workingBitmap.getWidth();
            int height = workingBitmap.getHeight();

            float scale = Math.min(
                    (float) maxDimension / width,
                    (float) maxDimension / height
            );

            if (scale < 1.0f) {

                int newWidth = Math.max(
                        1,
                        Math.round(width * scale)
                );

                int newHeight = Math.max(
                        1,
                        Math.round(height * scale)
                );

                Bitmap resizedBitmap = Bitmap.createScaledBitmap(
                        workingBitmap,
                        newWidth,
                        newHeight,
                        true
                );

                if (resizedBitmap != workingBitmap) {
                    workingBitmap.recycle();
                }

                workingBitmap = resizedBitmap;
            }

            // 6. Resultaat teruggeven.
            return new PreparedImage(
                    originalBitmap,
                    workingBitmap,
                    originalWidth,
                    originalHeight
            );

        } catch (Exception e) {

            if (originalBitmap != null
                    && !originalBitmap.isRecycled()) {
                originalBitmap.recycle();
            }

            if (workingBitmap != null
                    && !workingBitmap.isRecycled()) {
                workingBitmap.recycle();
            }

            if (e instanceof IOException) {
                throw (IOException) e;
            }

            throw new IOException(
                    "Fout bij het voorbereiden van de afbeelding.",
                    e
            );
        }
    }

    private static Bitmap decodeBitmap(
            ContentResolver resolver,
            Uri uri,
            int sampleSize
    ) throws IOException {

        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize = sampleSize;
        options.inPreferredConfig =
                Bitmap.Config.ARGB_8888;

        try (InputStream input =
                     resolver.openInputStream(uri)) {

            if (input == null) {
                throw new IOException(
                        "Afbeelding kon niet worden geopend."
                );
            }

            return BitmapFactory.decodeStream(
                    input,
                    null,
                    options
            );
        }
    }

    private static int calculateInSampleSize(
            int width,
            int height,
            int maxDimension
    ) {

        int sampleSize = 1;

        while (
                width / (sampleSize * 2) >= maxDimension
                        || height / (sampleSize * 2) >= maxDimension
        ) {
            sampleSize *= 2;
        }

        return sampleSize;
    }

    public static class PreparedImage {

        public final Bitmap originalBitmap;
        public final Bitmap workingBitmap;

        public final int originalWidth;
        public final int originalHeight;

        public PreparedImage(
                Bitmap originalBitmap,
                Bitmap workingBitmap,
                int originalWidth,
                int originalHeight
        ) {
            this.originalBitmap = originalBitmap;
            this.workingBitmap = workingBitmap;
            this.originalWidth = originalWidth;
            this.originalHeight = originalHeight;
        }
    }
}
