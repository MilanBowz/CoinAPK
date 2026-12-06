package be.milan.coindetect.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import be.milan.coindetect.DetectionViewModel;
import be.milan.coindetect.R;
import be.milan.coindetect.helper.circleDetection.DetectionStrategyFactory;
import be.milan.coindetect.helper.coinSegmentation.SegmentationStrategyFactory;

public class CoinInfoFragment extends Fragment {

    private DetectionViewModel viewModel;

    private Spinner segmentationSpinner;
    private Spinner detectionSpinner;
    private TextView strategyStatusText;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        return inflater.inflate(R.layout.fragment_coin_info, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity())
                .get(DetectionViewModel.class);

        segmentationSpinner = view.findViewById(R.id.segmentationSpinner);
        detectionSpinner = view.findViewById(R.id.detectionSpinner);
        strategyStatusText = view.findViewById(R.id.strategyStatusText);

        Button applyButton = view.findViewById(R.id.applyStrategiesButton);

        setupSpinners();
        restoreSelections();
        updateStatus();

        applyButton.setOnClickListener(v -> applyStrategies());
    }

    private void setupSpinners() {

        String[] segmentationLabels =
                java.util.Arrays.stream(SegmentationStrategyFactory.getAvailableModes())
                        .map(SegmentationStrategyFactory.Mode::getLabel)
                        .toArray(String[]::new);

        String[] detectionLabels =
                java.util.Arrays.stream(DetectionStrategyFactory.getAvailableModes())
                        .map(DetectionStrategyFactory.Mode::getLabel)
                        .toArray(String[]::new);

        setupSpinner(segmentationSpinner, segmentationLabels);
        setupSpinner(detectionSpinner, detectionLabels);
    }

    private void setupSpinner(Spinner spinner, String[] labels) {

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                labels
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinner.setAdapter(adapter);
    }

    private void restoreSelections() {

        SegmentationStrategyFactory.Mode[] segmentationModes =
                SegmentationStrategyFactory.getAvailableModes();

        DetectionStrategyFactory.Mode[] detectionModes =
                DetectionStrategyFactory.getAvailableModes();

        segmentationSpinner.setSelection(
                java.util.Arrays.asList(segmentationModes)
                        .indexOf(viewModel.segmentationMode)
        );

        detectionSpinner.setSelection(
                java.util.Arrays.asList(detectionModes)
                        .indexOf(viewModel.detectionMode)
        );
    }

    private void applyStrategies() {

        SegmentationStrategyFactory.Mode segmentation =
                SegmentationStrategyFactory.getAvailableModes()[
                        segmentationSpinner.getSelectedItemPosition()
                        ];

        DetectionStrategyFactory.Mode detection =
                DetectionStrategyFactory.getAvailableModes()[
                        detectionSpinner.getSelectedItemPosition()
                        ];

        viewModel.setStrategies(segmentation, detection);
        updateStatus();
    }

    private void updateStatus() {

        strategyStatusText.setText(
                "Actieve strategieën:\n\n" +
                        "Segmentatie: " + viewModel.segmentationMode.getLabel() +
                        "\n" + viewModel.getActiveSegmentationStrategy() +
                        "\n\nDetectie: " + viewModel.detectionMode.getLabel() +
                        "\n" + viewModel.getActiveDetectionStrategy()
        );
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        segmentationSpinner = null;
        detectionSpinner = null;
        strategyStatusText = null;
    }
}
