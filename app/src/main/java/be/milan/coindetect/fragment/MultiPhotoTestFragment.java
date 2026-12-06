package be.milan.coindetect.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import java.util.Locale;

import be.milan.coindetect.DetectionViewModel;
import be.milan.coindetect.R;

import android.widget.LinearLayout;
import android.graphics.Bitmap;

public class MultiPhotoTestFragment extends Fragment {

    private DetectionViewModel viewModel;

    private ActivityResultLauncher<String> multipleImagePicker;

    private Button selectButton;
    private SeekBar gridSpacingSeekBar;

    private TextView gridSpacingText;
    private TextView progressText;
    private TextView resultText;

    private double selectedGridSpacing = 5.0;

    private LinearLayout resultsContainer;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        multipleImagePicker = registerForActivityResult(
                new ActivityResultContracts.GetMultipleContents(),
                uris -> {
                    if (uris != null && !uris.isEmpty() && viewModel != null) {

                        if (resultsContainer != null) {
                            resultsContainer.removeAllViews();
                        }

                        progressText.setText(
                                "Geselecteerde foto's: " + uris.size()
                        );

                        resultText.setText("");

                        viewModel.processImages(
                                uris,
                                selectedGridSpacing
                        );
                    }
                }
        );
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        return inflater.inflate(
                R.layout.fragment_multi_photo_test,
                container,
                false
        );
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        selectButton = view.findViewById(R.id.selectMultipleButton);
        gridSpacingSeekBar = view.findViewById(R.id.multiGridSpacingSeekBar);

        gridSpacingText = view.findViewById(R.id.multiGridSpacingText);
        progressText = view.findViewById(R.id.multiProgressText);
        resultText = view.findViewById(R.id.multiResultText);

        resultsContainer = view.findViewById(R.id.multiResultsContainer);

        gridSpacingSeekBar.setMax(18);
        gridSpacingSeekBar.setProgress(8);

        gridSpacingSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {

                        selectedGridSpacing = 1.0 + progress * 0.5;

                        gridSpacingText.setText(
                                String.format(
                                        Locale.getDefault(),
                                        "Rasterafstand: %.1f mm",
                                        selectedGridSpacing
                                )
                        );
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {}
                }
        );

        viewModel = new ViewModelProvider(
                requireActivity()
        ).get(DetectionViewModel.class);

        viewModel.getState().observe(
                getViewLifecycleOwner(),
                this::showResult
        );

        selectButton.setOnClickListener(v ->
                multipleImagePicker.launch("image/*")
        );
    }

    private void showResult(
            DetectionViewModel.DetectionState state) {

        if (state == null || !isAdded()) {
            return;
        }

        if (state.loading) {

            if (state.batchTotal > 0) {
                progressText.setText(
                        "Foto " + state.batchIndex
                                + " van " + state.batchTotal
                                + " wordt verwerkt..."
                );
            } else {
                progressText.setText(state.message);
            }

            return;
        }

        // Eindmelding van de volledige batch.
        if (state.batchTotal > 0
                && state.batchIndex == state.batchTotal
                && state.originalBitmap == null) {

            progressText.setText(state.message);
            return;
        }

        if (state.originalBitmap != null
                && state.resultBitmap != null
                && state.batchIndex > 0) {

            addPhotoResult(
                    state.batchIndex,
                    state.originalBitmap,
                    state.resultBitmap,
                    state.message
            );
        }

        if (state.batchIndex > 0) {

            progressText.setText(
                    "Verwerkt: " + state.batchIndex
                            + " / " + state.batchTotal
            );
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        selectButton = null;
        gridSpacingSeekBar = null;
        gridSpacingText = null;
        progressText = null;
        resultText = null;
        resultsContainer = null;
    }
    private Bitmap createThumbnail(Bitmap source) {

        if (source == null || source.isRecycled()) {
            return null;
        }

        int maxSize = 180;

        float scale = Math.min(
                (float) maxSize / source.getWidth(),
                (float) maxSize / source.getHeight()
        );

        int width = Math.max(1, Math.round(source.getWidth() * scale));
        int height = Math.max(1, Math.round(source.getHeight() * scale));

        return Bitmap.createScaledBitmap(
                source,
                width,
                height,
                true
        );
    }
    private void addPhotoResult(
            int index,
            Bitmap original,
            Bitmap detected,
            String message) {

        if (!isAdded()
                || getView() == null
                || resultsContainer == null
                || original == null
                || detected == null
                || original.isRecycled()
                || detected.isRecycled()) {
            return;
        }

        View item = LayoutInflater.from(requireContext())
                .inflate(
                        R.layout.item_multi_photo_result,
                        resultsContainer,
                        false
                );

        TextView title = item.findViewById(R.id.photoTitle);
        ImageView originalView = item.findViewById(R.id.photoOriginal);
        ImageView detectedView = item.findViewById(R.id.photoDetected);
        TextView resultView = item.findViewById(R.id.photoResult);

        title.setText("Foto " + index);

        Bitmap originalThumbnail = createThumbnail(original);
        Bitmap detectedThumbnail = createThumbnail(detected);

        originalView.setImageBitmap(originalThumbnail);
        detectedView.setImageBitmap(detectedThumbnail);

        resultView.setText(message);

        resultsContainer.addView(item);
    }
}
