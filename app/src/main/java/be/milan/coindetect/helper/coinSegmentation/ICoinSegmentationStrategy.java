package be.milan.coindetect.helper.coinSegmentation;

import org.opencv.core.Mat;

public interface ICoinSegmentationStrategy {

    Mat segmentCoin(Mat image);

}