package be.milan.coindetect.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import android.widget.SeekBar;
import java.util.Locale;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import android.net.Uri;
import android.os.Environment;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.opencv.android.OpenCVLoader;

import be.milan.coindetect.DetectionViewModel;
import be.milan.coindetect.R;

public class DetectionFragment extends Fragment {

    private ImageView originalImageView;
    private ImageView resultImageView;
    private ImageView maskImageView;
    private ImageView rasterImageView;
    private TextView resultText;

    private SeekBar gridSpacingSeekBar;
    private TextView gridSpacingText;
    private double selectedGridSpacing = 5.0;

    private DetectionViewModel viewModel;

    private ActivityResultLauncher<String> imagePicker;

    private ActivityResultLauncher<Uri> cameraLauncher;

    private Uri cameraImageUri;
    private Button cameraButton;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        imagePicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null && viewModel != null) {
                        viewModel.processImage(
                                uri,
                                selectedGridSpacing
                        );
                    }
                }
        );
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (success && cameraImageUri != null && viewModel != null) {
                        // De gemaakte foto meteen verwerken.
                        viewModel.processImage(
                                cameraImageUri,
                                selectedGridSpacing
                        );
                    } else {
                        Toast.makeText(
                                requireContext(),
                                "Foto maken geannuleerd.",
                                Toast.LENGTH_SHORT
                        ).show();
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
                R.layout.fragment_detection,
                container,
                false
        );
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        originalImageView = view.findViewById(R.id.originalImage);
        resultImageView = view.findViewById(R.id.resultImage);
        maskImageView = view.findViewById(R.id.maskImage);
        rasterImageView = view.findViewById(R.id.rasterImage);
        resultText = view.findViewById(R.id.resultText);
        gridSpacingSeekBar = view.findViewById(R.id.gridSpacingSeekBar);
        gridSpacingText = view.findViewById(R.id.gridSpacingText);

        // Rasterafstand:
        // 1.0 + (progress * 0.5)
        // Standaard: 5.0 mm.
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

        Button selectButton = view.findViewById(R.id.selectButton);
        cameraButton = view.findViewById(R.id.cameraButton);

        originalImageView.setAdjustViewBounds(true);
        resultImageView.setAdjustViewBounds(true);
        maskImageView.setAdjustViewBounds(true);
        rasterImageView.setAdjustViewBounds(true);

        if (!OpenCVLoader.initLocal()) {

            Toast.makeText(
                    requireContext(),
                    "OpenCV kon niet worden geladen.",
                    Toast.LENGTH_LONG
            ).show();

            selectButton.setEnabled(false);
            return;
        }

        // Dezelfde ViewModel als MainActivity gebruiken.
        viewModel = new ViewModelProvider(
                requireActivity()
        ).get(DetectionViewModel.class);

        // Resultaten observeren.
        viewModel.getState().observe(
                getViewLifecycleOwner(),
                this::showResult
        );

        selectButton.setOnClickListener(v ->
                imagePicker.launch("image/*")
        );

        cameraButton.setOnClickListener(v ->
                takePhoto()
        );
    }

    private void showResult(
            DetectionViewModel.DetectionState result) {

        if (result == null || !isAdded()) {
            return;
        }

        if (result.loading) {
            resultText.setText(result.message);
            return;
        }

        if (result.error) {
            resultText.setText(result.message);
            return;
        }

        if (result.originalBitmap != null) {
            originalImageView.setImageBitmap(
                    result.originalBitmap
            );
        }

        if (result.resultBitmap != null) {
            resultImageView.setImageBitmap(
                    result.resultBitmap
            );
        }

        if (result.maskBitmap != null) {
            maskImageView.setImageBitmap(
                    result.maskBitmap
            );
        }

        if (result.rasterBitmap != null) {
            rasterImageView.setImageBitmap(
                    result.rasterBitmap
            );
        }

        resultText.setText(result.message);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        originalImageView = null;
        resultImageView = null;
        maskImageView = null;
        rasterImageView = null;
        resultText = null;

        gridSpacingSeekBar = null;
        gridSpacingText = null;
        cameraButton = null;
    }
    private void takePhoto() {

        try {

            File imageFile = File.createTempFile(
                    "COIN_" + System.currentTimeMillis() + "_",
                    ".jpg",
                    requireContext().getCacheDir()
            );

            cameraImageUri = FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    imageFile
            );

            cameraLauncher.launch(cameraImageUri);

        } catch (IOException e) {

            Toast.makeText(
                    requireContext(),
                    "Camera kon niet worden gestart: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }
}
